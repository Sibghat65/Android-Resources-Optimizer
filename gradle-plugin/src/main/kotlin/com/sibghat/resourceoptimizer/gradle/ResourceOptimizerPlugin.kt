package com.sibghat.resourceoptimizer.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * The `com.sibghat.resource.optimizer` Gradle plugin.
 *
 * Applying this plugin registers the `resourceOptimize` task and an optional
 * DSL extension block for configuration.
 *
 * Usage in the target Android project's build.gradle.kts:
 * ```kotlin
 * plugins {
 *     id("com.sibghat.resource.optimizer") version "1.0.0"
 * }
 *
 * // Optional configuration:
 * resourceOptimizer {
 *     autoClean = false
 *     reportDir = "build/reports/resource-optimizer"
 * }
 * ```
 */
class ResourceOptimizerPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        // Register the DSL extension so users can configure the task
        val extension = project.extensions.create(
            "resourceOptimizer",
            ResourceOptimizerExtension::class.java,
        )

        // Register the main analysis task
        project.tasks.register("resourceOptimize", ResourceOptimizerTask::class.java) { task ->
            task.group = "Resource Optimizer"
            task.description = "Analyses Android resources for unused items, duplicates, and size optimisation opportunities."

            // Wire extension properties into task inputs (for up-to-date checks)
            task.autoClean.set(extension.autoClean)
            task.reportDir.set(
                project.layout.buildDirectory.dir(extension.reportDir)
            )

            // Default: analyse the project root (works for single-module projects)
            task.projectRootDir.set(project.projectDir)
        }

        project.logger.info("[ResourceOptimizer] Plugin applied to '${project.name}'")
    }
}
