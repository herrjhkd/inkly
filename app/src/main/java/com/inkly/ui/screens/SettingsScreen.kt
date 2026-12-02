package com.inkly.ui.screens

import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkly.InklyApp
import com.inkly.ui.AppViewModel
import com.inkly.ui.theme.InkText
import com.inkly.ui.theme.Muted

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val notes by vm.allNotes.collectAsState()
    val ctx = LocalContext.current
    val crypto = (ctx.applicationContext as InklyApp).crypto
    var showPwd by remember { mutableStateOf(false) }
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }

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
            color = Color.White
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
            color = Color.White
        ) {
            Column(Modifier.padding(6.dp)) {
                TextButton(onClick = { vm.sync() }) { Text("重建索引") }
                TextButton(onClick = { vm.exportAll() }) { Text("导出全部笔记到外部目录") }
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
}

@Composable
private fun PwdBox(value: String, onChange: (String) -> Unit, placeholder: String) {
    Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFF4F2ED)) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            textStyle = TextStyle(fontSize = 15.sp, color = InkText),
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
