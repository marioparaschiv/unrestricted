plugins {
    id("net.weavemc.gradle") version "1.1.0"
}

group = "me.youded"
version = "1.0.0"

weave {
    configure {
        name = "Unrestricted"
        modId = "unrestricted"
        entryPoints = listOf("me.youded.unrestricted.UnrestrictedMod")
        mcpMappings()
    }
    version("1.8.9")
}

repositories {
    mavenCentral()
    maven("https://gitlab.com/api/v4/projects/80566527/packages/maven")
    maven("https://maven.fabricmc.net/")
}

dependencies {
    implementation("net.weavemc:loader:1.1.0")
    implementation("net.weavemc:internals:1.1.0")
    implementation("net.weavemc.api:api:1.1.0")
}

java {
    withSourcesJar()

    toolchain {
        languageVersion.set(JavaLanguageVersion.of(8))
    }
}
