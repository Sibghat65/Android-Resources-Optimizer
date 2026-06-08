package com.sibghat.resourceoptimizer.core.model

import kotlinx.serialization.Serializable

/**
 * Represents a group of resources that are duplicates of each other.
 *
 * @property type        "image", "string", or other resource type category
 * @property hash        Content hash (MD5/SHA-256) used to detect duplicates; null for value-based duplicates
 * @property files       List of project-relative paths that share the same content
 * @property value       For string duplicates: the duplicated string value
 * @property estimatedWasteKb  Estimated wasted disk space (only one copy is needed)
 */
@Serializable
data class DuplicateGroup(
    val type: String,
    val hash: String? = null,
    val files: List<String>,
    val value: String? = null,
    val estimatedWasteKb: Double = 0.0,
)
