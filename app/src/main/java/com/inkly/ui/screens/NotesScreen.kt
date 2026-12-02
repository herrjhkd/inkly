package com.inkly.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkly.data.NoteIndex
import com.inkly.ui.AppViewModel
import com.inkly.ui.Templates
import com.inkly.ui.theme.Amber
import com.inkly.ui.theme.InkBlue
import com.inkly.ui.theme.Muted
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotesScreen(
    vm: AppViewModel,
    onOpen: (NoteIndex) -> Unit,
    onNew: (String, String) -> Unit
) {
    val notes by vm.notes.collectAsState()
    val folder by vm.folderFilter.collectAsState()
    val favOnly by vm.favoriteOnly.collectAsState()
    var showNew by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showMove by remember { mutableStateOf(false) }
    var moveFolder by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val selectedNotes = notes.filter { it.path in selected }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                if (selecting) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("已选 ${selected.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { showMove = true }, enabled = selected.isNotEmpty()) {
                            Icon(Icons.Default.Checklist, contentDescription = "移动", tint = InkBlue)
                        }
                        IconButton(onClick = {
                            selectedNotes.forEach { vm.deleteNote(it) }
                            selected = emptySet(); selecting = false
                        }, enabled = selected.isNotEmpty()) {
                            Icon(Icons.Default.Delete, contentDescription = "删除", tint = MaterialTheme.colorScheme.error)
                        }
                        IconButton(onClick = { selecting = false; selected = emptySet() }) {
                            Icon(Icons.Default.Close, contentDescription = "取消", tint = Muted)
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                when {
                                    favOnly -> "收藏"
                                    folder.isBlank() -> "全部笔记"
                                    else -> folder
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text("${notes.size} 篇", style = MaterialTheme.typography.labelMedium, color = Muted)
                        }
                    }
                }
            }
            if (notes.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 80.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("这里还没有笔记", style = MaterialTheme.typography.titleMedium, color = Muted)
                            Text("点右下角 + 写下第一篇", style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                    }
                }
            }
            items(notes, key = { it.path }) { note ->
                NoteCard(
                    note = note,
                    onClick = {
                        if (selecting) {
                            selected = if (note.path in selected) selected - note.path else selected + note.path
                            if (selected.isEmpty()) selecting = false
                        } else onOpen(note)
                    },
                    onFavorite = { vm.toggleFavorite(note) },
                    selected = note.path in selected,
                    onLongClick = {
                        selecting = true
                        selected = selected + note.path
                    }
                )
            }
            item { Spacer(Modifier.height(90.dp)) }
        }
        if (!selecting) {
            FloatingActionButton(
                onClick = { showNew = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
                containerColor = InkBlue,
                contentColor = Color.White
            ) { Icon(Icons.Default.Add, contentDescription = "新建笔记") }
        }
    }

    if (showNew) {
        var title by remember { mutableStateOf("") }
        var tpl by remember { mutableStateOf(0) }
        AlertDialog(
            onDismissRequest = { showNew = false },
            title = { Text("新建笔记") },
            text = {
                Column {
                    OutlinedBox(title, { title = it }, "标题")
                    Spacer(Modifier.height(10.dp))
                    Text("模板", style = MaterialTheme.typography.labelMedium, color = Muted)
                    androidx.compose.foundation.layout.FlowRow {
                        Templates.list.forEachIndexed { i, t ->
                            FilterChip(
                                selected = tpl == i,
                                onClick = { tpl = i },
                                label = { Text(t.name) },
                                modifier = Modifier.padding(end = 6.dp, top = 4.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        onNew(title.trim(), Templates.list[tpl].body)
                        showNew = false
                    }
                }) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { showNew = false }) { Text("取消") } }
        )
    }

    if (showMove) {
        AlertDialog(
            onDismissRequest = { showMove = false },
            title = { Text("批量移动到文件夹") },
            text = {
                Column {
                    Text("${selected.size} 篇笔记，留空表示根目录", style = MaterialTheme.typography.bodySmall, color = Muted)
                    Spacer(Modifier.height(8.dp))
                    OutlinedBox(moveFolder, { moveFolder = it }, "文件夹名")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = moveFolder.trim().trim('/')
                    selectedNotes.forEach { vm.moveNote(it, target) }
                    showMove = false; selected = emptySet(); selecting = false
                }) { Text("移动") }
            },
            dismissButton = { TextButton(onClick = { showMove = false }) { Text("取消") } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: NoteIndex,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    note.title.ifBlank { "未命名" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = onFavorite, modifier = Modifier.size(28.dp)) {
                    Icon(
                        if (note.favorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "收藏",
                        tint = if (note.favorite) Amber else Muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            val preview = note.content.replace(Regex("""[#*`>\[\]]"""), "").replace("\n", " ").trim()
            if (preview.isNotEmpty()) {
                Text(
                    preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(formatTime(note.updatedAt), style = MaterialTheme.typography.labelSmall, color = Muted)
                if (note.folder.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text("· ${note.folder}", style = MaterialTheme.typography.labelSmall, color = Muted)
                }
                note.tagList.take(2).forEach { t ->
                    Spacer(Modifier.width(6.dp))
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            "#$t",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OutlinedBox(value: String, onChange: (String) -> Unit, placeholder: String) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            textStyle = TextStyle(fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface),
            decorationBox = { inner ->
                if (value.isEmpty()) Text(placeholder, color = Muted, fontSize = 15.sp)
                inner()
            }
        )
    }
}

fun formatTime(ts: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - ts
    return when {
        diff < 60_000 -> "刚刚"
        diff < 3_600_000 -> "${diff / 60_000} 分钟前"
        diff < 86_400_000 -> "${diff / 3_600_000} 小时前"
        else -> SimpleDateFormat("M月d日", Locale.CHINA).format(Date(ts))
    }
}
