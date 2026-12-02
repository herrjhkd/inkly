package com.inkly.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inkly.data.NoteIndex
import com.inkly.ui.AppViewModel
import com.inkly.ui.components.MarkdownPreview
import com.inkly.ui.theme.InkBlue
import com.inkly.ui.theme.Muted
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun JournalScreen(
    vm: AppViewModel,
    onOpen: (NoteIndex) -> Unit
) {
    var date by remember { mutableStateOf(LocalDate.now()) }
    val all by vm.allNotes.collectAsState()
    val scope = rememberCoroutineScope()
    val dateKey = date.toString()
    val path = "journal/$dateKey.md"
    val note = all.firstOrNull { it.path == path }
    val today = LocalDate.now()
    var quick by remember { mutableStateOf("") }

    LaunchedEffect(dateKey) {
        vm.ensureJournal(dateKey)
    }

    val entries = all.filter { it.folder == "journal" && it.updatedAt > 0 }
        .sortedByDescending { it.updatedAt }
    val dayStart = date.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    val dayEnd = dayStart + 86_400_000
    val dayNotes = all.filter { it.folder != "journal" && it.updatedAt in dayStart until dayEnd }
        .sortedByDescending { it.updatedAt }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { date = date.minusDays(1) }) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "前一天")
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (date == today) "今天" else date.format(DateTimeFormatter.ofPattern("M月d日")),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        date.format(DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", java.util.Locale.CHINA)),
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted
                    )
                }
                IconButton(onClick = { date = date.plusDays(1) }) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "后一天")
                }
                if (date != today) {
                    IconButton(onClick = { date = today }) {
                        Icon(Icons.Default.Edit, contentDescription = "回到今天", tint = InkBlue)
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = quick,
                    onValueChange = { quick = it },
                    placeholder = { Text("快速记一句…") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                )
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = {
                    if (quick.isNotBlank()) {
                        vm.appendToJournal(dateKey, quick.trim())
                        quick = ""
                    }
                }) { Icon(Icons.Default.Edit, contentDescription = "记下", tint = InkBlue) }
            }

            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
            ) {
                if (note != null) {
                    MarkdownPreview(note.content, Modifier.fillMaxWidth())
                } else {
                    Text("正在创建今天的日记…", color = Muted)
                }
                Spacer(Modifier.height(20.dp))
                if (dayNotes.isNotEmpty()) {
                    Text("当天记录（${dayNotes.size}）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    dayNotes.forEach { n ->
                        Text(
                            "· ${n.title}",
                            modifier = Modifier.fillMaxWidth().clickable { onOpen(n) }.padding(vertical = 6.dp),
                            color = InkBlue
                        )
                    }
                }
                if (entries.isNotEmpty()) {
                    Text("最近日记", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    entries.take(5).forEach { e ->
                        Text(
                            e.title,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            color = InkBlue
                        )
                    }
                }
                Spacer(Modifier.height(60.dp))
            }
        }
        if (note != null) {
            androidx.compose.material3.FloatingActionButton(
                onClick = { onOpen(note) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
                containerColor = InkBlue,
                contentColor = androidx.compose.ui.graphics.Color.White
            ) {
                Icon(Icons.Default.Edit, contentDescription = "编辑日记")
            }
        }
    }
}
