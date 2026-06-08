package com.sibghat.resourceoptimizer.plugin.services

import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.sibghat.resourceoptimizer.core.ResourceOptimizerEngine
import com.sibghat.resourceoptimizer.core.model.ResourceReport
import com.sibghat.resourceoptimizer.core.util.ReportSerializer
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Project-scoped IntelliJ service that owns the analysis lifecycle.
 *
 * This service:
 * - Runs the [ResourceOptimizerEngine] on a background thread so it never
 *   blocks the EDT.
 * - Caches the last [ResourceReport] for display in the Tool Window.
 * - Notifies registered [AnalysisListener]s when a new report is ready.
 *
 * It is declared as a `projectService` in plugin.xml and obtained via
 * `project.getService(AnalysisService::class.java)`.
 */
@Service(Service.Level.PROJECT)
class AnalysisService(private val project: Project) {

    private val log = Logger.getInstance(AnalysisService::class.java)

    /** True while an analysis is currently running. */
    private val running = AtomicBoolean(false)

    /** Most recent report produced, or null if no analysis has run yet. */
    @Volatile
    var lastReport: ResourceReport? = null
        private set

    /** Registered listeners notified when a report completes. */
    private val listeners = mutableListOf<AnalysisListener>()

    fun addListener(listener: AnalysisListener) = listeners.add(listener)
    fun removeListener(listener: AnalysisListener) = listeners.remove(listener)

    /**
     * Runs the full resource analysis asynchronously on a background thread.
     *
     * @param onProgress  Called on the background thread with incremental log messages.
     * @param onComplete  Called on the EDT with the final [ResourceReport] (or null on error).
     */
    fun runAnalysis(
        onProgress: (String) -> Unit = {},
        onComplete: (ResourceReport?) -> Unit = {},
    ) {
        if (!running.compareAndSet(false, true)) {
            log.info("Analysis already running, skipping duplicate request.")
            return
        }

        Thread {
            try {
                val projectRoot = File(project.basePath ?: run {
                    onProgress("❌ Could not determine project root.")
                    onComplete(null)
                    return@Thread
                })

                val engine = ResourceOptimizerEngine(projectRoot, onProgress)
                val report = engine.analyze()
                lastReport = report

                // Write report to build/reports/resource-optimizer/report.json
                val reportFile = File(projectRoot, "build/reports/resource-optimizer/report.json")
                ReportSerializer.writeToFile(report, reportFile)
                onProgress("📄 Report saved: ${reportFile.absolutePath}")

                com.intellij.openapi.application.ApplicationManager.getApplication()
                    .invokeLater {
                        listeners.forEach { it.onAnalysisComplete(report) }
                        onComplete(report)
                    }
            } catch (e: Exception) {
                log.error("Resource analysis failed", e)
                com.intellij.openapi.application.ApplicationManager.getApplication()
                    .invokeLater {
                        listeners.forEach { it.onAnalysisError(e) }
                        onComplete(null)
                    }
            } finally {
                running.set(false)
            }
        }.also {
            it.name = "ResourceOptimizer-Analysis"
            it.isDaemon = true
        }.start()
    }

    /** @return true if an analysis is currently in progress. */
    fun isRunning(): Boolean = running.get()

    // ─── Listener interface ────────────────────────────────────────────────

    interface AnalysisListener {
        fun onAnalysisComplete(report: ResourceReport) {}
        fun onAnalysisError(error: Exception) {}
    }
}
