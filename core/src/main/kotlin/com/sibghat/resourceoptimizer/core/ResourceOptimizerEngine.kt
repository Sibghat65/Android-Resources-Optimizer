package com.sibghat.resourceoptimizer.core

import com.sibghat.resourceoptimizer.core.analyzer.DrawableAnalyzer
import com.sibghat.resourceoptimizer.core.analyzer.DuplicateDetector
import com.sibghat.resourceoptimizer.core.analyzer.LayoutAnalyzer
import com.sibghat.resourceoptimizer.core.analyzer.StringAnalyzer
import com.sibghat.resourceoptimizer.core.model.ResourceReport
import com.sibghat.resourceoptimizer.core.scanner.ProjectScanner
import com.sibghat.resourceoptimizer.core.util.FileHasher
import java.io.File
import java.time.Instant

/**
 * Top-level orchestrator for the Resource Optimizer analysis engine.
 *
 * This is the single entry-point used by both the Gradle task and the
 * IntelliJ plugin.  It coordinates all analyser passes and assembles
 * the final [ResourceReport].
 *
 * @property projectRoot  Absolute path to the Android module root being analysed.
 * @property logger       Optional lambda for progress/debug messages.
 */
class ResourceOptimizerEngine(
    private val projectRoot: File,
    private val logger: (String) -> Unit = {},
) {

    /**
     * Runs the full analysis pipeline and returns a complete [ResourceReport].
     */
    fun analyze(): ResourceReport {
        logger("🔍 Starting Resource Optimizer analysis…")
        logger("   Project: ${projectRoot.absolutePath}")

        val scanner = ProjectScanner(projectRoot)

        logger("   Source files  : ${scanner.sourceFiles.size}")
        logger("   Resource XMLs : ${scanner.resourceXmlFiles.size}")
        logger("   Drawables     : ${scanner.drawableFiles.size}")
        logger("   Layouts       : ${scanner.layoutFiles.size}")

        // ── Pass 1: Strings ──────────────────────────────────────────────────
        logger("📝 Analysing strings…")
        val stringResult = StringAnalyzer(scanner).analyze()
        logger("   Unused strings   : ${stringResult.unusedStrings.size}")

        // ── Pass 2: Drawables ────────────────────────────────────────────────
        logger("🖼  Analysing drawables…")
        val drawableResult = DrawableAnalyzer(scanner).analyze()
        logger("   Unused drawables : ${drawableResult.unusedDrawables.size}")

        // ── Pass 3: Layouts ──────────────────────────────────────────────────
        logger("📐 Analysing layouts…")
        val layoutResult = LayoutAnalyzer(scanner).analyze()
        logger("   Unused layouts   : ${layoutResult.unusedLayouts.size}")

        // ── Pass 4: Duplicates ───────────────────────────────────────────────
        logger("🔁 Detecting duplicates…")
        val duplicates = DuplicateDetector(scanner).detect()
        logger("   Duplicate groups : ${duplicates.size}")

        // ── Merge resource maps ──────────────────────────────────────────────
        val combinedMap = (stringResult.resourceMap +
                drawableResult.resourceMap +
                layoutResult.resourceMap).toMutableMap()

        // ── Estimate savings ─────────────────────────────────────────────────
        val unusedDrawableKb = drawableResult.unusedDrawables.sumOf { entry ->
            val file = File(projectRoot, entry.file)
            FileHasher.fileSizeKb(file)
        }
        val duplicateWasteKb = duplicates.sumOf { it.estimatedWasteKb }
        val totalSavingsKb = (unusedDrawableKb + duplicateWasteKb).toLong()

        logger("💾 Estimated savings : ${totalSavingsKb} KB")
        logger("✅ Analysis complete.")

        return ResourceReport(
            unusedStrings = stringResult.unusedStrings,
            unusedDrawables = drawableResult.unusedDrawables,
            unusedLayouts = layoutResult.unusedLayouts,
            duplicateResources = duplicates,
            resourceMap = combinedMap,
            estimatedSavingsKb = totalSavingsKb,
            generatedAt = Instant.now().toString(),
            projectPath = projectRoot.absolutePath,
        )
    }
}
