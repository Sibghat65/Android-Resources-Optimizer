plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.gradle.plugin.publish)
}

group = "com.sibghat.resourceoptimizer"
version = "1.0.0"

gradlePlugin {
    website.set("https://github.com/sibghat/resource-optimizer")
    vcsUrl.set("https://github.com/sibghat/resource-optimizer.git")

    plugins {
        create("resourceOptimizerPlugin") {
            id = "com.sibghat.resource.optimizer"
            implementationClass = "com.sibghat.resourceoptimizer.gradle.ResourceOptimizerPlugin"
            displayName = "Android Resource Optimizer"
            description = "Detects unused and duplicate Android resources, maps usage, and estimates APK size savings."
            tags.set(listOf("android", "resources", "optimization", "lint", "unused"))
        }
    }
}

kotlin {
    sourceSets {
        main {
            kotlin.srcDir(file("../core/src/main/kotlin"))
        }
    }
}

dependencies {
    implementation(libs.okio)
    implementation(libs.kotlinx.serialization.json)
    implementation(gradleApi())

    testImplementation(libs.junit.jupiter)
    testImplementation(gradleTestKit())
}

tasks.test {
    useJUnitPlatform()
}
