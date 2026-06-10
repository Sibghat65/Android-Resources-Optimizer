package com.sibghat.resourceoptimizer.core.analyzer

import com.sibghat.resourceoptimizer.core.scanner.ProjectScanner
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class StringAnalyzerTest {

    @TempDir
    lateinit var tempDir: File

    private lateinit var resDir: File
    private lateinit var srcDir: File

    @BeforeEach
    fun setup() {
        resDir = File(tempDir, "src/main/res/values").also { it.mkdirs() }
        srcDir = File(tempDir, "src/main/kotlin").also { it.mkdirs() }
    }

    @Test
    fun `detects unused string`() {
        File(resDir, "strings.xml").writeText(
            """
            <resources>
                <string name="used_string">Hello</string>
                <string name="unused_string">Goodbye</string>
            </resources>
            """.trimIndent()
        )
        File(srcDir, "Main.kt").writeText(
            """
            class Main {
                fun greet() = getString(R.string.used_string)
            }
            """.trimIndent()
        )

        val scanner = ProjectScanner(tempDir)
        val result = StringAnalyzer(scanner).analyze()

        assertEquals(1, result.unusedStrings.size)
        assertEquals("unused_string", result.unusedStrings.first().name)
    }

    @Test
    fun `detects string used in XML`() {
        File(resDir, "strings.xml").writeText(
            """<resources><string name="app_name">MyApp</string></resources>"""
        )
        val layoutDir = File(tempDir, "src/main/res/layout").also { it.mkdirs() }
        File(layoutDir, "activity_main.xml").writeText(
            """<TextView android:text="@string/app_name"/>"""
        )

        val scanner = ProjectScanner(tempDir)
        val result = StringAnalyzer(scanner).analyze()

        assertTrue(result.unusedStrings.isEmpty(), "app_name should be detected as used via XML")
    }

    @Test
    fun `detects Compose stringResource usage`() {
        File(resDir, "strings.xml").writeText(
            """<resources><string name="title">Title</string></resources>"""
        )
        File(srcDir, "Screen.kt").writeText(
            """
            @Composable fun Screen() {
                Text(stringResource(R.string.title))
            }
            """.trimIndent()
        )

        val scanner = ProjectScanner(tempDir)
        val result = StringAnalyzer(scanner).analyze()

        assertTrue(result.unusedStrings.isEmpty(), "title should be marked as used via Compose")
    }

    @Test
    fun `builds resource map with correct references`() {
        File(resDir, "strings.xml").writeText(
            """<resources><string name="greeting">Hi</string></resources>"""
        )
        File(srcDir, "A.kt").writeText("val x = R.string.greeting")
        File(srcDir, "B.kt").writeText("val y = R.string.greeting")

        val scanner = ProjectScanner(tempDir)
        val result = StringAnalyzer(scanner).analyze()

        val refs = result.resourceMap["R.string.greeting"]
        assertNotNull(refs)
        assertEquals(2, refs!!.size)
    }

    @Test
    fun `returns empty when no value files exist`() {
        val scanner = ProjectScanner(tempDir)
        val result = StringAnalyzer(scanner).analyze()
        assertTrue(result.unusedStrings.isEmpty())
        assertTrue(result.resourceMap.isEmpty())
    }

    @Test
    fun `detects unused string across multiple language value files`() {
        File(resDir, "strings.xml").writeText(
            """
            <resources>
                <string name="unused_string">Goodbye</string>
            </resources>
            """.trimIndent()
        )
        val arResDir = File(tempDir, "src/main/res/values-ar").also { it.mkdirs() }
        File(arResDir, "strings.xml").writeText(
            """
            <resources>
                <string name="unused_string">مع السلامة</string>
            </resources>
            """.trimIndent()
        )

        val scanner = ProjectScanner(tempDir)
        val result = StringAnalyzer(scanner).analyze()

        assertEquals(2, result.unusedStrings.size)
        val names = result.unusedStrings.map { it.name }
        val files = result.unusedStrings.map { it.file }
        assertTrue(names.all { it == "unused_string" })
        assertTrue(files.contains("src/main/res/values/strings.xml"))
        assertTrue(files.contains("src/main/res/values-ar/strings.xml"))
    }
}
