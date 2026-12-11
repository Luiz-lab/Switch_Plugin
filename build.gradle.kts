import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask.FailureLevel

plugins {
    kotlin("jvm") version "2.5.0"
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

// Local IDE used as target platform and for verification. Override with -PplatformLocalPath=/path/to/IDE.
// If the path does not exist (e.g. on CI), the IDE is downloaded instead (see platformVersion).
val platformLocalPath = providers.gradleProperty("platformLocalPath").orElse("/Applications/IntelliJ IDEA.app").get()
val platformVersion = providers.gradleProperty("platformVersion").orElse("2026.2").get()
val useLocalPlatform = file(platformLocalPath).exists()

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
        if (useLocalPlatform) local(platformLocalPath) else intellijIdea(platformVersion)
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
        // The description lives in src/main/resources/META-INF/plugin.xml (single source).
        changeNotes = """
            <h3>0.1.0</h3>
            <ul>
                <li>Initial release.</li>
                <li>Group installed plugins into up to 5 named profiles (Settings | Tools | Plugin Profiles).</li>
                <li>Switch profiles from Tools | Switch Plugin Profile&hellip; with a preview of what will be enabled, disabled or kept.</li>
                <li>Dependencies are resolved automatically; essential plugins and this plugin are never touched.</li>
                <li>Interrupted switches can be reverted on the next start.</li>
                <li>English and Brazilian Portuguese UI.</li>
            </ul>
        """.trimIndent()
        ideaVersion {
            sinceBuild = "262"
            untilBuild = provider { null }
        }
    }
    // Secrets come from environment variables only; the build works when they are unset.
    signing {
        certificateChain = providers.environmentVariable("CERTIFICATE_CHAIN")
        privateKey = providers.environmentVariable("PRIVATE_KEY")
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
    }
    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
    }
    pluginVerification {
        // Internal API usage is isolated in IdePluginStateGateway (see README); it is reported but does not fail the build.
        failureLevel = listOf(
            FailureLevel.COMPATIBILITY_PROBLEMS,
            FailureLevel.INVALID_PLUGIN,
            FailureLevel.MISSING_DEPENDENCIES,
            FailureLevel.NOT_DYNAMIC,
        )
        ides {
            if (useLocalPlatform) local(platformLocalPath) else create(IntelliJPlatformType.IntellijIdea, platformVersion)
            recommended()
        }
    }
}

tasks.test {
    useJUnitPlatform()
}

// Verifies the zip produced by signPlugin; ordering only, so verifying alone does not re-sign (no key needed).
tasks.verifyPluginSignature {
    mustRunAfter(tasks.signPlugin)
}
