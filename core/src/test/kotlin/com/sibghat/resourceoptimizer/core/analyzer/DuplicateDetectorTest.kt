package com.sibghat.resourceoptimizer.core.analyzer

import com.sibghat.resourceoptimizer.core.scanner.ProjectScanner
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DuplicateDetectorTest {

    @TempDir
    lateinit var tempDir: File

    private lateinit var drawableDir: File
    private lateinit var valuesDir: File

    @BeforeEach
    fun setup() {
        drawableDir = File(tempDir, "src/main/res/drawable").also { it.mkdirs() }
        valuesDir = File(tempDir, "src/main/res/values").also { it.mkdirs() }
    }

    @Test
    fun `detects duplicate images by hash`() {
        val content = ByteArray(64) { it.toByte() }
        File(drawableDir, "icon_a.png").writeBytes(content)
        File(drawableDir, "icon_b.png").writeBytes(content)
        File(drawableDir, "icon_unique.png").writeBytes(ByteArray(64) { (it + 1).toByte() })

        val groups = DuplicateDetector(ProjectScanner(tempDir)).detect()

        val imageGroups = groups.filter { it.type == "image" }
        assertEquals(1, imageGroups.size)
        assertEquals(2, imageGroups.first().files.size)
    }

    @Test
    fun `detects duplicate string values`() {
        File(valuesDir, "strings.xml").writeText(
            """
            <resources>
                <string name="ok_button">OK</string>
                <string name="confirm_button">OK</string>
                <string name="cancel_button">Cancel</string>
            </resources>
            """.trimIndent()
        )

        val groups = DuplicateDetector(ProjectScanner(tempDir)).detect()
        val stringGroups = groups.filter { it.type == "string" }
        assertEquals(1, stringGroups.size)
        assertEquals(2, stringGroups.first().files.size)
    }

    @Test
    fun `normalises whitespace in string comparison`() {
        File(valuesDir, "strings.xml").writeText(
            """
            <resources>
                <string name="a">Hello World</string>
                <string name="b">Hello  World</string>
            </resources>
            """.trimIndent()
        )

        val groups = DuplicateDetector(ProjectScanner(tempDir)).detect()
        val stringGroups = groups.filter { it.type == "string" }
        // "Hello World" and "Hello  World" normalise to the same value
        assertEquals(1, stringGroups.size)
    }

    @Test
    fun `returns empty when no duplicates`() {
        File(drawableDir, "a.png").writeBytes(ByteArray(8) { it.toByte() })
        File(drawableDir, "b.png").writeBytes(ByteArray(8) { (it + 10).toByte() })

        val groups = DuplicateDetector(ProjectScanner(tempDir)).detect()
        assertTrue(groups.isEmpty())
    }
}
