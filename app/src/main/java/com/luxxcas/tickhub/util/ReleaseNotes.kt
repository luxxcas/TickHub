package com.luxxcas.tickhub.util

/**
 * 手机端可读的更新日志分段结构，避免把 GitHub Release 的 Markdown 原文直接显示给用户。
 */
sealed interface ReleaseNoteBlock {
    data class Section(val text: String) : ReleaseNoteBlock
    data class Notice(val text: String) : ReleaseNoteBlock
    data class Bullet(val text: String) : ReleaseNoteBlock
    data class Paragraph(val text: String) : ReleaseNoteBlock
}

/**
 * 将 GitHub Release 的 Markdown 正文转为可分段渲染的纯文本（无第三方依赖）。
 *
 * - 跳过与弹窗标题重复的版本标题行（`## [1.2.0] - ...`）
 * - `### xxx` → [ReleaseNoteBlock.Section]
 * - `> xxx` → [ReleaseNoteBlock.Notice]
 * - `- xxx` → [ReleaseNoteBlock.Bullet]
 * - 其余非空行 → [ReleaseNoteBlock.Paragraph]
 * - 清理 `**`、反引号、行首 `#` 与 `>` 等 Markdown 标记
 */
object ReleaseNotes {
    private val VERSION_HEADING = Regex("^#{1,2}\\s*\\[?v?\\d+\\.\\d+\\.\\d+[^\\]]*\\]?.*$")
    private val HEADING = Regex("^#{1,6}\\s*(.+)$")
    private val QUOTE = Regex("^>\\s*(.+)$")
    private val BULLET = Regex("^[-*]\\s+(.+)$")

    fun parse(raw: String): List<ReleaseNoteBlock> = buildList {
        var skipVersionHeading = true
        raw.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            if (skipVersionHeading && VERSION_HEADING.matches(trimmed)) {
                skipVersionHeading = false
                return@forEach
            }
            skipVersionHeading = false
            val plain = clean(trimmed)
            if (plain.isEmpty()) return@forEach
            when {
                QUOTE.matches(trimmed) -> add(ReleaseNoteBlock.Notice(clean(QUOTE.find(trimmed)!!.groupValues[1])))
                HEADING.matches(trimmed) -> add(ReleaseNoteBlock.Section(clean(HEADING.find(trimmed)!!.groupValues[1])))
                BULLET.matches(trimmed) -> add(ReleaseNoteBlock.Bullet(clean(BULLET.find(trimmed)!!.groupValues[1])))
                else -> add(ReleaseNoteBlock.Paragraph(plain))
            }
        }
    }

    private fun clean(text: String): String = text
        .replace("**", "")
        .replace("`", "")
        .replace(Regex("^\\s*[#>]+\\s*"), "")
        .trim()
}
