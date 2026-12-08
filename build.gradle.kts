plugins {
    java
}

group = "dev.pearlmomentum"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // "+" toma la build más reciente de 26.3. Si prefieres fijarla, cambia por ej. "26.3.build.152-beta"
    // (revisa las builds disponibles en https://papermc.io/downloads/paper)
    compileOnly("io.papermc.paper:paper-api:26.3.build.+")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.processResources {
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}
