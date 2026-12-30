import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

val baseAddonVersion = "2026.1.3.0"
val interactiveChatVersion = "2026.1.3.0"

val baseAddon by configurations.creating {
    isTransitive = false
}

dependencies {
    baseAddon("com.loohp:InteractiveChatDiscordSrvAddon:$baseAddonVersion")

    implementation(project(":evenmore-api"))
    implementation(project(":evenmore-core"))

    compileOnly("org.spigotmc:spigot-api:1.20.6-R0.1-SNAPSHOT")
    compileOnly("com.discordsrv:discordsrv:1.28.0-SNAPSHOT")
    compileOnly("it.unimi.dsi:fastutil:8.5.12")
    compileOnly("mineverse.aust1n46:venturechat:2.20.1")
    compileOnly("com.loohp:InteractiveChatDiscordSrvAddon:$baseAddonVersion") {
        isTransitive = false
    }
    compileOnly("com.loohp:InteractiveChat:$interactiveChatVersion") {
        isTransitive = false
    }

    implementation("com.loohp:BlockModelRenderer:1.1.5.0") {
        isTransitive = false
    }
    implementation("com.madgag:animated-gif-lib:1.4")

    testImplementation(project(":evenmore-api"))
    testImplementation(project(":evenmore-core"))
    testImplementation("com.loohp:InteractiveChatDiscordSrvAddon:$baseAddonVersion") {
        isTransitive = false
    }
    testImplementation("com.loohp:InteractiveChat:$interactiveChatVersion") {
        isTransitive = false
    }
    testImplementation("org.spigotmc:spigot-api:1.20.6-R0.1-SNAPSHOT")
    testImplementation("com.discordsrv:discordsrv:1.28.0-SNAPSHOT")
    testImplementation("it.unimi.dsi:fastutil:8.5.12")
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.processResources {
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.register("packageBundleJar") {
    dependsOn(
        "compileJava",
        "processResources",
        ":evenmore-api:classes",
        ":evenmore-core:classes"
    )
    doLast {
        val baseAddonJar = baseAddon.singleFile
        val outDir = layout.buildDirectory.dir("libs").get().asFile
        outDir.mkdirs()
        val outJar = File(outDir, "InteractiveChat-EvenMoreAddon-${project.version}.jar")

        val overrides = mutableMapOf<String, ByteArray>()

        // Include compiled classes from evenmore-api, evenmore-core, and evenmore-bundle
        val classDirs = listOf(
            project(":evenmore-api").layout.buildDirectory.dir("classes/java/main").get().asFile,
            project(":evenmore-core").layout.buildDirectory.dir("classes/java/main").get().asFile,
            layout.buildDirectory.dir("classes/java/main").get().asFile
        )
        for (dir in classDirs) {
            if (dir.exists()) {
                dir.walkTopDown().filter { it.isFile && it.extension == "class" }.forEach { f ->
                    val rel = f.relativeTo(dir).path.replace('\\', '/')
                    overrides[rel] = f.readBytes()
                }
            }
        }

        // Include processed resources (plugin.yml, config.yml, evenmore.yml)
        val resDir = layout.buildDirectory.dir("resources/main").get().asFile
        if (resDir.exists()) {
            resDir.walkTopDown().filter { it.isFile }.forEach { f ->
                val rel = f.relativeTo(resDir).path.replace('\\', '/')
                overrides[rel] = f.readBytes()
            }
        }

        // Include runtime libs (animated-gif-lib, BlockModelRenderer)
        val gifLibJar = configurations.runtimeClasspath.get().files.firstOrNull { it.name.contains("animated-gif-lib") }
        val bmrJar = configurations.runtimeClasspath.get().files.firstOrNull { it.name.contains("BlockModelRenderer") }
        if (gifLibJar != null && gifLibJar.exists()) {
            ZipFile(gifLibJar).use { zf ->
                zf.entries().asSequence()
                    .filter { !it.isDirectory && it.name.startsWith("com/madgag/gif/") }
                    .forEach { entry -> overrides[entry.name] = zf.getInputStream(entry).readBytes() }
            }
        }
        if (bmrJar != null && bmrJar.exists()) {
            ZipFile(bmrJar).use { zf ->
                zf.entries().asSequence()
                    .filter { !it.isDirectory && it.name.startsWith("com/loohp/blockmodelrenderer/") }
                    .forEach { entry -> overrides[entry.name] = zf.getInputStream(entry).readBytes() }
            }
        }

        ZipOutputStream(outJar.outputStream().buffered()).use { zos ->
            val written = mutableSetOf<String>()
            for ((path, bytes) in overrides) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(bytes)
                zos.closeEntry()
                written.add(path)
            }
            ZipFile(baseAddonJar).use { baseZip ->
                baseZip.entries().asSequence().forEach { entry ->
                    if (!written.contains(entry.name)) {
                        zos.putNextEntry(ZipEntry(entry.name))
                        if (!entry.isDirectory) {
                            baseZip.getInputStream(entry).copyTo(zos)
                        }
                        zos.closeEntry()
                        written.add(entry.name)
                    }
                }
            }
        }

        logger.lifecycle("Built EvenMoreAddon Bundle JAR: ${outJar.absolutePath} (${outJar.length()} bytes)")
    }
}
