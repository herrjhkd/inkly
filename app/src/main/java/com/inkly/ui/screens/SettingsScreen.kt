package com.inkly.ui.screens

import androidx.compose.foundation.layout.Arrangement
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkly.InklyApp
import com.inkly.data.NoteRepository
import kotlinx.coroutines.launch
import com.inkly.ui.AppViewModel
import com.inkly.ui.theme.Muted

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel) {
    val notes by vm.allNotes.collectAsState()
    val tags by vm.tags.collectAsState()
    val themeMode by vm.themeMode.collectAsState()
    val sortMode by vm.sortMode.collectAsState()
    val fontSize by vm.fontSize.collectAsState()
    val lineHeight by vm.lineHeight.collectAsState()
    val ctx = LocalContext.current
    val crypto = (ctx.applicationContext as InklyApp).crypto
    var showPwd by remember { mutableStateOf(false) }
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var manageTag by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var trash by remember { mutableStateOf<List<NoteRepository.TrashItem>>(emptyList()) }
    var showTrash by remember { mutableStateOf(false) }
    var orphans by remember { mutableStateOf<List<String>>(emptyList()) }
    var showOrphans by remember { mutableStateOf(false) }
    var backupFile by remember { mutableStateOf<java.io.File?>(null) }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val n = runCatching { vm.restoreBackup(uri) }.getOrDefault(0)
                Toast.makeText(ctx, "已恢复 $n 个文件", Toast.LENGTH_SHORT).show()
            }
        }
    }
    var tagNew by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            "设置",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 10.dp)
        )

        Surface(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("外观", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "跟随系统", 1 to "浅色", 2 to "深色").forEach { (v, label) ->
                        FilterChip(
                            selected = themeMode == v,
                            onClick = { vm.setThemeMode(v) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("字号与行距", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("字号 ${fontSize}sp", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { vm.setFontSize(fontSize - 1) }) { Text("A-") }
                    TextButton(onClick = { vm.setFontSize(fontSize + 1) }) { Text("A+") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("行距 ${lineHeight}sp", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { vm.setLineHeight(lineHeight - 2) }) { Text("窄") }
                    TextButton(onClick = { vm.setLineHeight(lineHeight + 2) }) { Text("宽") }
                }
                Spacer(Modifier.height(16.dp))
                Text("排序", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "最近编辑", 1 to "创建时间", 2 to "标题").forEach { (v, label) ->
                        FilterChip(
                            selected = sortMode == v,
                            onClick = { vm.setSortMode(v) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Surface(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("标签管理", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                if (tags.isEmpty()) {
                    Text("还没有标签", style = MaterialTheme.typography.bodySmall, color = Muted)
                } else {
                    FlowRow {
                        tags.forEach { t ->
                            AssistChip(
                                onClick = { manageTag = t; tagNew = t },
                                label = { Text("#$t") },
                                modifier = Modifier.padding(end = 6.dp, top = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Surface(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.padding(vertical = 8.dp)) {
                SettingRow("笔记数量", "${notes.size} 篇")
                SettingRow("存储位置", "应用私有目录 notes/")
                SettingRow("文件格式", "Markdown（.md）")
                SettingRow("加密密码", if (crypto.hasPassword()) "已设置" else "未设置")
            }
        }

        Spacer(Modifier.height(14.dp))
        Surface(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("备份与恢复", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Row {
                    TextButton(onClick = {
                        scope.launch {
                            val f = runCatching { vm.createBackup() }.getOrNull()
                            if (f != null) {
                                backupFile = f
                                Toast.makeText(ctx, "已导出到 ${f.absolutePath}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }) { Text("导出备份") }
                    TextButton(onClick = {
                        scope.launch {
                            val f = backupFile ?: runCatching { vm.createBackup() }.getOrNull()
                            if (f != null) {
                                backupFile = f
                                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
                                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "application/zip"
                                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                ctx.startActivity(android.content.Intent.createChooser(intent, "分享备份"))
                            }
                        }
                    }) { Text("分享备份") }
                    TextButton(onClick = { restoreLauncher.launch(arrayOf("application/zip")) }) { Text("恢复") }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Surface(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.padding(6.dp)) {
                TextButton(onClick = { vm.sync() }) { Text("重建索引") }
                TextButton(onClick = { vm.exportAll() }) { Text("导出全部笔记到外部目录") }
                TextButton(onClick = { scope.launch { orphans = vm.orphanAttachments(); showOrphans = true } }) {
                    Text("附件清理")
                }
                TextButton(onClick = { scope.launch { trash = vm.trashList(); showTrash = true } }) {
                    Text("回收站" + if (trash.isNotEmpty()) "（${trash.size}）" else "")
                }
                TextButton(onClick = { showPwd = true }) {
                    Text(if (crypto.hasPassword()) "重设加密密码" else "设置加密密码")
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            "墨记 Inkly · 本地 Markdown，不联网",
            style = MaterialTheme.typography.labelSmall,
            color = Muted,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(Modifier.height(90.dp))
    }

    if (showPwd) {
        AlertDialog(
            onDismissRequest = { showPwd = false },
            title = { Text("加密密码") },
            text = {
                Column {
                    Text(
                        "用于加密单篇笔记，密码不落盘，忘了解不开。",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted
                    )
                    Spacer(Modifier.height(8.dp))
                    PwdBox(p1, { p1 = it }, "新密码")
                    Spacer(Modifier.height(8.dp))
                    PwdBox(p2, { p2 = it }, "再输一次")
                    if (err.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        p1.length < 4 -> err = "至少 4 位"
                        p1 != p2 -> err = "两次不一致"
                        crypto.setupPassword(p1) -> {
                            showPwd = false; err = ""; p1 = ""; p2 = ""
                        }
                        else -> err = "设置失败"
                    }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showPwd = false }) { Text("取消") } }
        )
    }

    if (showOrphans) {
        AlertDialog(
            onDismissRequest = { showOrphans = false },
            title = { Text("未引用的附件（${orphans.size}）") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (orphans.isEmpty()) {
                        Text("没有多余的附件", color = Muted)
                    } else {
                        orphans.forEach { name ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Text(name, modifier = Modifier.weight(1f), maxLines = 1)
                                TextButton(onClick = {
                                    vm.deleteAttachment(name)
                                    orphans = orphans - name
                                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showOrphans = false }) { Text("关闭") } }
        )
    }

    if (showTrash) {
        AlertDialog(
            onDismissRequest = { showTrash = false },
            title = { Text("回收站（${trash.size}）") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (trash.isEmpty()) {
                        Text("回收站是空的", color = Muted)
                    } else {
                        trash.forEach { item ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Text(item.title, modifier = Modifier.weight(1f), maxLines = 1)
                                TextButton(onClick = {
                                    vm.restoreFromTrash(item.path)
                                    scope.launch { trash = vm.trashList() }
                                }) { Text("恢复") }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.emptyTrash(); trash = emptyList(); showTrash = false }) {
                    Text("清空回收站", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showTrash = false }) { Text("关闭") } }
        )
    }

    manageTag?.let { tag ->
        AlertDialog(
            onDismissRequest = { manageTag = null },
            title = { Text("标签 #$tag") },
            text = {
                Column {
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        BasicTextField(
                            value = tagNew,
                            onValueChange = { tagNew = it },
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            textStyle = TextStyle(fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (tagNew.isNotBlank() && tagNew != tag) vm.renameTag(tag, tagNew.trim())
                    manageTag = null
                }) { Text("重命名") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        vm.deleteTag(tag)
                        manageTag = null
                    }) { Text("删除标签", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { manageTag = null }) { Text("取消") }
                }
            }
        )
    }
}

@Composable
private fun PwdBox(value: String, onChange: (String) -> Unit, placeholder: String) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            textStyle = TextStyle(fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface),
            decorationBox = { inner ->
                if (value.isEmpty()) Text(placeholder, color = Muted, fontSize = 15.sp)
                inner()
            }
        )
    }
}

@Composable
private fun SettingRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Muted)
    }
}
