package com.sibghat.resourceoptimizer.gradle

import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Property
import javax.inject.Inject

/**
 * DSL extension for the Resource Optimizer Gradle plugin.
 *
 * Accessible in build scripts via:
 * ```kotlin
 * resourceOptimizer {
 *     dryRun = true
 *     reportDir = "build/reports/resource-optimizer"
 * }
 * ```
 */
open class ResourceOptimizerExtension @Inject constructor(objects: ObjectFactory) {

    /**
     * When true, no files are deleted — only a report is generated.
     * Defaults to `true` for safety.
     */
    val dryRun: Property<Boolean> = objects.property(Boolean::class.java).convention(true)

    /**
     * Directory (relative to the build directory) where the JSON report will be written.
     * Defaults to `"reports/resource-optimizer"`.
     */
    var reportDir: String = "reports/resource-optimizer"
}
