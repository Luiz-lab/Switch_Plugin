import org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask.FailureLevel

plugins {
    kotlin("jvm") version "2.5.0"
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "dev.calixto"
version = "0.1.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

kotlin {
    jvmToolchain(25)
}

dependencies {
    intellijPlatform {
        local("/Applications/IntelliJ IDEA.app")
        pluginVerifier()
        zipSigner()
    }
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

intellijPlatform {
    pluginConfiguration {
        id = "dev.calixto.pluginprofiles"
        name = "Profiles Switcher"
        version = project.version.toString()
        ideaVersion {
            sinceBuild = "262"
            untilBuild = provider { null }
        }
    }
    pluginVerification {
        // Uso de API interna e isolado em IdePluginStateGateway (ver README); aparece no relatorio mas nao falha o build.
        failureLevel = listOf(
            FailureLevel.COMPATIBILITY_PROBLEMS,
            FailureLevel.INVALID_PLUGIN,
            FailureLevel.MISSING_DEPENDENCIES,
            FailureLevel.NOT_DYNAMIC,
        )
        ides {
            local("/Applications/IntelliJ IDEA.app")
        }
    }
}

tasks.test {
    useJUnitPlatform()
}
