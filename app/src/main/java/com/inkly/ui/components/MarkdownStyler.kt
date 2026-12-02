package com.inkly.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.sp

/**
 * 编辑时实时给 Markdown 上样式：标题变大、粗体变粗、代码变底色、双链变主题色。
 * 只改样式不改文本，光标位置不受影响。
 */
class MarkdownStyler(
    private val headingColor: Color,
    private val codeBg: Color,
    private val linkColor: Color,
    private val muted: Color
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        return TransformedText(style(text), OffsetMapping.Identity)
    }

    private fun style(text: AnnotatedString): AnnotatedString {
        val builder = AnnotatedString.Builder(text)
        val raw = text.text

        // 行级：标题与引用
        var pos = 0
        raw.split('\n').forEach { line ->
            val start = pos
            val end = pos + line.length
            when {
                line.startsWith("### ") ->
                    builder.addStyle(SpanStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = headingColor), start, end)
                line.startsWith("## ") ->
                    builder.addStyle(SpanStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, color = headingColor), start, end)
                line.startsWith("# ") ->
                    builder.addStyle(SpanStyle(fontSize = 23.sp, fontWeight = FontWeight.Bold, color = headingColor), start, end)
                line.startsWith("> ") ->
                    builder.addStyle(SpanStyle(color = muted, fontStyle = FontStyle.Italic), start, end)
            }
            pos = end + 1
        }

        // 行内：粗体
        Regex("""\*\*([^*\n]+?)\*\*""").findAll(raw).forEach { m ->
            builder.addStyle(SpanStyle(fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
        }
        // 行内：斜体
        Regex("""(?<!\*)\*(?!\*)([^*\n]+?)\*(?!\*)""").findAll(raw).forEach { m ->
            builder.addStyle(SpanStyle(fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
        // 行内代码
        Regex("""`([^`\n]+)`""").findAll(raw).forEach { m ->
            builder.addStyle(
                SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg, color = headingColor),
                m.range.first, m.range.last + 1
            )
        }
        // 双链
        Regex("""\[\[([^\]\n]+)\]\]""").findAll(raw).forEach { m ->
            builder.addStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
        }
        // 嵌入
        Regex("""!\[\[([^\]\n]+)\]\]""").findAll(raw).forEach { m ->
            builder.addStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
        }
        // 待办
        Regex("""(?m)^(\s*)- \[( |x|X)\]""").findAll(raw).forEach { m ->
            builder.addStyle(SpanStyle(color = if (m.groupValues[2].isBlank()) muted else linkColor), m.range.first, m.range.last + 1)
        }
        return builder.toAnnotatedString()
    }
}

data class Heading(val level: Int, val title: String, val offset: Int)

fun extractHeadings(text: String): List<Heading> {
    val result = mutableListOf<Heading>()
    var pos = 0
    text.split('\n').forEach { line ->
        val m = Regex("""^(#{1,6})\s+(.+)$""").find(line)
        if (m != null) {
            result.add(Heading(m.groupValues[1].length, m.groupValues[2].trim(), pos + m.range.first))
        }
        pos += line.length + 1
    }
    return result
}
