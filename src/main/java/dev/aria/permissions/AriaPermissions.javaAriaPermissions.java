package dev.aria.permissions;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.permissions.PermissionAttachment;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class AriaPermissions extends JavaPlugin implements Listener, TabExecutor {
    private YamlConfiguration users;
    private YamlConfiguration groups;
    private File usersFile;
    private File groupsFile;
    private final Map<UUID, PermissionAttachment> attachments = new HashMap<>();

    @Override
    public void onEnable() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().severe("Could not create plugin data folder.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        usersFile = new File(getDataFolder(), "users.yml");
        groupsFile = new File(getDataFolder(), "groups.yml");
        loadData();
        ensureDefaultGroup();
        Objects.requireNonNull(getCommand("lp")).setExecutor(this);
        Objects.requireNonNull(getCommand("lp")).setTabCompleter(this);
        getServer().getPluginManager().registerEvents(this, this);
        for (Player player : Bukkit.getOnlinePlayers()) applyPermissions(player);
        getLogger().info("ARIA Permissions enabled.");
    }

    @Override
    public void onDisable() {
        saveData();
        for (PermissionAttachment attachment : attachments.values()) {
            try { attachment.remove(); } catch (IllegalArgumentException ignored) {}
        }
        attachments.clear();
    }

    private void loadData() {
        users = YamlConfiguration.loadConfiguration(usersFile);
        groups = YamlConfiguration.loadConfiguration(groupsFile);
    }

    private void saveData() {
        try {
            users.save(usersFile);
            groups.save(groupsFile);
        } catch (IOException ex) {
            getLogger().severe("Could not save data: " + ex.getMessage());
        }
    }

    private void ensureDefaultGroup() {
        if (!groups.isConfigurationSection("default")) {
            groups.createSection("default");
            groups.set("default.permissions", new ArrayList<>());
            groups.set("default.parents", new ArrayList<>());
            groups.set("default.prefix", "");
            groups.set("default.suffix", "");
            groups.set("default.weight", 0);
            saveData();
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        applyPermissions(event.getPlayer());
    }

    private String userKey(String name) { return name.toLowerCase(Locale.ROOT); }
    private boolean groupExists(String name) { return groups.isConfigurationSection(name.toLowerCase(Locale.ROOT)); }

    private ConfigurationSection userSection(String name) {
        String key = userKey(name);
        if (!users.isConfigurationSection(key)) {
            users.createSection(key);
            users.set(key + ".permissions", new ArrayList<>());
            users.set(key + ".parents", new ArrayList<>());
        }
        return users.getConfigurationSection(key);
    }

    private ConfigurationSection groupSection(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        if (!groups.isConfigurationSection(key)) return null;
        return groups.getConfigurationSection(key);
    }

    private Set<String> getParents(String path, YamlConfiguration config) {
        return new LinkedHashSet<>(config.getStringList(path + ".parents"));
    }

    private Map<String, Boolean> effectivePermissions(String userName) {
        Map<String, Boolean> result = new LinkedHashMap<>();
        String key = userKey(userName);
        collectPermissions(users, key, result, new HashSet<>());
        return result;
    }

    private void collectPermissions(YamlConfiguration config, String key,
                                    Map<String, Boolean> result, Set<String> visited) {
        if (!visited.add(key)) return;
        for (String node : config.getStringList(key + ".permissions")) {
            boolean value = true;
            String normalized = node.trim();
            if (normalized.startsWith("-")) {
                value = false;
                normalized = normalized.substring(1);
            }
            if (!normalized.isBlank()) result.put(normalized.toLowerCase(Locale.ROOT), value);
        }
        for (String parent : config.getStringList(key + ".parents")) {
            String p = parent.toLowerCase(Locale.ROOT);
            if (config == users) {
                collectPermissions(groups, p, result, visited);
            } else {
                collectPermissions(groups, p, result, visited);
            }
        }
    }

    private void collectGroupPermissions(String group, Map<String, Boolean> result, Set<String> visited) {
        String key = group.toLowerCase(Locale.ROOT);
        if (!visited.add("group:" + key)) return;
        for (String node : groups.getStringList(key + ".permissions")) {
            String normalized = node.trim();
            boolean value = !normalized.startsWith("-");
            if (!value) normalized = normalized.substring(1);
            if (!normalized.isBlank()) result.put(normalized.toLowerCase(Locale.ROOT), value);
        }
        for (String parent : groups.getStringList(key + ".parents")) {
            collectGroupPermissions(parent, result, visited);
        }
    }

    private void applyPermissions(Player player) {
        PermissionAttachment old = attachments.remove(player.getUniqueId());
        if (old != null) {
            try { old.remove(); } catch (IllegalArgumentException ignored) {}
        }
        PermissionAttachment attachment = player.addAttachment(this);
        attachments.put(player.getUniqueId(), attachment);

        Map<String, Boolean> effective = new LinkedHashMap<>();
        String key = userKey(player.getName());
        for (String node : users.getStringList(key + ".permissions")) {
            String normalized = node.trim();
            boolean value = !normalized.startsWith("-");
            if (!value) normalized = normalized.substring(1);
            if (!normalized.isBlank()) effective.put(normalized.toLowerCase(Locale.ROOT), value);
        }
        Set<String> visited = new HashSet<>();
        for (String parent : users.getStringList(key + ".parents")) {
            collectGroupPermissions(parent, effective, visited);
        }
        effective.forEach(attachment::setPermission);
        player.recalculatePermissions();
    }

    private void refreshAll() {
        for (Player player : Bukkit.getOnlinePlayers()) applyPermissions(player);
    }

    private void msg(CommandSender sender, String message) {
        sender.sendMessage(ChatColor.DARK_GRAY + "[" + ChatColor.WHITE + "ARIA" + ChatColor.DARK_GRAY + "] "
                + ChatColor.GRAY + message);
    }

    private void usage(CommandSender sender) {
        msg(sender, "Команды: /lp user <ник> info|permission|parent|meta");
        msg(sender, "/lp group <группа> permission|parent|meta");
        msg(sender, "/lp creategroup <имя>, /lp deletegroup <имя>, /lp listgroups");
        msg(sender, "Права: permission set <узел> <true|false>, permission unset <узел>");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] a) {
        if (a.length == 0 || a[0].equalsIgnoreCase("help")) { usage(sender); return true; }
        String root = a[0].toLowerCase(Locale.ROOT);

        if (root.equals("info")) {
            msg(sender, "ARIA Permissions " + getDescription().getVersion() + " — standalone permissions plugin.");
            return true;
        }
        if (root.equals("reloadconfig") || root.equals("reload")) {
            loadData(); ensureDefaultGroup(); refreshAll(); msg(sender, "Конфигурация и данные перезагружены."); return true;
        }
        if (root.equals("sync")) { saveData(); refreshAll(); msg(sender, "Данные сохранены, права обновлены."); return true; }
        if (root.equals("listgroups")) {
            msg(sender, "Группы: " + String.join(", ", groups.getKeys(false))); return true;
        }
        if (root.equals("creategroup") && a.length >= 2) {
            String name = a[1].toLowerCase(Locale.ROOT);
            if (groupExists(name)) { msg(sender, "Группа уже существует."); return true; }
            groups.createSection(name);
            groups.set(name + ".permissions", new ArrayList<>());
            groups.set(name + ".parents", new ArrayList<>());
            groups.set(name + ".prefix", "");
            groups.set(name + ".suffix", "");
            groups.set(name + ".weight", 0);
            saveData(); msg(sender, "Создана группа " + name + "."); return true;
        }
        if (root.equals("deletegroup") && a.length >= 2) {
            String name = a[1].toLowerCase(Locale.ROOT);
            if (name.equals("default")) { msg(sender, "Нельзя удалить группу default."); return true; }
            if (!groupExists(name)) { msg(sender, "Такой группы нет."); return true; }
            groups.set(name, null);
            for (String user : users.getKeys(false)) {
                List<String> parents = users.getStringList(user + ".parents");
                parents.removeIf(p -> p.equalsIgnoreCase(name));
                users.set(user + ".parents", parents);
            }
            for (String group : groups.getKeys(false)) {
                List<String> parents = groups.getStringList(group + ".parents");
                parents.removeIf(p -> p.equalsIgnoreCase(name));
                groups.set(group + ".parents", parents);
            }
            saveData(); refreshAll(); msg(sender, "Группа " + name + " удалена."); return true;
        }
        if ((root.equals("user") || root.equals("group")) && a.length >= 3) {
            boolean isUser = root.equals("user");
            String subject = a[1];
            if (!isUser && !groupExists(subject)) { msg(sender, "Группа не найдена."); return true; }
            String action = a[2].toLowerCase(Locale.ROOT);
            ConfigurationSection section = isUser ? userSection(subject) : groupSection(subject);
            YamlConfiguration store = isUser ? users : groups;
            String path = (isUser ? userKey(subject) : subject.toLowerCase(Locale.ROOT));

            if (action.equals("info")) {
                msg(sender, (isUser ? "Игрок " : "Группа ") + subject);
                msg(sender, "Родители: " + String.join(", ", store.getStringList(path + ".parents")));
                msg(sender, "Прямые права: " + String.join(", ", store.getStringList(path + ".permissions")));
                return true;
            }
            if (action.equals("permission") && a.length >= 5) {
                String operation = a[3].toLowerCase(Locale.ROOT);
                String node = a[4].toLowerCase(Locale.ROOT);
                List<String> list = new ArrayList<>(store.getStringList(path + ".permissions"));
                if (operation.equals("set") && a.length >= 6) {
                    list.removeIf(x -> x.replaceFirst("^-", "").equalsIgnoreCase(node));
                    boolean value = Boolean.parseBoolean(a[5]);
                    list.add(value ? node : "-" + node);
                    store.set(path + ".permissions", list);
                    saveData(); refreshAll(); msg(sender, "Право " + node + " установлено в " + value + "."); return true;
                }
                if (operation.equals("unset")) {
                    boolean removed = list.removeIf(x -> x.replaceFirst("^-", "").equalsIgnoreCase(node));
                    store.set(path + ".permissions", list);
                    saveData(); refreshAll(); msg(sender, removed ? "Право удалено." : "Прямое право не найдено."); return true;
                }
            }
            if (action.equals("parent") && a.length >= 5) {
                String operation = a[3].toLowerCase(Locale.ROOT);
                String parent = a[4].toLowerCase(Locale.ROOT);
                if (!groupExists(parent)) { msg(sender, "Родительская группа не найдена."); return true; }
                List<String> parents = new ArrayList<>(store.getStringList(path + ".parents"));
                if (operation.equals("add")) {
                    if (!parents.contains(parent)) parents.add(parent);
                } else if (operation.equals("remove")) {
                    parents.removeIf(x -> x.equalsIgnoreCase(parent));
                } else if (operation.equals("set")) {
                    parents.clear(); parents.add(parent);
                } else { msg(sender, "Используй add, remove или set."); return true; }
                store.set(path + ".parents", parents);
                saveData(); refreshAll(); msg(sender, "Наследование обновлено."); return true;
            }
            if (action.equals("meta") && a.length >= 5) {
                String field = a[3].toLowerCase(Locale.ROOT);
                String value = String.join(" ", Arrays.copyOfRange(a, 4, a.length));
                if (field.equals("setprefix") || field.equals("setsuffix")) {
                    store.set(path + (field.equals("setprefix") ? ".prefix" : ".suffix"), value);
                    saveData(); msg(sender, "Метаданные обновлены."); return true;
                }
            }
        }

        if (root.equals("user") && a.length >= 2 && a[1].equalsIgnoreCase("permission")) {
            msg(sender, "Формат: /lp user <ник> permission set <узел> <true|false>"); return true;
        }
        usage(sender);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] a) {
        if (a.length == 1) return filter(List.of("help", "info", "user", "group", "creategroup",
                "deletegroup", "listgroups", "sync", "reloadconfig"), a[0]);
        if (a.length == 2 && a[0].equalsIgnoreCase("group")) return filter(new ArrayList<>(groups.getKeys(false)), a[1]);
        if (a.length == 2 && a[0].equalsIgnoreCase("user")) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
            return filter(names, a[1]);
        }
        if (a.length == 3 && (a[0].equalsIgnoreCase("user") || a[0].equalsIgnoreCase("group")))
            return filter(List.of("info", "permission", "parent", "meta"), a[2]);
        if (a.length == 4 && a[2].equalsIgnoreCase("permission")) return filter(List.of("set", "unset"), a[3]);
        if (a.length == 4 && a[2].equalsIgnoreCase("parent")) return filter(List.of("add", "remove", "set"), a[3]);
        if (a.length == 5 && a[2].equalsIgnoreCase("parent")) return filter(new ArrayList<>(groups.getKeys(false)), a[4]);
        if (a.length == 6 && a[2].equalsIgnoreCase("permission") && a[3].equalsIgnoreCase("set"))
            return filter(List.of("true", "false"), a[5]);
        return Collections.emptyList();
    }

    private List<String> filter(List<String> values, String token) {
        String lower = token.toLowerCase(Locale.ROOT);
        return values.stream().filter(v -> v.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
