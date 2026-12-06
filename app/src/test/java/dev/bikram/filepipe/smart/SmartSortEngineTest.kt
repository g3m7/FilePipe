package dev.bikram.filepipe.smart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SmartSortEngineTest {
    @get:Rule val tmp = TemporaryFolder()

    private val classifier = SmartClassifier(
        """
        [الأشخاص]
        Me: احمد سالم
        [انواع المستندات]
        توكيل
        [المواضيع]
        Education/Programming: برمجة
        """.trimIndent()
    )

    @Test fun copyThenUndoKeepsOriginals() {
        val src = tmp.newFolder("testIn")
        val dest = File(tmp.root, "Sorted")
        File(src, "توكيل احمد سالم.jpg").writeText("aaa")
        File(src, "محاضرة برمجة.pdf").writeText("bbb")
        File(src, "غير معروف.txt").writeText("ccc")

        val plan = SmartSortEngine.plan(src, classifier)
        assertEquals(3, plan.size)

        val done = SmartSortEngine.copyAll(plan, dest)
        assertEquals(2, done.size)
        assertTrue(File(dest, "Documents/Me/توكيل احمد سالم.jpg").exists())
        assertTrue(File(dest, "Education/Programming/محاضرة برمجة.pdf").exists())
        assertEquals(3, src.listFiles()!!.size) // originals untouched

        assertEquals(2, SmartSortEngine.undoLast(dest))
        assertTrue(!File(dest, "Documents/Me/توكيل احمد سالم.jpg").exists())
        assertEquals(3, src.listFiles()!!.size)
    }

    @Test fun existingNameGetsSuffixInsteadOfOverwrite() {
        val src = tmp.newFolder("in2")
        val dest = File(tmp.root, "S2")
        File(src, "توكيل احمد سالم.jpg").writeText("new")
        File(dest, "Documents/Me").mkdirs()
        File(dest, "Documents/Me/توكيل احمد سالم.jpg").writeText("old")
        SmartSortEngine.copyAll(SmartSortEngine.plan(src, classifier), dest)
        assertEquals("old", File(dest, "Documents/Me/توكيل احمد سالم.jpg").readText())
        assertEquals("new", File(dest, "Documents/Me/توكيل احمد سالم (1).jpg").readText())
    }
}
