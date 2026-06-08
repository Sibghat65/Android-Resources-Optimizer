package com.sibghat.resourceoptimizer.core.analyzer

import com.sibghat.resourceoptimizer.core.model.ResourceEntry
import com.sibghat.resourceoptimizer.core.model.ResourceType
import com.sibghat.resourceoptimizer.core.scanner.FileScanner
import com.sibghat.resourceoptimizer.core.scanner.ProjectScanner
import java.io.File

/**
 * Analyses drawable and mipmap resources in an Android project.
 *
 * Detection strategy
 * ──────────────────
 * 1. Collect all drawable/mipmap names from res/drawable-* and res/mipmap-* directories.
 *    A name is the filename without extension (e.g. "ic_launcher" from "ic_launcher.png").
 * 2. Scan Kotlin/Java sources and XML resource files for usage patterns:
 *    - Kotlin/Java : `R.drawable.<name>`, `R.mipmap.<name>`, `painterResource(R.drawable.<name>)`
 *    - XML         : `@drawable/<name>`, `@mipmap/<name>`
 * 3. Any drawable not found in any scan is marked as unused.
 * 4. Build a qualified resource map entry for each used drawable.
 */
class DrawableAnalyzer(private val scanner: ProjectScanner) {

    companion object {
        private val XML_DRAWABLE_REGEX =
            Regex("""@(?:drawable|mipmap)/([A-Za-z0-9_]+)""")

        private val CODE_DRAWABLE_REGEX =
            Regex("""R\.(?:drawable|mipmap)\.([A-Za-z0-9_]+)""")

        private val COMPOSE_PAINTER_REGEX =
            Regex("""painterResource\s*\(\s*R\.(?:drawable|mipmap)\.([A-Za-z0-9_]+)""")

        // File extensions treated as binary images (hashed for duplicate detection)
        val BINARY_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
    }

    data class AnalysisResult(
        val unusedDrawables: List<ResourceEntry>,
        val resourceMap: Map<String, List<String>>,
    )

    fun analyze(): AnalysisResult {
        val declarations = collectDeclarations()
        if (declarations.isEmpty()) return AnalysisResult(emptyList(), emptyMap())

        val usageMap = buildUsageMap(declarations.keys)
        val unused = declarations.filter { (name, _) -> usageMap[name].isNullOrEmpty() }
            .map { (_, entry) -> entry }

        val qualifiedMap = usageMap
            .filterValues { it.isNotEmpty() }
            .mapKeys { (name, _) -> "R.drawable.$name" }

        return AnalysisResult(
            unusedDrawables = unused,
            resourceMap = qualifiedMap,
        )
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    private fun collectDeclarations(): Map<String, ResourceEntry> {
        val declarations = mutableMapOf<String, ResourceEntry>()
        for (file in scanner.drawableFiles) {
            val name = file.nameWithoutExtension
            // Keep the first occurrence if there are density variants (hdpi, xhdpi, …)
            declarations.putIfAbsent(
                name,
                ResourceEntry(
                    name = name,
                    file = file.toRelativeString(scanner.projectRoot),
                    type = ResourceType.DRAWABLE,
                ),
            )
        }
        return declarations
    }

    private fun buildUsageMap(names: Set<String>): Map<String, List<String>> {
        val usages = mutableMapOf<String, MutableList<String>>()
        names.forEach { usages[it] = mutableListOf() }

        val allFiles: List<File> = scanner.sourceFiles + scanner.resourceXmlFiles

        for (file in allFiles) {
            val isCode = file.extension == "kt" || file.extension == "java"
            val pattern = if (isCode) CODE_DRAWABLE_REGEX else XML_DRAWABLE_REGEX
            val lines = FileScanner.findMatchingLines(file, pattern)

            val relPath = file.toRelativeString(scanner.projectRoot)

            for ((lineNum, lineContent) in lines) {
                val codeCaptures = pattern.findAll(lineContent).map { it.groupValues[1] }
                val composeCaptures = if (isCode) {
                    COMPOSE_PAINTER_REGEX.findAll(lineContent).map { it.groupValues[1] }
                } else emptySequence()

                (codeCaptures + composeCaptures)
                    .filter { it in usages }
                    .forEach { name -> usages[name]?.add("$relPath:$lineNum") }
            }
        }
        return usages
    }
}
