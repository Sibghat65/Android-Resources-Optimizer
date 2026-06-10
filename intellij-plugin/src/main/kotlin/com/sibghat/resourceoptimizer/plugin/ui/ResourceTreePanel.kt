package com.sibghat.resourceoptimizer.plugin.ui

import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.DoubleClickListener
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.treeStructure.Tree
import com.sibghat.resourceoptimizer.core.model.ResourceEntry
import com.sibghat.resourceoptimizer.core.model.ResourceReport
import java.awt.Font
import java.awt.event.MouseEvent
import java.io.File
import javax.swing.JTree
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel

/**
 * A [JTree]-based panel that renders a [ResourceReport] in a navigable tree.
 *
 * Tree structure:
 * ```
 * ── 📝 Unused Strings (N)
 *    ├── string_name  [res/values/strings.xml:12]
 *    └── …
 * ── 🖼 Unused Drawables (N)
 *    └── …
 * ── 📐 Unused Layouts (N)
 *    └── …
 * ── 🔁 Duplicate Resources (N)
 *    ├── [image] hash=abc123
 *    │   ├── res/drawable/icon_a.png
 *    │   └── res/drawable/icon_b.png
 *    └── …
 * ```
 *
 * Double-clicking a leaf node navigates to the file in the editor.
 */
class ResourceTreePanel(private val project: Project) {

    val tree: Tree = Tree(DefaultTreeModel(DefaultMutableTreeNode("No results yet"))).apply {
        isRootVisible = false
        setCellRenderer(ResourceTreeCellRenderer())
        
        object : DoubleClickListener() {
            override fun onDoubleClick(event: MouseEvent): Boolean {
                navigateToSelection(event)
                return true
            }
        }.installOn(this)
    }

    // ─── Public API ────────────────────────────────────────────────────────

    /**
     * Replaces the tree content with [report] data.
     * Must be called on the EDT.
     */
    fun populate(report: ResourceReport) {
        val root = DefaultMutableTreeNode("Results")

        root.add(buildStringNodes(report))
        root.add(buildDrawableNodes(report))
        root.add(buildLayoutNodes(report))
        root.add(buildDuplicateNodes(report))

        (tree.model as DefaultTreeModel).setRoot(root)
        expandAll()
    }

    /** Clears the tree back to an empty state. */
    fun clear() {
        (tree.model as DefaultTreeModel).setRoot(
            DefaultMutableTreeNode("No results — click 'Scan Project' to start")
        )
    }

    // ─── Tree builders ─────────────────────────────────────────────────────

    private fun buildStringNodes(report: ResourceReport): DefaultMutableTreeNode {
        val node = DefaultMutableTreeNode(
            NodeData("📝 Unused Strings", report.unusedStrings.size, NodeType.CATEGORY)
        )
        report.unusedStrings.forEach { entry ->
            node.add(DefaultMutableTreeNode(NodeData.fromEntry(entry, NodeType.STRING)))
        }
        return node
    }

    private fun buildDrawableNodes(report: ResourceReport): DefaultMutableTreeNode {
        val node = DefaultMutableTreeNode(
            NodeData("🖼  Unused Drawables", report.unusedDrawables.size, NodeType.CATEGORY)
        )
        report.unusedDrawables.forEach { entry ->
            node.add(DefaultMutableTreeNode(NodeData.fromEntry(entry, NodeType.DRAWABLE)))
        }
        return node
    }

    private fun buildLayoutNodes(report: ResourceReport): DefaultMutableTreeNode {
        val node = DefaultMutableTreeNode(
            NodeData("📐 Unused Layouts", report.unusedLayouts.size, NodeType.CATEGORY)
        )
        report.unusedLayouts.forEach { entry ->
            node.add(DefaultMutableTreeNode(NodeData.fromEntry(entry, NodeType.LAYOUT)))
        }
        return node
    }

    private fun buildDuplicateNodes(report: ResourceReport): DefaultMutableTreeNode {
        val node = DefaultMutableTreeNode(
            NodeData("🔁 Duplicate Resources", report.duplicateResources.size, NodeType.CATEGORY)
        )
        report.duplicateResources.forEach { group ->
            val groupLabel = buildString {
                append("[${group.type}]")
                group.hash?.let { append(" hash=${it.take(8)}…") }
                group.value?.let { append(" \"${it.take(30)}\"") }
                if (group.estimatedWasteKb > 0) append(" (~${"%.1f".format(group.estimatedWasteKb)} KB waste)")
            }
            val groupNode = DefaultMutableTreeNode(
                NodeData(groupLabel, group.files.size, NodeType.DUPLICATE_GROUP)
            )
            group.files.forEach { filePath ->
                groupNode.add(
                    DefaultMutableTreeNode(NodeData(filePath, 0, NodeType.FILE, filePath))
                )
            }
            node.add(groupNode)
        }
        return node
    }

