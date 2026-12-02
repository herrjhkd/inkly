package com.inkly.ui.components

import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import io.noties.markwon.Markwon
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.ext.tasklist.TaskListPlugin

@Composable
fun MarkdownPreview(markdown: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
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
                setTextColor(0xFF1F2328.toInt())
                textSize = 16f
                setLineSpacing(0f, 1.35f)
                setTextIsSelectable(true)
            }
        },
        update = { tv -> markwon.setMarkdown(tv, markdown) }
    )
}

/** 从 Markdown 正文中提取本地附件图片路径。 */
fun extractAttachmentImages(markdown: String): List<String> =
    Regex("""!\[[^\]]*\]\((attachments/[^)\s]+)\)""").findAll(markdown)
        .map { it.groupValues[1] }
        .distinct()
        .toList()
