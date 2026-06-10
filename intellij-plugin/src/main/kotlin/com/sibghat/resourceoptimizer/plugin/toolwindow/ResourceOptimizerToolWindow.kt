package com.sibghat.resourceoptimizer.plugin.toolwindow

import com.intellij.icons.AllIcons
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.ui.JBColor
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.sibghat.resourceoptimizer.core.model.ResourceReport
import com.sibghat.resourceoptimizer.plugin.services.AnalysisService
import com.sibghat.resourceoptimizer.plugin.ui.ResourceTreePanel
import java.awt.*
import javax.swing.*
import javax.swing.border.EmptyBorder

/**
 * The main Tool Window panel for the Android Resource Optimizer.
 *
 * Layout:
 * ┌─────────────────────────────────────────────┐
 * │  [Header] ⚙ Android Resource Optimizer      │
 * ├─────────────────────────────────────────────┤
 * │  [Toolbar] [Scan] [Report] [AutoClean Preview] │
 * ├─────────────────────────────────────────────┤
 * │  [Status bar]  Analysis complete — 12 issues│
 * ├─────────────────────────────────────────────┤
 * │  [Tree view]                                │
 * │   📝 Unused Strings (3)                     │
 * │   🖼  Unused Drawables (5)                  │
 * │   📐 Unused Layouts (0)                     │
 * │   🔁 Duplicate Resources (4)                │
 * ├─────────────────────────────────────────────┤
 * │  [Footer] est. savings: 1.2 MB              │
 * └─────────────────────────────────────────────┘
 */
class ResourceOptimizerToolWindow(private val project: Project) {

    private val analysisService = project.getService(AnalysisService::class.java)
    private val treePanel = ResourceTreePanel(project)

    // ── Status / Footer labels ──────────────────────────────────────────────
    private val statusLabel = JBLabel("Ready — click 'Scan Project' to start analysis.").apply {
        border = EmptyBorder(4, 8, 4, 8)
        foreground = JBColor(Color(80, 80, 80), Color(180, 180, 180))
    }

    private val savingsLabel = JBLabel("Estimated savings: —").apply {
        border = EmptyBorder(4, 8, 4, 8)
        font = font.deriveFont(Font.BOLD)
        foreground = JBColor(Color(30, 130, 60), Color(80, 200, 120))
    }

    // ── Spinner for in-progress state ───────────────────────────────────────
    private val progressBar = JProgressBar().apply {
        isIndeterminate = true
        isVisible = false
        preferredSize = Dimension(Int.MAX_VALUE, 3)
    }

    // ─── Main component ────────────────────────────────────────────────────

    val content: JComponent by lazy { buildContent() }

    private fun buildContent(): JComponent {
        val panel = SimpleToolWindowPanel(true, true)

        // Toolbar
        panel.toolbar = buildToolbar()

        // Centre content
        val centre = JPanel(BorderLayout()).apply {
            // Thin progress bar at the very top of the content area
            add(progressBar, BorderLayout.NORTH)

            // Tree wrapped in scroll pane
            val scrollPane = ScrollPaneFactory.createScrollPane(treePanel.tree, true)
            add(scrollPane, BorderLayout.CENTER)

            // Status + savings footer
            val footer = JPanel(BorderLayout()).apply {
                border = BorderFactory.createMatteBorder(1, 0, 0, 0, JBColor.border())
                add(statusLabel, BorderLayout.WEST)
                add(savingsLabel, BorderLayout.EAST)
            }
            add(footer, BorderLayout.SOUTH)
        }
        panel.setContent(centre)

        // Register as analysis listener
        analysisService.addListener(object : AnalysisService.AnalysisListener {
            override fun onAnalysisComplete(report: ResourceReport) {
                onReportReady(report)
            }
            override fun onAnalysisError(error: Exception) {
                onError(error)
            }
        })

        return panel
    }

    // ─── Toolbar ───────────────────────────────────────────────────────────

