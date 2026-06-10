package com.sibghat.resourceoptimizer.core.scanner

import java.io.File

/**
 * Walks an Android project directory tree and categorises files by type.
 *
 * The scanner is intentionally non-opinionated: it collects files and exposes
 * them for the individual analysers to interpret.
 *
 * @property projectRoot  Root of the Android module being analysed.
 */
class ProjectScanner(val projectRoot: File) {

    // ─── Lazy-cached file collections ────────────────────────────────────────

    /** All *.kt and *.java source files under src/. */
    val sourceFiles: List<File> by lazy { collectSourceFiles() }

    /** All XML files inside res/ (layouts, values, menus, navigation, etc.). */
    val resourceXmlFiles: List<File> by lazy { collectResourceXmlFiles() }

    /** All files inside res/values/ (strings, colors, dimens, etc.). */
    val valueFiles: List<File> by lazy { collectValueFiles() }

    // All files inside res/drawable* directories (including density variants and mipmap*).
    val drawableFiles: List<File> by lazy { collectDrawableFiles() }

    // All files inside res/layout* directories.
    val layoutFiles: List<File> by lazy { collectLayoutFiles() }

    // All files inside res/raw* directories.
    val rawFiles: List<File> by lazy { collectRawFiles() }

    /** The res/ directory of the module. Falls back to src/main/res. */
    val resDir: File by lazy {
        sequenceOf(
            File(projectRoot, "src/main/res"),
            File(projectRoot, "res"),
        ).firstOrNull { it.isDirectory }
            ?: File(projectRoot, "src/main/res")
    }

    /** The src/ directory of the module. */
    val srcDir: File by lazy {
        sequenceOf(
            File(projectRoot, "src/main/java"),
            File(projectRoot, "src/main/kotlin"),
            File(projectRoot, "src"),
        ).firstOrNull { it.isDirectory }
            ?: File(projectRoot, "src")
    }

    // ─── Collection helpers ───────────────────────────────────────────────────

    private fun collectSourceFiles(): List<File> {
        val roots = listOfNotNull(
            File(projectRoot, "src/main/java").takeIf { it.isDirectory },
            File(projectRoot, "src/main/kotlin").takeIf { it.isDirectory },
            File(projectRoot, "src").takeIf { it.isDirectory && !File(projectRoot, "src/main").isDirectory },
        )
        return roots.flatMap { root ->
            root.walkTopDown()
                .filter { it.isFile && (it.extension == "kt" || it.extension == "java") }
                .toList()
        }.distinct()
    }

    private fun collectResourceXmlFiles(): List<File> {
        val xmlFiles = mutableListOf<File>()

        // 1. Find and include all AndroidManifest.xml files (ignoring build/intermediate dirs)
        if (projectRoot.isDirectory) {
            projectRoot.walkTopDown()
                .filter { 
                    it.isFile && 
                    it.name == "AndroidManifest.xml" && 
                    !it.absolutePath.contains("${File.separator}build${File.separator}") && 
                    !it.absolutePath.contains("${File.separator}.gradle${File.separator}")
                }
                .forEach { xmlFiles.add(it) }
        }

        // 2. Include all XML resource files under the res/ directory
        if (resDir.isDirectory) {
            xmlFiles.addAll(
                resDir.walkTopDown()
                    .filter { it.isFile && it.extension == "xml" }
            )
        }

        return xmlFiles.distinct()
    }

    private fun collectValueFiles(): List<File> {
        if (!resDir.isDirectory) return emptyList()
        return resDir.walkTopDown()
            .filter { file ->
                file.isFile &&
                        file.extension == "xml" &&
                        file.parentFile?.name?.startsWith("values") == true
            }
            .toList()
    }

    private fun collectDrawableFiles(): List<File> {
        if (!resDir.isDirectory) return emptyList()
        return resDir.walkTopDown()
            .filter { file ->
                file.isFile &&
                        file.parentFile?.name?.let { it.startsWith("drawable") || it.startsWith("mipmap") } == true
            }
            .toList()
    }

    private fun collectLayoutFiles(): List<File> {
        if (!resDir.isDirectory) return emptyList()
        return resDir.walkTopDown()
            .filter { file ->
                file.isFile &&
                        file.extension == "xml" &&
                        file.parentFile?.name?.startsWith("layout") == true
            }
            .toList()
    }

    private fun collectRawFiles(): List<File> {
        if (!resDir.isDirectory) return emptyList()
        return resDir.walkTopDown()
            .filter { file ->
                file.isFile &&
                        file.parentFile?.name?.startsWith("raw") == true
            }
            .toList()
    }

    /**
     * Returns a human-readable summary of the scanned project.
     */
    fun summary(): String = buildString {
        appendLine("Project root : ${projectRoot.absolutePath}")
        appendLine("Source files : ${sourceFiles.size}")
        appendLine("XML resources: ${resourceXmlFiles.size}")
        appendLine("Value files  : ${valueFiles.size}")
        appendLine("Drawables    : ${drawableFiles.size}")
        appendLine("Layouts      : ${layoutFiles.size}")
    }
}
