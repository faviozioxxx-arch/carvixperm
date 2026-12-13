plugins {
    java
}

group = providers.gradleProperty("groupId").get()
version = providers.gradleProperty("pluginVersion").get()

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:${property("paperVersion")}")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
}

tasks.processResources {
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand(
            "pluginName" to providers.gradleProperty("pluginName").get(),
            "pluginVersion" to project.version
        )
    }
}

tasks.jar {
    archiveBaseName.set(providers.gradleProperty("pluginName").get())
    archiveVersion.set(project.version.toString())
}