    private fun buildToolbar(): JComponent {
        val toolbar = JPanel(FlowLayout(FlowLayout.LEFT, 4, 4)).apply {
            border = BorderFactory.createMatteBorder(0, 0, 1, 0, JBColor.border())
            background = JBColor(Color(245, 246, 247), Color(50, 51, 52))
        }

        toolbar.add(makeButton("Scan Project", AllIcons.Actions.Find) { scanProject() })
        toolbar.add(makeButton("Generate Report", AllIcons.Actions.GeneratedFolder) { generateReport() })
        toolbar.add(JSeparator(SwingConstants.VERTICAL).apply { preferredSize = Dimension(1, 24) })
        toolbar.add(makeButton("🛡 AutoClean (Preview)", AllIcons.Actions.GC) { previewAutoClean() })

        return toolbar
    }

    private fun makeButton(text: String, icon: Icon? = null, action: () -> Unit): JButton =
        JButton(text, icon).apply {
            isFocusPainted = false
            isOpaque = false
            addActionListener { action() }
        }

    // ─── Actions ───────────────────────────────────────────────────────────

    private fun scanProject() {
        if (analysisService.isRunning()) {
            setStatus("⏳ Analysis already in progress…", false)
            return
        }

        treePanel.clear()
        setStatus("🔍 Scanning project…", true)
        progressBar.isVisible = true

        analysisService.runAnalysis(
            onProgress = { msg -> SwingUtilities.invokeLater { setStatus(msg, true) } },
        )
    }

    private fun generateReport() {
        val report = analysisService.lastReport
        if (report == null) {
            JOptionPane.showMessageDialog(
                content,
                "No report available. Run 'Scan Project' first.",
                "Resource Optimizer",
                JOptionPane.INFORMATION_MESSAGE,
            )
            return
        }
        val reportPath = "${project.basePath}/build/reports/resource-optimizer/report.json"
        JOptionPane.showMessageDialog(
            content,
            "Report saved to:\n$reportPath",
            "Report Generated",
            JOptionPane.INFORMATION_MESSAGE,
        )
    }

    private fun previewAutoClean() {
        val report = analysisService.lastReport
        if (report == null) {
            JOptionPane.showMessageDialog(
                content,
                "No analysis results. Run 'Scan Project' first.",
                "Resource Optimizer",
                JOptionPane.INFORMATION_MESSAGE,
            )
            return
        }
        val totalDeletable = report.unusedStrings.size + report.unusedDrawables.size + report.unusedLayouts.size
        val message = buildString {
            appendLine("AutoClean: Disabled (Preview Mode) — No files will be deleted.")
            appendLine()
            appendLine("Would remove:")
            appendLine("  • ${report.unusedStrings.size} unused string(s)")
            appendLine("  • ${report.unusedDrawables.size} unused drawable(s)")
            appendLine("  • ${report.unusedLayouts.size} unused layout(s)")
            appendLine()
            appendLine("Estimated savings: ${report.estimatedSavingsKb} KB")
            appendLine()
            appendLine("Total: $totalDeletable item(s)")
            appendLine()
            appendLine("⚠  To apply, use ./gradlew resourceOptimize with autoClean=true")
            appendLine("   after reviewing the full report.")
        }
        JOptionPane.showMessageDialog(content, message, "AutoClean (Preview)", JOptionPane.WARNING_MESSAGE)
    }

    // ─── State helpers ─────────────────────────────────────────────────────

    private fun onReportReady(report: ResourceReport) {
        progressBar.isVisible = false
        treePanel.populate(report)
        savingsLabel.text = "Est. savings: ${report.estimatedSavingsKb} KB"

        val status = if (report.isClean) {
            "✅ Project is clean — no issues found!"
        } else {
            "⚠  ${report.totalIssues} issue(s) found — double-click to navigate"
        }
        setStatus(status, false)
    }

    private fun onError(error: Exception) {
        progressBar.isVisible = false
        setStatus("❌ Analysis failed: ${error.message}", false)
    }

    private fun setStatus(message: String, inProgress: Boolean) {
        statusLabel.text = message
        statusLabel.foreground = when {
            inProgress -> JBColor(Color(0, 100, 180), Color(80, 160, 220))
            message.startsWith("✅") -> JBColor(Color(30, 130, 60), Color(80, 200, 120))
            message.startsWith("❌") -> JBColor(Color(180, 30, 30), Color(220, 80, 80))
            else -> JBColor(Color(80, 80, 80), Color(180, 180, 180))
        }
    }
}
