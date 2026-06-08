package com.sibghat.resourceoptimizer.core.cleaner

import com.sibghat.resourceoptimizer.core.model.ResourceEntry
import java.io.File

/**
 * Safe resource cleaner that supports **dry-run** and **apply** modes.
 *
 * ⚠️  SAFETY CONTRACT
 * ───────────────────
 * - In DRY-RUN mode ([dryRun] = true), NO file system changes are made.
 *   The method returns a [CleanResult] describing what WOULD have been deleted.
 * - In APPLY mode ([dryRun] = false), files are permanently deleted.
 *   This must only be called after explicit user confirmation.
 *
 * @property projectRoot  The root directory of the Android module.
 * @property dryRun       When true, simulates deletions without touching the filesystem.
 */
class ResourceCleaner(
    private val projectRoot: File,
    val dryRun: Boolean = true,
) {

    /**
     * Result of a clean operation (or simulated clean in dry-run mode).
     */
    data class CleanResult(
        val mode: String,
        val attempted: Int,
        val succeeded: List<String>,
        val failed: List<FailedEntry>,
        val totalFreedKb: Double,
    ) {
        data class FailedEntry(val path: String, val reason: String)
    }

    /**
     * Deletes (or simulates deletion of) the files corresponding to [resources].
     *
     * @param resources  Resources to clean, as returned by the analysers.
     * @return           A [CleanResult] describing what was (or would be) removed.
     */
    fun clean(resources: List<ResourceEntry>): CleanResult {
        val succeeded = mutableListOf<String>()
        val failed = mutableListOf<CleanResult.FailedEntry>()
        var totalFreedKb = 0.0

        for (entry in resources) {
            val file = File(projectRoot, entry.file)

            if (!file.exists()) {
                failed.add(CleanResult.FailedEntry(entry.file, "File not found"))
                continue
            }

            val sizeKb = file.length().toDouble() / 1024.0

            if (dryRun) {
                // Simulate: just record what would happen
                succeeded.add(entry.file)
                totalFreedKb += sizeKb
            } else {
                // Apply: actually delete
                try {
                    val deleted = file.delete()
                    if (deleted) {
                        succeeded.add(entry.file)
                        totalFreedKb += sizeKb
                    } else {
                        failed.add(CleanResult.FailedEntry(entry.file, "Delete returned false"))
                    }
                } catch (e: SecurityException) {
                    failed.add(CleanResult.FailedEntry(entry.file, "Permission denied: ${e.message}"))
                } catch (e: Exception) {
                    failed.add(CleanResult.FailedEntry(entry.file, e.message ?: "Unknown error"))
                }
            }
        }

        return CleanResult(
            mode = if (dryRun) "DRY-RUN" else "APPLY",
            attempted = resources.size,
            succeeded = succeeded,
            failed = failed,
            totalFreedKb = totalFreedKb,
        )
    }

    /**
     * Prints a human-readable summary of [result] to stdout.
     */
    fun printSummary(result: CleanResult) {
        println("═══════════════════════════════════════════════")
        println("  Resource Clean — ${result.mode} mode")
        println("═══════════════════════════════════════════════")
        println("  Attempted : ${result.attempted}")
        println("  Succeeded : ${result.succeeded.size}")
        println("  Failed    : ${result.failed.size}")
        println("  Freed     : ${"%.2f".format(result.totalFreedKb)} KB")
        if (result.mode == "DRY-RUN") {
            println()
            println("  ⚠  No files were deleted (dry-run mode).")
            println("  ⚠  Re-run with dryRun=false to apply changes.")
        }
        println("═══════════════════════════════════════════════")

        if (result.failed.isNotEmpty()) {
            println()
            println("Failed entries:")
            result.failed.forEach { println("  ✗ ${it.path} — ${it.reason}") }
        }
    }
}
