package com.sibghat.resourceoptimizer.plugin.actions

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.wm.ToolWindowManager
import com.sibghat.resourceoptimizer.plugin.services.AnalysisService

/**
 * "Scan Project Resources" action available under Tools → Resource Optimizer.
 *
 * Triggers the background analysis and brings the Resource Optimizer Tool Window
 * to the front so the user can see real-time progress.
 */
class ScanProjectAction : AnAction(), DumbAware {

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val service = project.getService(AnalysisService::class.java)

        if (service.isRunning()) return

        // Activate the tool window so users can see progress
        ToolWindowManager.getInstance(project)
            .getToolWindow("Resource Optimizer")
            ?.activate(null)

        service.runAnalysis(
            onProgress = { /* progress is reflected in the tool window status label */ },
        )
    }

    override fun update(e: AnActionEvent) {
        val project = e.project
        val service = project?.getService(AnalysisService::class.java)
        e.presentation.isEnabled = project != null && service?.isRunning() == false
        e.presentation.text = if (service?.isRunning() == true) "Scanning…" else "Scan Project Resources"
    }
}
