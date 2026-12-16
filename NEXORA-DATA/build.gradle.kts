plugins {
    java
}

group = "ru.nexora"
version = "1.0.1"

repositories {
    mavenCentral()
    maven("https://repo.lanink.cn/repository/maven-snapshots/")
    maven("https://repo.lanink.cn/repository/maven-releases/")
}

dependencies {
    // Build NEXORA_API first; the server supplies Nukkit at runtime.
    compileOnly(files("../NEXORA-API/build/libs/NEXORA_API-3.0.0.jar"))
    compileOnly("cn.nukkit:Nukkit:MOT-SNAPSHOT") {
        isTransitive = false
    }

    // Embedded into the plugin JAR so no external JDBC driver installation is needed.
    implementation("org.xerial:sqlite-jdbc:3.49.1.0")

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation(files("../NEXORA-API/build/libs/NEXORA_API-3.0.0.jar"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(17)
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    archiveBaseName.set("NEXORA_DATA")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from({
        configurations.runtimeClasspath.get()
            .filter { it.isFile && it.name.endsWith(".jar") }
            .map { zipTree(it) }
    })
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/INDEX.LIST")
}
