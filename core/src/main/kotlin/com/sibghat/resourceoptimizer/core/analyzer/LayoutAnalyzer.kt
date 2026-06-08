package com.sibghat.resourceoptimizer.core.analyzer

import com.sibghat.resourceoptimizer.core.model.ResourceEntry
import com.sibghat.resourceoptimizer.core.model.ResourceType
import com.sibghat.resourceoptimizer.core.scanner.FileScanner
import com.sibghat.resourceoptimizer.core.scanner.ProjectScanner
import java.io.File

/**
 * Analyses layout resources in an Android project.
 *
 * Detection strategy
 * ──────────────────
 * 1. Collect every XML file under res/layout directories.
 * 2. Scan Kotlin/Java sources and other XML files for layout references:
 *    - Kotlin/Java : `R.layout.<name>`, `setContentView(R.layout.<name>)`,
 *                    `inflate(R.layout.<name>`, `DataBindingUtil.inflate(…, R.layout.<name>`
 *    - XML         : `@layout/<name>` (used in <include> and data binding)
 *    - Navigation  : `android:layout="@layout/<name>"`
 * 3. Any layout file not referenced is flagged as unused.
 */
class LayoutAnalyzer(private val scanner: ProjectScanner) {

    companion object {
        private val XML_LAYOUT_REGEX =
            Regex("""@layout/([A-Za-z0-9_]+)""")

        private val CODE_LAYOUT_REGEX =
            Regex("""R\.layout\.([A-Za-z0-9_]+)""")
    }

    data class AnalysisResult(
        val unusedLayouts: List<ResourceEntry>,
        val resourceMap: Map<String, List<String>>,
    )

    fun analyze(): AnalysisResult {
        val declarations = collectDeclarations()
        if (declarations.isEmpty()) return AnalysisResult(emptyList(), emptyMap())

        val usageMap = buildUsageMap(declarations.keys)
        val unused = declarations
            .filter { (name, _) -> usageMap[name].isNullOrEmpty() }
            .map { (_, entry) -> entry }

        val qualifiedMap = usageMap
            .filterValues { it.isNotEmpty() }
            .mapKeys { (name, _) -> "R.layout.$name" }

        return AnalysisResult(
            unusedLayouts = unused,
            resourceMap = qualifiedMap,
        )
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    private fun collectDeclarations(): Map<String, ResourceEntry> {
        val declarations = mutableMapOf<String, ResourceEntry>()
        for (file in scanner.layoutFiles) {
            val name = file.nameWithoutExtension
            declarations.putIfAbsent(
                name,
                ResourceEntry(
                    name = name,
                    file = file.toRelativeString(scanner.projectRoot),
                    type = ResourceType.LAYOUT,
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
            val pattern = if (isCode) CODE_LAYOUT_REGEX else XML_LAYOUT_REGEX
            val lines = FileScanner.findMatchingLines(file, pattern)

            val relPath = file.toRelativeString(scanner.projectRoot)
            for ((lineNum, lineContent) in lines) {
                pattern.findAll(lineContent)
                    .map { it.groupValues[1] }
                    .filter { it in usages }
                    .forEach { name -> usages[name]?.add("$relPath:$lineNum") }
            }
        }
        return usages
    }
}
