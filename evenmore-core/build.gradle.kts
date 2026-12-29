dependencies {
    api(project(":evenmore-api"))
    compileOnly("org.spigotmc:spigot-api:1.20.6-R0.1-SNAPSHOT")
    compileOnly("com.loohp:InteractiveChat:2026.1.3.0") {
        isTransitive = false
    }
    testImplementation("org.spigotmc:spigot-api:1.20.6-R0.1-SNAPSHOT")
    testImplementation("com.loohp:InteractiveChat:2026.1.3.0") {
        isTransitive = false
    }
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
