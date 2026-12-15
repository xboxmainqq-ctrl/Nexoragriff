plugins {
    java
}

group = "ru.nexora"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.lanink.cn/repository/maven-snapshots/")
    maven("https://repo.lanink.cn/repository/maven-releases/")
}

dependencies {
    compileOnly(files("../NEXORA-API/build/libs/NEXORA_API-2.5.0.jar"))
    compileOnly("cn.nukkit:Nukkit:MOT-SNAPSHOT") {
        isTransitive = false
    }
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

tasks.jar {
    archiveBaseName.set("NEXORA_TEST")
}
