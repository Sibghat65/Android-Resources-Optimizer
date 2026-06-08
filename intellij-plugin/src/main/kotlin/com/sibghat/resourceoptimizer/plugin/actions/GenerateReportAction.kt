package com.sibghat.resourceoptimizer.plugin.actions

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.vfs.LocalFileSystem
import com.sibghat.resourceoptimizer.core.util.ReportSerializer
import com.sibghat.resourceoptimizer.plugin.services.AnalysisService
import java.io.File

/**
 * "Generate Resource Report" action available under Tools → Resource Optimizer.
 *
 * If an analysis has already run, this action opens the generated report.json
 * in the editor and shows its location in a notification. If no analysis has
 * run yet, it prompts the user to scan first.
 */
class GenerateReportAction : AnAction(), DumbAware {

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val service = project.getService(AnalysisService::class.java)
        val report = service.lastReport

        if (report == null) {
            Messages.showInfoMessage(
                project,
                "No analysis results available.\nPlease run 'Scan Project Resources' first.",
                "Resource Optimizer — No Report",
            )
            return
        }

        val reportFile = File(project.basePath ?: return, "build/reports/resource-optimizer/report.json")

        // Ensure the file exists (it should have been written by the service)
        if (!reportFile.exists()) {
            ReportSerializer.writeToFile(report, reportFile)
        }

        // Open the report file in the IDE editor
        val vFile = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(reportFile)
        if (vFile != null) {
            OpenFileDescriptor(project, vFile).navigate(true)
        }

        Messages.showInfoMessage(
            project,
            buildString {
                appendLine("Report generated successfully!")
                appendLine()
                appendLine("Location:")
                appendLine("  ${reportFile.absolutePath}")
                appendLine()
                appendLine("Summary:")
                appendLine("  Unused strings  : ${report.unusedStrings.size}")
                appendLine("  Unused drawables: ${report.unusedDrawables.size}")
                appendLine("  Unused layouts  : ${report.unusedLayouts.size}")
                appendLine("  Duplicate groups: ${report.duplicateResources.size}")
                appendLine("  Est. savings    : ${report.estimatedSavingsKb} KB")
            },
            "Resource Optimizer — Report Ready",
        )
    }

    override fun update(e: AnActionEvent) {
        val project = e.project
        e.presentation.isEnabled = project != null
    }
}
