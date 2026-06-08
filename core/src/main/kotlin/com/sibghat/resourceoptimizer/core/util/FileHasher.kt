package com.sibghat.resourceoptimizer.core.util

import okio.Buffer
import okio.HashingSink
import okio.blackholeSink
import okio.buffer
import okio.source
import java.io.File
import java.security.MessageDigest

/**
 * Utility object for computing cryptographic file hashes.
 *
 * Uses Okio's [HashingSink] for efficient streaming computation — the entire file
 * is never loaded into memory as a single byte array.
 */
object FileHasher {

    /**
     * Computes the MD5 hash of [file] and returns it as a lowercase hex string.
     *
     * MD5 is sufficient for duplicate-detection purposes (speed over security).
     */
    fun md5(file: File): String {
        if (!file.exists() || !file.isFile) return ""
        val sink = HashingSink.md5(blackholeSink())
        file.source().buffer().use { source ->
            sink.buffer().use { bufferedSink ->
                bufferedSink.writeAll(source)
            }
        }
        return sink.hash.hex()
    }

    /**
     * Computes the SHA-256 hash of [file] and returns it as a lowercase hex string.
     *
     * Prefer this when more collision resistance is needed (e.g., security audits).
     */
    fun sha256(file: File): String {
        if (!file.exists() || !file.isFile) return ""
        val sink = HashingSink.sha256(blackholeSink())
        file.source().buffer().use { source ->
            sink.buffer().use { bufferedSink ->
                bufferedSink.writeAll(source)
            }
        }
        return sink.hash.hex()
    }

    /**
     * Returns the size of [file] in kilobytes (rounded to 2 decimal places).
     */
    fun fileSizeKb(file: File): Double =
        if (file.exists()) file.length().toDouble() / 1024.0 else 0.0

    /**
     * Computes a content hash for text files, normalising line endings and
     * leading/trailing whitespace so minor formatting differences are ignored.
     */
    fun normalizedTextHash(file: File): String {
        if (!file.exists() || !file.isFile) return ""
        val normalised = file.readText()
            .replace("\r\n", "\n")
            .trim()
        val digest = MessageDigest.getInstance("MD5")
        val bytes = digest.digest(normalised.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
