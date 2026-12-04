package com.inkly.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.time.LocalDate
import java.time.ZoneId
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inkly.data.NoteIndex
import com.inkly.ui.AppViewModel
import com.inkly.ui.theme.Muted

@Composable
fun SearchScreen(vm: AppViewModel, onOpen: (NoteIndex) -> Unit) {
    val all by vm.allNotes.collectAsState()
    var q by remember { mutableStateOf("") }
    var propFilter by remember { mutableStateOf<Set<String>>(emptySet()) }
    var dateFilter by remember { mutableStateOf(0) }
    var folderFilter by remember { mutableStateOf("") }
    val folders by vm.folders.collectAsState()
    val allProps = all.flatMap { it.properties.split(";") }.filter { it.isNotBlank() }.distinct().sorted()
    val results = if (q.isBlank()) emptyList() else all.filter { n ->
        (n.title.contains(q, true) || n.content.contains(q, true)) &&
            (propFilter.isEmpty() || propFilter.all { p -> n.properties.split(";").contains(p) })
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            "搜索",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp)
        )
        OutlinedTextField(
            value = q,
            onValueChange = { q = it },
            placeholder = { Text("搜索标题或正文") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            singleLine = true
        )
        if (q.isBlank()) {
            Box(Modifier.fillMaxWidth().padding(vertical = 60.dp), contentAlignment = Alignment.Center) {
                Text("输入关键词开始搜索", color = Muted)
            }
        } else {
            androidx.compose.foundation.lazy.LazyRow(
                androidx.compose.ui.Modifier.padding(horizontal = 14.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                items(listOf(0 to "全部", 1 to "今天", 2 to "7天", 3 to "30天")) { (v, label) ->
                    androidx.compose.material3.FilterChip(
                        selected = dateFilter == v,
                        onClick = { dateFilter = v },
                        label = { Text(label) }
                    )
                }
            }
            if (folders.isNotEmpty()) {
                androidx.compose.foundation.lazy.LazyRow(
                    androidx.compose.ui.Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        androidx.compose.material3.FilterChip(
                            selected = folderFilter.isBlank(),
                            onClick = { folderFilter = "" },
                            label = { Text("所有文件夹") }
                        )
                    }
                    items(folders) { f ->
                        androidx.compose.material3.FilterChip(
                            selected = folderFilter == f,
                            onClick = { folderFilter = if (folderFilter == f) "" else f },
                            label = { Text(f) }
                        )
                    }
                }
            }
            if (allProps.isNotEmpty()) {
                androidx.compose.foundation.lazy.LazyRow(
                    androidx.compose.ui.Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                ) {
                    items(allProps) { p ->
                        androidx.compose.material3.FilterChip(
                            selected = p in propFilter,
                            onClick = { propFilter = if (p in propFilter) propFilter - p else propFilter + p },
                            label = { Text(p) }
                        )
                    }
                }
            }
            Text(
                "找到 ${results.size} 篇",
                style = MaterialTheme.typography.labelMedium,
                color = Muted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            LazyColumn(Modifier.fillMaxSize()) {
                items(results, key = { it.path }) { note ->
                    NoteCard(note, onClick = { onOpen(note) }, onFavorite = { vm.toggleFavorite(note) })
                }
                item { Spacer(Modifier.height(40.dp)) }
            }
        }
    }
}
