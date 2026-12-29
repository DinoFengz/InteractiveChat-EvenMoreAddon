plugins {
    java
}

allprojects {
    group = "dev.dinofeng.interactivechat"
    version = "1.0.0"

    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/")
        maven("https://nexus.scarsz.me/content/groups/public/")
        maven("https://repo.loohpjames.com/repository")
        maven("https://repo.codemc.org/repository/maven-public/")
        maven("https://jitpack.io")
    }
}

subprojects {
    apply(plugin = "java-library")

    java {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(21))
        }
    }

    tasks.withType<JavaCompile> {
        options.encoding = "UTF-8"
        options.release.set(8)
    }

    tasks.withType<Test> {
        useJUnitPlatform()
    }
}
