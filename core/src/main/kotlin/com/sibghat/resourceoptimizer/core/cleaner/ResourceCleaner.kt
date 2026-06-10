package com.sibghat.resourceoptimizer.core.cleaner

import com.sibghat.resourceoptimizer.core.model.ResourceEntry
import com.sibghat.resourceoptimizer.core.model.ResourceType
import java.io.File

/**
 * Safe resource cleaner that supports **AutoClean disabled** and **AutoClean enabled** modes.
 *
 * ⚠️  SAFETY CONTRACT
 * ───────────────────
 * - In AutoClean disabled mode ([autoClean] = false), NO file system changes are made.
 *   The method returns a [CleanResult] describing what WOULD have been deleted.
 * - In AutoClean enabled mode ([autoClean] = true), files are permanently deleted.
 *   This must only be called after explicit user confirmation.
 *
 * @property projectRoot  The root directory of the Android module.
 * @property autoClean     When true, deletes files automatically. Defaults to false.
 */
class ResourceCleaner(
    private val projectRoot: File,
    val autoClean: Boolean = false,
) {

    /**
     * Result of a clean operation (or simulated clean when AutoClean is disabled).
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

        val groupedByFile = resources.groupBy { it.file }

        for ((relativeFilePath, fileEntries) in groupedByFile) {
            val file = File(projectRoot, relativeFilePath)

            if (!file.exists()) {
                fileEntries.forEach { entry ->
                    failed.add(CleanResult.FailedEntry(entry.file, "File not found"))
                }
                continue
            }

            val isXmlInline = fileEntries.any { it.type == ResourceType.STRING }

            if (isXmlInline) {
                try {
                    val unusedNames = fileEntries.map { it.name }
                    val (cleanedCount, bytesSaved) = cleanXmlStrings(file, unusedNames)

                    if (cleanedCount > 0) {
                        fileEntries.forEach { entry ->
                            succeeded.add("${entry.file} -> string:${entry.name}")
                        }
                        totalFreedKb += bytesSaved.toDouble() / 1024.0
                    } else {
                        fileEntries.forEach { entry ->
                            failed.add(CleanResult.FailedEntry(entry.file, "Could not find XML element for string '${entry.name}'"))
                        }
                    }
                } catch (e: Exception) {
                    fileEntries.forEach { entry ->
                        failed.add(CleanResult.FailedEntry(entry.file, e.message ?: "Error modifying XML file"))
                    }
                }
            } else {
                val sizeKb = file.length().toDouble() / 1024.0
                if (!autoClean) {
                    fileEntries.forEach { entry ->
                        succeeded.add(entry.file)
                    }
                    totalFreedKb += sizeKb
                } else {
                    try {
                        val deleted = file.delete()
                        if (deleted) {
                            fileEntries.forEach { entry ->
                                succeeded.add(entry.file)
                            }
                            totalFreedKb += sizeKb
                        } else {
                            fileEntries.forEach { entry ->
                                failed.add(CleanResult.FailedEntry(entry.file, "Delete returned false"))
                            }
                        }
                    } catch (e: SecurityException) {
                        fileEntries.forEach { entry ->
                            failed.add(CleanResult.FailedEntry(entry.file, "Permission denied: ${e.message}"))
                        }
                    } catch (e: Exception) {
                        fileEntries.forEach { entry ->
                            failed.add(CleanResult.FailedEntry(entry.file, e.message ?: "Unknown error"))
                        }
                    }
                }
            }
        }

        return CleanResult(
            mode = if (autoClean) "AutoClean: Enabled" else "AutoClean: Disabled",
            attempted = resources.size,
            succeeded = succeeded,
            failed = failed,
            totalFreedKb = totalFreedKb,
        )
    }

    /**
     * Removes unused string elements from a strings.xml file.
     */
    private fun cleanXmlStrings(file: File, unusedNames: List<String>): Pair<Int, Long> {
        if (!file.exists()) return Pair(0, 0L)
        val originalContent = file.readText()
        var updatedContent = originalContent
        var count = 0

        for (name in unusedNames) {
            val pattern = Regex("""[ \t]*<string\s+[^>]*name="$name"[^>]*>(?:([\s\S]*?)</string>|/>)[ \t]*\r?\n?""")
            if (pattern.containsMatchIn(updatedContent)) {
                updatedContent = pattern.replace(updatedContent, "")
                count++
            }
        }

        val bytesSaved = originalContent.length.toLong() - updatedContent.length.toLong()

        if (autoClean && count > 0) {
            file.writeText(updatedContent)
        }

        return Pair(count, bytesSaved)
    }

    /**
     * Prints a human-readable summary of [result] to stdout.
     */
    fun printSummary(result: CleanResult) {
        println("═══════════════════════════════════════════════")
        println("  Resource Clean — ${result.mode}")
        println("═══════════════════════════════════════════════")
        println("  Attempted : ${result.attempted}")
        println("  Succeeded : ${result.succeeded.size}")
        println("  Failed    : ${result.failed.size}")
        println("  Freed     : ${"%.2f".format(result.totalFreedKb)} KB")
        if (result.mode == "AutoClean: Disabled") {
            println()
            println("  ⚠  No files were deleted (AutoClean is disabled).")
            println("  ⚠  Re-run with autoClean=true to apply changes.")
        }
        println("═══════════════════════════════════════════════")

        if (result.failed.isNotEmpty()) {
            println()
            println("Failed entries:")
            result.failed.forEach { println("  ✗ ${it.path} — ${it.reason}") }
        }
    }
}