    // ─── Navigation ────────────────────────────────────────────────────────

    private fun navigateToSelection(e: MouseEvent? = null) {
        val selected = if (e != null) {
            val path = tree.getPathForLocation(e.x, e.y) ?: return
            path.lastPathComponent as? DefaultMutableTreeNode ?: return
        } else {
            tree.lastSelectedPathComponent as? DefaultMutableTreeNode ?: return
        }
        val data = selected.userObject as? NodeData ?: return
        val filePath = data.filePath ?: return

        // Strip line number suffix if present (e.g. "src/Main.kt:42" → "src/Main.kt", line=42)
        val colonIndex = filePath.lastIndexOf(':')
        val (relativePath, lineNumber) = if (colonIndex > 0) {
            val maybeNum = filePath.substring(colonIndex + 1).toIntOrNull()
            if (maybeNum != null) filePath.substring(0, colonIndex) to (maybeNum - 1)
            else filePath to 0
        } else filePath to 0

        val absolutePath = File(project.basePath ?: return, relativePath).absolutePath
        val vFile = LocalFileSystem.getInstance().findFileByPath(absolutePath) ?: return
        OpenFileDescriptor(project, vFile, lineNumber, 0).navigate(true)
    }

    private fun expandAll() {
        var row = 0
        while (row < tree.rowCount) {
            tree.expandRow(row++)
        }
    }

    // ─── Data model ────────────────────────────────────────────────────────

    data class NodeData(
        val label: String,
        val count: Int = 0,
        val type: NodeType = NodeType.FILE,
        val filePath: String? = null,
    ) {
        companion object {
            fun fromEntry(entry: ResourceEntry, type: NodeType): NodeData = NodeData(
                label = entry.name,
                type = type,
                filePath = entry.file + (entry.line?.let { ":$it" } ?: ""),
            )
        }
    }

    enum class NodeType { CATEGORY, STRING, DRAWABLE, LAYOUT, DUPLICATE_GROUP, FILE }
}

/**
 * Custom cell renderer that styles category nodes, leaf nodes, and file paths
 * distinctly using IntelliJ's [ColoredTreeCellRenderer].
 */
private class ResourceTreeCellRenderer : ColoredTreeCellRenderer() {
    override fun customizeCellRenderer(
        tree: JTree,
        value: Any?,
        selected: Boolean,
        expanded: Boolean,
        leaf: Boolean,
        row: Int,
        hasFocus: Boolean,
    ) {
        val node = value as? DefaultMutableTreeNode ?: return
        val data = node.userObject as? ResourceTreePanel.NodeData

        if (data == null) {
            append(node.userObject.toString(), SimpleTextAttributes.REGULAR_ATTRIBUTES)
            return
        }

        when (data.type) {
            ResourceTreePanel.NodeType.CATEGORY -> {
                append(
                    data.label,
                    SimpleTextAttributes(SimpleTextAttributes.STYLE_BOLD, null),
                )
                if (data.count > 0) {
                    append(
                        "  ${data.count}",
                        SimpleTextAttributes(
                            SimpleTextAttributes.STYLE_ITALIC,
                            java.awt.Color(150, 150, 150),
                        ),
                    )
                }
            }
            ResourceTreePanel.NodeType.DUPLICATE_GROUP -> {
                append(data.label, SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES)
            }
            ResourceTreePanel.NodeType.FILE -> {
                val colonIdx = data.label.lastIndexOf(':')
                val (path, line) = if (colonIdx > 0 && data.label.substring(colonIdx + 1).toIntOrNull() != null) {
                    data.label.substring(0, colonIdx) to ":${data.label.substring(colonIdx + 1)}"
                } else data.label to ""

                append(path, SimpleTextAttributes.LINK_PLAIN_ATTRIBUTES)
                if (line.isNotEmpty()) {
                    append(line, SimpleTextAttributes(SimpleTextAttributes.STYLE_ITALIC, java.awt.Color(120, 120, 120)))
                }
            }
            else -> {
                append(data.label, SimpleTextAttributes.REGULAR_ATTRIBUTES)
                data.filePath?.let { path ->
                    val display = if (path.length > 60) "…${path.takeLast(57)}" else path
                    append("  $display", SimpleTextAttributes.GRAY_ITALIC_ATTRIBUTES)
                }
            }
        }
    }
}
