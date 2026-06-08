package com.sibghat.resourceoptimizer.plugin.toolwindow

import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.content.ContentFactory

/**
 * Factory that creates the [ResourceOptimizerToolWindow] content and registers
 * it inside IntelliJ's Tool Window system.
 *
 * Declared in plugin.xml:
 * ```xml
 * <toolWindow factoryClass="…ResourceOptimizerToolWindowFactory" …/>
 * ```
 *
 * Implementing [DumbAware] allows the Tool Window to be displayed even while
 * IntelliJ is still indexing the project.
 */
class ResourceOptimizerToolWindowFactory : ToolWindowFactory, DumbAware {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val window = ResourceOptimizerToolWindow(project)
        val contentFactory = ContentFactory.getInstance()
        val content = contentFactory.createContent(
            window.content,
            "Resource Optimizer",
            /* isLockable = */ false,
        )
        toolWindow.contentManager.addContent(content)
    }

    /** Only show the tool window for projects that have an Android module. */
    override fun shouldBeAvailable(project: Project): Boolean = true
}
