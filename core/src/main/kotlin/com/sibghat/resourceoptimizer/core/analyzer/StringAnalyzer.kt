package com.sibghat.resourceoptimizer.core.analyzer

import com.sibghat.resourceoptimizer.core.model.ResourceEntry
import com.sibghat.resourceoptimizer.core.model.ResourceType
import com.sibghat.resourceoptimizer.core.scanner.FileScanner
import com.sibghat.resourceoptimizer.core.scanner.ProjectScanner
import java.io.File

/**
 * Analyses string resources in an Android project.
 *
 * Detection strategy
 * ──────────────────
 * 1. Collect all string names declared in every res/values/strings*.xml file.
 * 2. Build a regex that matches all known usage forms across Kotlin, Java, and XML:
 *    - Kotlin / Java : `R.string.<name>`, `getString(R.string.<name>)`, `getString(<name>)`
 *    - Compose       : `stringResource(R.string.<name>)`
 *    - XML           : `@string/<name>`, `tools:text="@string/<name>"`
 * 3. For each declared string, check whether any source or XML file references it.
 * 4. Build the resourceMap (qualified name → list of "file:line" usages).
 */
class StringAnalyzer(private val scanner: ProjectScanner) {

    companion object {
        // Matches <string name="foo">...</string> and <string name="foo" />
        private val DECLARATION_REGEX =
            Regex("""<string\s+name="([^"]+)"""")

        // Matches @string/foo in XML files
        private val XML_USAGE_REGEX =
            Regex("""@string/([A-Za-z0-9_]+)""")

        // Matches R.string.foo in Kotlin/Java
        private val CODE_USAGE_REGEX =
            Regex("""R\.string\.([A-Za-z0-9_]+)""")

        // Matches stringResource(R.string.foo) — Compose
        private val COMPOSE_USAGE_REGEX =
            Regex("""stringResource\s*\(\s*R\.string\.([A-Za-z0-9_]+)""")
    }

    data class AnalysisResult(
        val unusedStrings: List<ResourceEntry>,
        val resourceMap: Map<String, List<String>>,
    )

    /**
     * Runs the full string analysis and returns unused strings plus a usage map.
     */
    fun analyze(): AnalysisResult {
        val declarations = collectDeclarations()
        if (declarations.isEmpty()) return AnalysisResult(emptyList(), emptyMap())

        val declaredNames = declarations.map { it.name }.toSet()
        val usageMap = buildUsageMap(declaredNames)
        val unused = declarations.filter { entry -> usageMap[entry.name].isNullOrEmpty() }

        val qualifiedMap = usageMap
            .filterValues { it.isNotEmpty() }
            .mapKeys { (name, _) -> "R.string.$name" }

        return AnalysisResult(
            unusedStrings = unused,
            resourceMap = qualifiedMap,
        )
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    /**
     * Scans all value XML files and returns a map of string name → ResourceEntry.
     */
    private fun collectDeclarations(): List<ResourceEntry> {
        val declarations = mutableListOf<ResourceEntry>()
        for (file in scanner.valueFiles) {
            if (!file.name.contains("string", ignoreCase = true)) continue
            val lines = FileScanner.findMatchingLines(file, DECLARATION_REGEX)
            for ((lineNum, lineContent) in lines) {
                val match = DECLARATION_REGEX.find(lineContent) ?: continue
                val name = match.groupValues[1]
                declarations.add(ResourceEntry(
                    name = name,
                    file = file.toRelativeString(scanner.projectRoot),
                    line = lineNum,
                    type = ResourceType.STRING,
                ))
            }
        }
        return declarations
    }

    /**
     * For each declared [names], scans all source and XML files to build a
     * map of name → list of "relativeFile:lineNumber" references.
     */
    private fun buildUsageMap(names: Set<String>): Map<String, List<String>> {
        val usages = mutableMapOf<String, MutableList<String>>()
        names.forEach { usages[it] = mutableListOf() }

        val allFiles: List<File> = scanner.sourceFiles + scanner.resourceXmlFiles

        for (file in allFiles) {
            val isCode = file.extension == "kt" || file.extension == "java"
            val pattern = if (isCode) CODE_USAGE_REGEX else XML_USAGE_REGEX
            val lines = FileScanner.findMatchingLines(file, pattern)

            for ((lineNum, lineContent) in lines) {
                val captures = pattern.findAll(lineContent)
                    .map { it.groupValues[1] }
                    .filter { it in usages }

                // Also check Compose pattern in .kt files
                val composeCaptures = if (isCode) {
                    COMPOSE_USAGE_REGEX.findAll(lineContent)
                        .map { it.groupValues[1] }
                        .filter { it in usages }
                } else emptySequence()

                val relPath = file.toRelativeString(scanner.projectRoot)
                val ref = "$relPath:$lineNum"

                (captures + composeCaptures).forEach { name ->
                    usages[name]?.add(ref)
                }
            }
        }
        return usages
    }
}
