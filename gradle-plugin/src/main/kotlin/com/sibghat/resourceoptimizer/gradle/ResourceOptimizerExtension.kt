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
 *     autoClean = false
 *     reportDir = "build/reports/resource-optimizer"
 * }
 * ```
 */
open class ResourceOptimizerExtension @Inject constructor(objects: ObjectFactory) {

    /**
     * When true, unused resources are automatically deleted.
     * Defaults to `false` for safety.
     */
    val autoClean: Property<Boolean> = objects.property(Boolean::class.java).convention(false)

    /**
     * Directory (relative to the build directory) where the JSON report will be written.
     * Defaults to `"reports/resource-optimizer"`.
     */
    var reportDir: String = "reports/resource-optimizer"
}
