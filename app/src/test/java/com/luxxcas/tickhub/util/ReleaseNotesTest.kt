package com.luxxcas.tickhub.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** JVM 测试：GitHub Release Markdown 转手机端分段排版。 */
class ReleaseNotesTest {

    private val sample = """
        ## [1.2.0] - 2026-12-25

        全新 TickHub 正式版。

        > **升级提示**：从 beta32 及更早版本升级需重新登录一次。

        ### 全新界面
        - 支持`深色模式`与**英文界面**
        - 卡片长按拖拽排序
    """.trimIndent()

    @Test
    fun `parses headings notices bullets and paragraphs stripping markdown`() {
        val blocks = ReleaseNotes.parse(sample)
        assertTrue(blocks[0] is ReleaseNoteBlock.Paragraph)
        assertEquals("全新 TickHub 正式版。", (blocks[0] as ReleaseNoteBlock.Paragraph).text)
        assertTrue(blocks[1] is ReleaseNoteBlock.Notice)
        assertEquals("升级提示：从 beta32 及更早版本升级需重新登录一次。", (blocks[1] as ReleaseNoteBlock.Notice).text)
        assertTrue(blocks[2] is ReleaseNoteBlock.Section)
        assertEquals("全新界面", (blocks[2] as ReleaseNoteBlock.Section).text)
        assertTrue(blocks[3] is ReleaseNoteBlock.Bullet)
        assertEquals("支持深色模式与英文界面", (blocks[3] as ReleaseNoteBlock.Bullet).text)
        assertTrue(blocks[4] is ReleaseNoteBlock.Bullet)
    }

    @Test
    fun `no raw markdown markers remain in rendered text`() {
        val rendered = ReleaseNotes.parse(sample).joinToString("\n") {
            when (it) {
                is ReleaseNoteBlock.Section -> it.text
                is ReleaseNoteBlock.Notice -> it.text
                is ReleaseNoteBlock.Bullet -> it.text
                is ReleaseNoteBlock.Paragraph -> it.text
            }
        }
        for (marker in listOf("##", "###", "**", "`", "> ")) {
            assertFalse("marker leaked: $marker", rendered.contains(marker))
        }
    }
}
