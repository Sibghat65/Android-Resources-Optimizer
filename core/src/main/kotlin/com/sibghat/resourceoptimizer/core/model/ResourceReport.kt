package com.sibghat.resourceoptimizer.core.model

import kotlinx.serialization.Serializable

/**
 * Top-level analysis report produced by the Resource Optimizer engine.
 *
 * Matches the documented JSON schema exactly so that both the Gradle task and
 * the IntelliJ plugin can deserialize the same file.
 */
@Serializable
data class ResourceReport(
    /** strings.xml entries not referenced anywhere in code or other XML files. */
    val unusedStrings: List<ResourceEntry> = emptyList(),

    /** Drawable files not referenced in any XML or Kotlin/Java source file. */
    val unusedDrawables: List<ResourceEntry> = emptyList(),

    /** Layout files not referenced via setContentView / inflate / <include>. */
    val unusedLayouts: List<ResourceEntry> = emptyList(),

    /**
     * Groups of resources that share identical content.
     * Each group contains at least 2 entries.
     */
    val duplicateResources: List<DuplicateGroup> = emptyList(),

    /**
     * Maps a qualified resource name (e.g. "R.string.login") to every
     * file:line location where it is referenced.
     */
    val resourceMap: Map<String, List<String>> = emptyMap(),

    /** Rough estimate of bytes that could be saved by removing redundant resources. */
    val estimatedSavingsKb: Long = 0L,

    /** ISO-8601 timestamp of when this report was generated. */
    val generatedAt: String = "",

    /** Absolute path of the analysed project root. */
    val projectPath: String = "",
) {
    /** Returns true if no issues were found. */
    val isClean: Boolean
        get() = unusedStrings.isEmpty() &&
                unusedDrawables.isEmpty() &&
                unusedLayouts.isEmpty() &&
                duplicateResources.isEmpty()

    /** Counts the total number of issues found. */
    val totalIssues: Int
        get() = unusedStrings.size +
                unusedDrawables.size +
                unusedLayouts.size +
                duplicateResources.size
}
