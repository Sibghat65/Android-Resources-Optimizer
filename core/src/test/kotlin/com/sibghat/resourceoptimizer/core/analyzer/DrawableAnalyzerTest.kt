package com.sibghat.resourceoptimizer.core.analyzer

import com.sibghat.resourceoptimizer.core.scanner.ProjectScanner
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DrawableAnalyzerTest {

    @TempDir
    lateinit var tempDir: File

    private lateinit var drawableDir: File
    private lateinit var srcDir: File

    @BeforeEach
    fun setup() {
        drawableDir = File(tempDir, "src/main/res/drawable").also { it.mkdirs() }
        srcDir = File(tempDir, "src/main/kotlin").also { it.mkdirs() }
    }

    @Test
    fun `detects unused drawable`() {
        File(drawableDir, "ic_used.xml").writeText("<vector/>")
        File(drawableDir, "ic_unused.xml").writeText("<vector/>")
        File(srcDir, "Main.kt").writeText("val icon = R.drawable.ic_used")

        val result = DrawableAnalyzer(ProjectScanner(tempDir)).analyze()

        assertEquals(1, result.unusedDrawables.size)
        assertEquals("ic_unused", result.unusedDrawables.first().name)
    }

    @Test
    fun `detects drawable used in XML`() {
        File(drawableDir, "bg_card.xml").writeText("<shape/>")
        val layoutDir = File(tempDir, "src/main/res/layout").also { it.mkdirs() }
        File(layoutDir, "card.xml").writeText("""<View android:background="@drawable/bg_card"/>""")

        val result = DrawableAnalyzer(ProjectScanner(tempDir)).analyze()
        assertTrue(result.unusedDrawables.isEmpty())
    }

    @Test
    fun `detects Compose painterResource usage`() {
        File(drawableDir, "ic_compose.xml").writeText("<vector/>")
        File(srcDir, "Screen.kt").writeText(
            """
            @Composable fun Img() = Image(painter = painterResource(R.drawable.ic_compose))
            """.trimIndent()
        )

        val result = DrawableAnalyzer(ProjectScanner(tempDir)).analyze()
        assertTrue(result.unusedDrawables.isEmpty())
    }

    @Test
    fun `handles empty drawables directory`() {
        val result = DrawableAnalyzer(ProjectScanner(tempDir)).analyze()
        assertTrue(result.unusedDrawables.isEmpty())
        assertTrue(result.resourceMap.isEmpty())
    }

    @Test
    fun `detects unused drawable across multiple density folders`() {
        val xhdpiDir = File(tempDir, "src/main/res/drawable-xhdpi").also { it.mkdirs() }
        File(drawableDir, "ic_unused.xml").writeText("<vector/>")
        File(xhdpiDir, "ic_unused.xml").writeText("<vector/>")

        val result = DrawableAnalyzer(ProjectScanner(tempDir)).analyze()

        assertEquals(2, result.unusedDrawables.size)
        val names = result.unusedDrawables.map { it.name }
        val files = result.unusedDrawables.map { it.file }
        assertTrue(names.all { it == "ic_unused" })
        assertTrue(files.contains("src/main/res/drawable/ic_unused.xml"))
        assertTrue(files.contains("src/main/res/drawable-xhdpi/ic_unused.xml"))
    }
}
