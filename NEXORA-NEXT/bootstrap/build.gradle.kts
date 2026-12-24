plugins {
    `java-library`
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

dependencies {
    implementation(project(":api"))
    compileOnly("com.nukkit-mot:nukkit-mot:1.26.70-R1")
}

tasks.jar {
    archiveBaseName.set("NEXORA-Core")
}
