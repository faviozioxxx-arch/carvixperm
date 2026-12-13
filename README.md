# ARIA Permissions

Самостоятельный плагин управления правами для Paper 1.21.11. LuckPerms для работы не требуется.

## Сборка через GitHub

1. Создай пустой репозиторий на GitHub.
2. Загрузи в него всё содержимое этой папки (не сам ZIP).
3. Открой вкладку **Actions**.
4. Если GitHub попросит разрешить Actions — нажми **I understand my workflows, go ahead and enable them**.
5. Запусти **Build ARIA Permissions** через **Run workflow** или сделай push.
6. Открой завершённый запуск и скачай Artifact с JAR.
7. Положи JAR в `plugins/` Paper-сервера и перезапусти сервер.

## Как переименовать

Открой `gradle.properties`:

```properties
pluginName=AriaPermissions
pluginVersion=1.0.0
groupId=dev.aria
paperVersion=1.21.11-R0.1-SNAPSHOT
```

Меняй только `pluginName` и при необходимости `pluginVersion`.
Например, `pluginName=CarvixPerms`. Имя итогового файла станет `CarvixPerms-1.0.0.jar`.
Не меняй `groupId` и `paperVersion`, если не понимаешь, зачем они нужны.

## Команды

```text
/lp help
/lp info
/lp listgroups
/lp creategroup <группа>
/lp deletegroup <группа>
/lp user <ник> info
/lp group <группа> info
/lp user <ник> permission set <узел> <true|false>
/lp group <группа> permission set <узел> <true|false>
/lp user <ник> permission unset <узел>
/lp group <группа> permission unset <узел>
/lp user <ник> parent add <группа>
/lp user <ник> parent remove <группа>
/lp user <ник> parent set <группа>
/lp group <группа> parent add <родитель>
/lp group <группа> parent remove <родитель>
/lp group <группа> parent set <родитель>
/lp user <ник> meta setprefix <префикс>
/lp user <ник> meta setsuffix <суффикс>
/lp group <группа> meta setprefix <префикс>
/lp group <группа> meta setsuffix <суффикс>
/lp sync
/lp reloadconfig
```

## Примеры

```text
/lp creategroup admin
/lp group admin permission set minecraft.command.gamemode true
/lp user Steve parent add admin
/lp group admin meta setprefix &c[ADMIN] 
/lp user Steve permission set essentials.fly true
```

## Данные

- `plugins/AriaPermissions/users.yml` — права и группы игроков.
- `plugins/AriaPermissions/groups.yml` — группы, наследование, префиксы и суффиксы.

## Важно о совместимости

Это начальная самостоятельная реализация основных операций: команды `/lp`, прямые права, группы и наследование. Это **не полная замена LuckPerms**: пока отсутствуют LuckPerms API, веб-редактор, контексты, tracks, временные права, импорт LuckPerms и полная совместимость всех подкоманд. Префиксы/суффиксы сохраняются в данных, но сами по себе не интегрируются с TAB/чатом. Перед заменой LuckPerms проверь плагин на тестовом сервере и сделай резервную копию.
