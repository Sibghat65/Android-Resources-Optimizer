package com.sibghat.resourceoptimizer.core.model

import kotlinx.serialization.Serializable

/**
 * A single resource entry (string, drawable, layout) discovered in the project.
 *
 * @property name      The resource name without prefix (e.g. "login_title")
 * @property file      Project-relative path to the resource file
 * @property line      Line number inside the resource file (1-based; null for binary assets)
 * @property type      Category of the resource
 */
@Serializable
data class ResourceEntry(
    val name: String,
    val file: String,
    val line: Int? = null,
    val type: ResourceType = ResourceType.UNKNOWN,
)

@Serializable
enum class ResourceType {
    STRING,
    DRAWABLE,
    LAYOUT,
    COLOR,
    DIMENSION,
    RAW,
    UNKNOWN,
}
