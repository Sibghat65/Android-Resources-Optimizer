import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.intellij.platform)
}

group = "io.github.sibghat65"
version = "1.0.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

intellijPlatform {
    pluginConfiguration {
        name = "Android Resource Optimizer"
        version = "1.0.0"
        description = """
            <p>Analyzes Android project resources to find unused strings, drawables, and layouts,
            detect duplicates, and estimate APK size savings — all from within Android Studio.</p>
            <ul>
                <li>Scan for unused resources</li>
                <li>Detect duplicate drawables and strings</li>
                <li>Visual tree-view of results with clickable file navigation</li>
                <li>Estimated APK size savings</li>
                <li>Safe AutoClean preview mode</li>
            </ul>
        """.trimIndent()

        ideaVersion {
            sinceBuild = "241"
            untilBuild = "251.*"
        }

        vendor {
            name = "Sibghat"
            url = "https://github.com/Sibghat65/Android-Resources-Optimizer"
        }
    }
}

dependencies {
    intellijPlatform {
        intellijIdeaCommunity("2024.1.4")
        bundledPlugin("com.intellij.java")
        pluginVerifier()
        zipSigner()
        testFramework(TestFrameworkType.Platform)
    }

    implementation(project(":core"))
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit.jupiter)
}

tasks.test {
    useJUnitPlatform()
}
