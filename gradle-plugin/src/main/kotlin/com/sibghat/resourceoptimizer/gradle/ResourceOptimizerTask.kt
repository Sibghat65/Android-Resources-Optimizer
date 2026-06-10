package com.sibghat.resourceoptimizer.gradle

import com.sibghat.resourceoptimizer.core.ResourceOptimizerEngine
import com.sibghat.resourceoptimizer.core.cleaner.ResourceCleaner
import com.sibghat.resourceoptimizer.core.util.ReportSerializer
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.*
import java.io.File

/**
 * The `resourceOptimize` Gradle task.
 *
 * Invokes the [ResourceOptimizerEngine] against the target Android module,
 * serialises the resulting [com.sibghat.resourceoptimizer.core.model.ResourceReport]
 * to JSON, and prints a human-readable summary to the Gradle build log.
 *
 * The task is declared cacheable: Gradle will skip re-running if inputs have
 * not changed since the last successful execution.
 */
@CacheableTask
abstract class ResourceOptimizerTask : DefaultTask() {

    /** Root directory of the Android module to analyse. */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val projectRootDir: DirectoryProperty

    /** Whether to automatically delete unused resources (true) or simulate (false). */
    @get:Input
    abstract val autoClean: Property<Boolean>

    /** Directory where the JSON report will be written. */
    @get:OutputDirectory
    abstract val reportDir: DirectoryProperty

    @TaskAction
    fun execute() {
        val rootFile: File = projectRootDir.get().asFile
        val outDir: File = reportDir.get().asFile.also { it.mkdirs() }
        val reportFile = File(outDir, "report.json")

        logger.lifecycle("════════════════════════════════════════════")
        logger.lifecycle("  ⚙  Android Resource Optimizer")
        logger.lifecycle("════════════════════════════════════════════")
        logger.lifecycle("  Mode     : ${if (autoClean.get()) "AutoClean: Enabled (⚠ APPLY)" else "AutoClean: Disabled (safe)"}")
        logger.lifecycle("  Project  : ${rootFile.absolutePath}")
        logger.lifecycle("  Report   : ${reportFile.absolutePath}")
        logger.lifecycle("════════════════════════════════════════════")

        val engine = ResourceOptimizerEngine(rootFile) { message ->
            logger.lifecycle("  $message")
        }

        val report = engine.analyze()
        ReportSerializer.writeToFile(report, reportFile)

        // ── Print summary ────────────────────────────────────────────────────
        logger.lifecycle("")
        logger.lifecycle("  📊 RESULTS")
        logger.lifecycle("  ─────────────────────────────────────────")
        logger.lifecycle("  Unused strings   : ${report.unusedStrings.size}")
        logger.lifecycle("  Unused drawables : ${report.unusedDrawables.size}")
        logger.lifecycle("  Unused layouts   : ${report.unusedLayouts.size}")
        logger.lifecycle("  Duplicate groups : ${report.duplicateResources.size}")
        logger.lifecycle("  Est. savings     : ${report.estimatedSavingsKb} KB")
        logger.lifecycle("  Total issues     : ${report.totalIssues}")
        logger.lifecycle("")

        if (report.isClean) {
            logger.lifecycle("  ✅ Project is clean — no issues found!")
        } else {
            logger.lifecycle("  ⚠  Issues detected. See full report:")
            logger.lifecycle("     file://${reportFile.absolutePath}")

            // Run the cleaner for all unused resources (strings, drawables, and layouts)
            val cleaner = ResourceCleaner(rootFile, autoClean.get())
            val deletableResources = report.unusedStrings + report.unusedDrawables + report.unusedLayouts

            if (deletableResources.isNotEmpty()) {
                logger.lifecycle("")
                logger.lifecycle("  🧹 Executing Cleanup...")
                val cleanResult = cleaner.clean(deletableResources)
                logger.lifecycle("  ─────────────────────────────────────────")
                logger.lifecycle("  Mode      : ${cleanResult.mode}")
                logger.lifecycle("  Attempted : ${cleanResult.attempted} resource(s)")
                logger.lifecycle("  Succeeded : ${cleanResult.succeeded.size} resource(s) cleaned")
                if (cleanResult.failed.isNotEmpty()) {
                    logger.lifecycle("  Failed    : ${cleanResult.failed.size} resource(s) failed")
                    cleanResult.failed.forEach {
                        logger.lifecycle("    ✗ ${it.path} — ${it.reason}")
                    }
                }
                logger.lifecycle("  Freed     : ${"%.2f".format(cleanResult.totalFreedKb)} KB")
                if (cleanResult.mode == "AutoClean: Disabled") {
                    logger.lifecycle("  [Safe Mode] No modifications were actually applied.")
                }
            }
        }
        logger.lifecycle("════════════════════════════════════════════")
    }
}
