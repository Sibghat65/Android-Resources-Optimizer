package com.sibghat.resourceoptimizer.core.analyzer

import com.sibghat.resourceoptimizer.core.model.DuplicateGroup
import com.sibghat.resourceoptimizer.core.scanner.ProjectScanner
import com.sibghat.resourceoptimizer.core.util.FileHasher
import java.io.File

/**
 * Detects duplicate resources across two axes:
 *
 * 1. **Binary duplicates** — image/drawable files with identical MD5 hashes.
 * 2. **String value duplicates** — distinct string names that share the same
 *    translated value (exact match first, then whitespace-normalised match).
 *
 * Each [DuplicateGroup] contains at least two files / names that are equivalent.
 * The estimated waste is calculated as (count - 1) × fileSize, since only one
 * copy needs to be kept.
 */
class DuplicateDetector(private val scanner: ProjectScanner) {

    companion object {
        // File extensions considered binary images for hash-based deduplication
        private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")

        // Matches <string name="...">value</string> on a single line
        private val STRING_VALUE_REGEX =
            Regex("""<string\s+[^>]*name="([^"]+)"[^>]*>(.*?)</string>""")
    }

    /**
     * Runs both image and string duplicate detection and returns all groups found.
     */
    fun detect(): List<DuplicateGroup> =
        detectImageDuplicates() + detectStringDuplicates()

    // ─── Image duplicate detection ────────────────────────────────────────────

    private fun detectImageDuplicates(): List<DuplicateGroup> {
        val imageFiles = scanner.drawableFiles
            .filter { it.extension.lowercase() in IMAGE_EXTENSIONS }

        if (imageFiles.size < 2) return emptyList()

        // Group files by MD5 hash
        val hashToFiles = mutableMapOf<String, MutableList<File>>()
        for (file in imageFiles) {
            val hash = FileHasher.md5(file)
            if (hash.isBlank()) continue
            hashToFiles.getOrPut(hash) { mutableListOf() }.add(file)
        }

        return hashToFiles
            .filter { (_, files) -> files.size > 1 }
            .map { (hash, files) ->
                val totalWaste = files.drop(1).sumOf { FileHasher.fileSizeKb(it) }
                DuplicateGroup(
                    type = "image",
                    hash = hash,
                    files = files.map { it.toRelativeString(scanner.projectRoot) },
                    estimatedWasteKb = totalWaste,
                )
            }
    }

    // ─── String value duplicate detection ─────────────────────────────────────

    private fun detectStringDuplicates(): List<DuplicateGroup> {
        // name → value map
        val nameToValue = mutableMapOf<String, String>()

        for (file in scanner.valueFiles) {
            if (!file.name.contains("string", ignoreCase = true)) continue
            file.readLines(Charsets.UTF_8).forEach { line ->
                val match = STRING_VALUE_REGEX.find(line.trim()) ?: return@forEach
                val name = match.groupValues[1]
                val value = match.groupValues[2].trim()
                nameToValue[name] = value
            }
        }

        if (nameToValue.size < 2) return emptyList()

        // Normalise value: collapse whitespace and lowercase for fuzzy matching
        fun normalise(s: String) = s.replace(Regex("\\s+"), " ").lowercase().trim()

        // Group names by normalised value
        val valueToNames = mutableMapOf<String, MutableList<String>>()
        for ((name, value) in nameToValue) {
            val key = normalise(value)
            valueToNames.getOrPut(key) { mutableListOf() }.add(name)
        }

        return valueToNames
            .filter { (_, names) -> names.size > 1 }
            .map { (normValue, names) ->
                // Find the raw value from any member
                val rawValue = nameToValue[names.first()] ?: normValue
                DuplicateGroup(
                    type = "string",
                    hash = null,
                    files = names.map { "res/values/strings.xml ($it)" },
                    value = rawValue,
                    estimatedWasteKb = 0.0,
                )
            }
    }
}
