package com.sibghat.resourceoptimizer.core.util

import com.sibghat.resourceoptimizer.core.model.ResourceReport
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okio.buffer
import okio.sink
import java.io.File

/**
 * Handles serialisation of [ResourceReport] to / from JSON using
 * kotlinx.serialization.
 */
object ReportSerializer {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    /**
     * Serialises [report] to a pretty-printed JSON string.
     */
    fun toJson(report: ResourceReport): String =
        json.encodeToString(report)

    /**
     * Writes [report] as pretty-printed JSON to [outputFile].
     * Parent directories are created automatically.
     */
    fun writeToFile(report: ResourceReport, outputFile: File) {
        outputFile.parentFile?.mkdirs()
        val jsonString = toJson(report)
        outputFile.sink().buffer().use { sink ->
            sink.writeUtf8(jsonString)
        }
    }

    /**
     * Reads and deserialises a [ResourceReport] from [file].
     *
     * @throws IllegalArgumentException if [file] does not exist or cannot be parsed.
     */
    fun fromFile(file: File): ResourceReport {
        require(file.exists()) { "Report file not found: ${file.absolutePath}" }
        return json.decodeFromString(file.readText(Charsets.UTF_8))
    }

    /**
     * Attempts to deserialise [jsonString] into a [ResourceReport].
     * Returns null on failure.
     */
    fun fromJsonOrNull(jsonString: String): ResourceReport? = runCatching {
        json.decodeFromString<ResourceReport>(jsonString)
    }.getOrNull()
}
