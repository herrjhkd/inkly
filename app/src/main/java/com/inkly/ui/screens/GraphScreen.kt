package com.inkly.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inkly.data.NoteIndex
import com.inkly.ui.AppViewModel
import com.inkly.ui.components.extractWikiLinks
import com.inkly.ui.theme.InkBlue
import com.inkly.ui.theme.Muted
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun GraphScreen(vm: AppViewModel, onOpen: (NoteIndex) -> Unit, onBack: () -> Unit) {
    val all by vm.allNotes.collectAsState()
    val notes = all.take(60)
    val titles = notes.map { it.title }
    val edges = notes.flatMapIndexed { i, n ->
        extractWikiLinks(n.content).mapNotNull { t ->
            titles.indexOf(t).takeIf { it >= 0 && it != i }?.let { j -> i to j }
        }
    }.distinct()

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "返回") }
            Column(Modifier.weight(1f)) {
                Text("知识图谱", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${notes.size} 个节点 · ${edges.size} 条链接 · 点圆点打开", style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val w = with(density) { maxWidth.toPx() }
            val h = with(density) { maxHeight.toPx() }
            val cx = w / 2f
            val cy = h / 2f
            val radius = min(w, h) * 0.34f
            val positions = notes.indices.map { i ->
                val angle = (2.0 * Math.PI * i / notes.size.coerceAtLeast(1)).toFloat()
                Offset(cx + radius * cos(angle), cy + radius * sin(angle))
            }

            Canvas(
                Modifier.fillMaxSize().pointerInput(notes, positions) {
                    detectTapGestures { tap ->
                        val idx = positions.indices.minByOrNull { (positions[it] - tap).getDistance() } ?: return@detectTapGestures
                        if ((positions[idx] - tap).getDistance() < 40f) {
                            onOpen(notes[idx])
                        }
                    }
                }
            ) {
                edges.forEach { (a, b) ->
                    drawLine(
                        color = Color(0x553B5BDB),
                        start = positions[a],
                        end = positions[b],
                        strokeWidth = 2f
                    )
                }
                positions.forEachIndexed { i, p ->
                    val degree = edges.count { it.first == i || it.second == i }
                    drawCircle(
                        color = if (degree > 0) InkBlue else Color(0xFF9AA0A8),
                        radius = 6f + degree * 1.5f,
                        center = p
                    )
                    drawCircle(Color.White, radius = 2.5f, center = p)
                }
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("墨记", color = Color(0x333B5BDB), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
