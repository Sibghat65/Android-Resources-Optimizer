package com.sibghat.resourceoptimizer.core.scanner

import okio.buffer
import okio.source
import java.io.File

/**
 * Low-level utility for scanning individual files.
 *
 * All scan operations stream the file through Okio's buffered source to avoid
 * loading large files into memory simultaneously.
 */
object FileScanner {

    /**
     * Returns every line number (1-based) and its content where [pattern] matches.
     *
     * @param file    The file to scan.
     * @param pattern A [Regex] to test against each line.
     * @return        A list of (lineNumber, lineContent) pairs.
     */
    fun findMatchingLines(file: File, pattern: Regex): List<Pair<Int, String>> {
        if (!file.exists() || !file.isFile || !file.canRead()) return emptyList()
        val results = mutableListOf<Pair<Int, String>>()
        var lineNumber = 0
        file.source().buffer().use { source ->
            while (true) {
                val line = source.readUtf8Line() ?: break
                lineNumber++
                if (pattern.containsMatchIn(line)) {
                    results.add(lineNumber to line.trim())
                }
            }
        }
        return results
    }

    /**
     * Returns true if [pattern] matches any line in [file].
     *
     * Short-circuits on first match — faster than [findMatchingLines] for
     * pure existence checks.
     */
    fun containsPattern(file: File, pattern: Regex): Boolean {
        if (!file.exists() || !file.isFile || !file.canRead()) return false
        file.source().buffer().use { source ->
            while (true) {
                val line = source.readUtf8Line() ?: break
                if (pattern.containsMatchIn(line)) return true
            }
        }
        return false
    }

    /**
     * Extracts all unique capture group (index 1) values that match [pattern]
     * within [file].
     *
     * Useful for collecting resource name references across a source file.
     */
    fun extractCaptures(file: File, pattern: Regex): Set<String> {
        if (!file.exists() || !file.isFile || !file.canRead()) return emptySet()
        val captures = mutableSetOf<String>()
        file.source().buffer().use { source ->
            while (true) {
                val line = source.readUtf8Line() ?: break
                pattern.findAll(line).forEach { match ->
                    match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }?.let {
                        captures.add(it)
                    }
                }
            }
        }
        return captures
    }

    /**
     * Reads a file and returns all lines as a list.
     * Returns an empty list if the file cannot be read.
     */
    fun readLines(file: File): List<String> {
        if (!file.exists() || !file.isFile || !file.canRead()) return emptyList()
        val lines = mutableListOf<String>()
        file.source().buffer().use { source ->
            while (true) {
                lines.add(source.readUtf8Line() ?: break)
            }
        }
        return lines
    }
}
