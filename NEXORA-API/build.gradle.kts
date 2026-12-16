plugins {
    java
}

group = "ru.nexora"
version = "3.0.0"

repositories {
    mavenCentral()
    maven("https://repo.lanink.cn/repository/maven-snapshots/")
    maven("https://repo.lanink.cn/repository/maven-releases/")
}

dependencies {
    // Provided by the server at runtime; do not shade Nukkit into the plugin.
    compileOnly("cn.nukkit:Nukkit:MOT-SNAPSHOT") {
        isTransitive = false
    }

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    // Nukkit-MOT's published Maven metadata targets Java 17 bytecode.
    options.release.set(17)
}

tasks.jar {
    archiveBaseName.set("NEXORA_API")
}
