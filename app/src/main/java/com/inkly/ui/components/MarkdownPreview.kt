package com.inkly.ui.components

import android.text.Spannable
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.ForegroundColorSpan
import android.text.style.URLSpan
import android.view.MotionEvent
import android.widget.TextView
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import io.noties.markwon.Markwon
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.ext.tasklist.TaskListPlugin
import java.net.URLDecoder
import java.net.URLEncoder

private val wikiLink = Regex("""\[\[([^\]|]+)(?:\|([^\]]+))?\]\]""")
private val embedLink = Regex("""!\[\[([^\]|]+)(?:\|[^\]]+)?\]\]""")

/** 把 [[标题]] / [[标题|别名]] 预处理成可点击的 Markdown 链接。 */
fun preprocessWikiLinks(markdown: String): String =
    wikiLink.replace(markdown) { m ->
        val title = m.groupValues[1].trim()
        val label = m.groupValues[2].ifBlank { title }.trim()
        val encoded = URLEncoder.encode(title, "UTF-8")
        "[$label](inkly://note/$encoded)"
    }

/** 提取正文中所有 [[标题]]（忽略别名部分）。 */
fun extractWikiLinks(markdown: String): List<String> =
    wikiLink.findAll(markdown).map { it.groupValues[1].trim() }.filter { it.isNotBlank() }.distinct().toList()

/** 提取 ![[标题]] 嵌入引用。 */
fun extractEmbeds(markdown: String): List<String> =
    embedLink.findAll(markdown).map { it.groupValues[1].trim() }.filter { it.isNotBlank() }.distinct().toList()

private class NoteLinkMovementMethod(private val onOpenNote: (String) -> Unit) : LinkMovementMethod() {
    override fun onTouchEvent(widget: TextView, buffer: Spannable, event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val layout = widget.layout
            if (layout != null) {
                val x = event.x.toInt()
                val y = event.y.toInt()
                val line = layout.getLineForVertical(y)
                if (x in 0..layout.width) {
                    val off = layout.getOffsetForHorizontal(line, x.toFloat())
                    val spans = buffer.getSpans(off, off, URLSpan::class.java)
                    spans.firstOrNull()?.let { span ->
                        val url = span.url
                        if (url.startsWith("inkly://note/")) {
                            val title = URLDecoder.decode(url.removePrefix("inkly://note/"), "UTF-8")
                            onOpenNote(title)
                            return true
                        }
                    }
                }
            }
        }
        return super.onTouchEvent(widget, buffer, event)
    }
}

@Composable
fun MarkdownPreview(
    markdown: String,
    modifier: Modifier = Modifier,
    knownTitles: Set<String> = emptySet(),
    fontSize: Float = 16f,
    onOpenNote: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val missingColor = MaterialTheme.colorScheme.tertiary.toArgb()
    val markwon = remember {
        Markwon.builder(context)
            .usePlugin(StrikethroughPlugin.create())
            .usePlugin(TablePlugin.create(context))
            .usePlugin(TaskListPlugin.create(context))
            .build()
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextView(ctx).apply {
                setTextColor(textColor)
                textSize = fontSize
                setLineSpacing(0f, 1.35f)
                setTextIsSelectable(true)
            }
        },
        update = { tv ->
            tv.setTextColor(textColor)
            tv.textSize = fontSize
            val spanned = markwon.toMarkdown(preprocessWikiLinks(markdown))
            if (knownTitles.isNotEmpty() && spanned is Spannable) {
                spanned.getSpans(0, spanned.length, URLSpan::class.java).forEach { span ->
                    val url = span.url
                    if (url.startsWith("inkly://note/")) {
                        val title = runCatching {
                            URLDecoder.decode(url.removePrefix("inkly://note/"), "UTF-8")
                        }.getOrDefault("")
                        if (title !in knownTitles) {
                            val start = spanned.getSpanStart(span)
                            val end = spanned.getSpanEnd(span)
                            if (start >= 0 && end > start) {
                                spanned.setSpan(
                                    ForegroundColorSpan(missingColor),
                                    start, end,
                                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                                )
                            }
                        }
                    }
                }
            }
            tv.text = spanned
            tv.movementMethod = if (onOpenNote != null) NoteLinkMovementMethod(onOpenNote)
            else LinkMovementMethod.getInstance()
        }
    )
}

/** 从 Markdown 正文中提取本地附件图片路径。 */
fun extractAttachmentImages(markdown: String): List<String> =
    Regex("""!\[[^\]]*\]\((attachments/[^)\s]+)\)""").findAll(markdown)
        .map { it.groupValues[1] }
        .distinct()
        .toList()
