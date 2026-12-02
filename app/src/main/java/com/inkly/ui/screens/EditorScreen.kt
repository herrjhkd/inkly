package com.inkly.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkly.InklyApp
import java.io.File
import com.inkly.data.NoteIndex
import com.inkly.ui.AppViewModel
import com.inkly.ui.components.MarkdownPreview
import com.inkly.ui.components.extractAttachmentImages
import com.inkly.ui.theme.Amber
import com.inkly.ui.theme.InkBlue
import com.inkly.ui.theme.InkText
import com.inkly.ui.theme.Muted
import kotlinx.coroutines.launch

@Composable
fun EditorScreen(vm: AppViewModel, path: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val crypto = (ctx.applicationContext as InklyApp).crypto
    val all by vm.allNotes.collectAsState()
    val note: NoteIndex? = all.firstOrNull { it.path == path }

    var title by remember(path) { mutableStateOf("") }
    var body by remember(path) { mutableStateOf("") }
    var tagsText by remember(path) { mutableStateOf("") }
    var preview by remember(path) { mutableStateOf(false) }
    var showTags by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var showMove by remember { mutableStateOf(false) }
    var moveTarget by remember { mutableStateOf("") }
    var backlinks by remember { mutableStateOf<List<NoteIndex>>(emptyList()) }
    var showBacklinks by remember { mutableStateOf(false) }
    var loaded by remember(path) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val dir = (ctx.applicationContext as InklyApp).repository.attachmentsRoot()
            val name = "img_${System.currentTimeMillis()}.jpg"
            runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    File(dir, name).outputStream().use { out -> input.copyTo(out) }
                }
            }
            body = body + "\n![](attachments/$name)\n"
        }
    }

    // 加密状态
    var unlockedKey by remember(path) { mutableStateOf<ByteArray?>(null) }
    var showUnlock by remember { mutableStateOf(false) }
    var unlockPwd by remember { mutableStateOf("") }
    var unlockError by remember { mutableStateOf("") }
    var encryptAfterUnlock by remember { mutableStateOf(false) }
    var showSetPwd by remember { mutableStateOf(false) }
    var pwd1 by remember { mutableStateOf("") }
    var pwd2 by remember { mutableStateOf("") }
    var pwdError by remember { mutableStateOf("") }

    LaunchedEffect(path, note?.path) {
        val n = note ?: return@LaunchedEffect
        if (!loaded) {
            title = n.title
            tagsText = n.tagList.joinToString(", ")
            if (n.encrypted) {
                showUnlock = true
            } else {
                body = vm.loadBody(n)
                loaded = true
            }
        }
    }

    fun saveAndExit() {
        note?.let { n ->
            val tags = tagsText.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
            if (n.encrypted) {
                unlockedKey?.let { key -> vm.saveEncrypted(n, crypto.encrypt(key, body)) }
            } else {
                vm.saveNote(n, title, body, tags)
            }
        }
        onBack()
    }

    fun doEncrypt(password: String) {
        val key = crypto.unlock(password)
        if (key == null) {
            unlockError = "密码不正确"
            return
        }
        val n = note ?: return
        vm.saveEncrypted(n, crypto.encrypt(key, body))
        unlockedKey = key
        loaded = true
        showUnlock = false
        encryptAfterUnlock = false
        unlockPwd = ""
        unlockError = ""
    }

    BackHandler { saveAndExit() }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { saveAndExit() }) {
                Icon(Icons.Default.ArrowBack, contentDescription = "返回")
            }
            BasicTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = InkText),
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                decorationBox = { inner ->
                    if (title.isEmpty()) Text("无标题", color = Muted, fontSize = 18.sp)
                    inner()
                }
            )
            if (note?.encrypted == true) {
                Icon(Icons.Default.Lock, contentDescription = "已加密", tint = InkBlue, modifier = Modifier.size(16.dp))
                Spacer(Modifier.padding(horizontal = 3.dp))
            }
            IconButton(onClick = { note?.let { vm.toggleFavorite(it) } }) {
                Icon(
                    if (note?.favorite == true) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "收藏",
                    tint = if (note?.favorite == true) Amber else Muted
                )
            }
            IconButton(onClick = { preview = !preview }) {
                Icon(
                    if (preview) Icons.Default.Edit else Icons.Default.Visibility,
                    contentDescription = if (preview) "编辑" else "预览",
                    tint = InkBlue
                )
            }
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "更多", tint = Muted)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("插入图片") }, onClick = {
                    menuOpen = false
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                })
                DropdownMenuItem(text = { Text("移动到文件夹") }, onClick = {
                    menuOpen = false
                    moveTarget = note?.folder ?: ""
                    showMove = true
                })
                DropdownMenuItem(text = { Text("反向链接") }, onClick = {
                    menuOpen = false
                    note?.let { n -> scope.launch { backlinks = vm.backlinks(n); showBacklinks = true } }
                })
                if (note?.encrypted != true) {
                    DropdownMenuItem(text = { Text("加密这篇笔记") }, onClick = {
                        menuOpen = false
                        if (crypto.hasPassword()) {
                            encryptAfterUnlock = true
                            showUnlock = true
                        } else {
                            showSetPwd = true
                        }
                    })
                }
                DropdownMenuItem(text = { Text("删除", color = MaterialTheme.colorScheme.error) }, onClick = {
                    menuOpen = false
                    showDelete = true
                })
            }
        }

        Text(
            if (tagsText.isBlank()) "+ 添加标签" else "标签：" + tagsText,
            style = MaterialTheme.typography.labelSmall,
            color = Muted,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clickable { showTags = true }
        )

        if (preview) {
            val scroll = rememberScrollState()
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp)) {
                MarkdownPreview(body, Modifier.fillMaxWidth())
                extractAttachmentImages(body).forEach { rel ->
                    val f = File(ctx.filesDir, rel)
                    if (f.exists()) {
                        val bmp = BitmapFactory.decodeFile(f.absolutePath)
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                                contentScale = ContentScale.FillWidth
                            )
                        }
                    }
                }
                Spacer(Modifier.height(40.dp))
            }
        } else {
            BasicTextField(
                value = body,
                onValueChange = { body = it },
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
                textStyle = TextStyle(fontSize = 16.sp, color = InkText, lineHeight = 25.sp),
                decorationBox = { inner ->
                    if (body.isEmpty()) Text("开始写点什么… 支持 Markdown", color = Muted, fontSize = 16.sp)
                    inner()
                }
            )
        }
    }

    if (showTags) {
        var input by remember { mutableStateOf(tagsText) }
        AlertDialog(
            onDismissRequest = { showTags = false },
            title = { Text("标签") },
            text = {
                Text("用逗号分隔，例如：读书, 灵感")
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFF4F2ED)) {
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        textStyle = TextStyle(fontSize = 15.sp, color = InkText)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { tagsText = input; showTags = false }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showTags = false }) { Text("取消") } }
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("删除这篇笔记？") },
            text = { Text("文件会从设备上删除，无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    note?.let { vm.deleteNote(it) }
                    showDelete = false
                    onBack()
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("取消") } }
        )
    }

    if (showMove) {
        AlertDialog(
            onDismissRequest = { showMove = false },
            title = { Text("移动到文件夹") },
            text = {
                Column {
                    Text("留空表示根目录；也可以输入新文件夹名。", style = MaterialTheme.typography.bodySmall, color = Muted)
                    Spacer(Modifier.height(8.dp))
                    Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFF4F2ED)) {
                        BasicTextField(
                            value = moveTarget,
                            onValueChange = { moveTarget = it },
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            textStyle = TextStyle(fontSize = 15.sp, color = InkText)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    note?.let { n -> vm.moveNote(n, moveTarget.trim().trim('/')) }
                    showMove = false
                    onBack()
                }) { Text("移动") }
            },
            dismissButton = { TextButton(onClick = { showMove = false }) { Text("取消") } }
        )
    }

    if (showBacklinks) {
        AlertDialog(
            onDismissRequest = { showBacklinks = false },
            title = { Text("反向链接（${backlinks.size}）") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (backlinks.isEmpty()) {
                        Text("还没有其他笔记引用这篇", color = Muted)
                    } else {
                        backlinks.forEach { b -> Text("· ${b.title}", modifier = Modifier.padding(vertical = 4.dp)) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBacklinks = false }) { Text("关闭") } }
        )
    }

    if (showSetPwd) {
        AlertDialog(
            onDismissRequest = { showSetPwd = false },
            title = { Text("设置加密密码") },
            text = {
                Column {
                    Text("密码只用于本机加密，忘了解不开，请记牢。", style = MaterialTheme.typography.bodySmall, color = Muted)
                    Spacer(Modifier.height(8.dp))
                    PasswordField(pwd1, { pwd1 = it }, "密码")
                    Spacer(Modifier.height(8.dp))
                    PasswordField(pwd2, { pwd2 = it }, "再输一次")
                    if (pwdError.isNotEmpty()) Text(pwdError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        pwd1.length < 4 -> pwdError = "至少 4 位"
                        pwd1 != pwd2 -> pwdError = "两次输入不一致"
                        crypto.setupPassword(pwd1) -> {
                            showSetPwd = false
                            pwdError = ""
                            doEncrypt(pwd1)
                            pwd1 = ""; pwd2 = ""
                        }
                        else -> pwdError = "设置失败"
                    }
                }) { Text("加密") }
            },
            dismissButton = { TextButton(onClick = { showSetPwd = false }) { Text("取消") } }
        )
    }

    if (showUnlock) {
        AlertDialog(
            onDismissRequest = {
                showUnlock = false
                if (encryptAfterUnlock) encryptAfterUnlock = false else if (!loaded) onBack()
            },
            title = { Text(if (encryptAfterUnlock) "输入密码加密" else "这篇笔记已加密") },
            text = {
                Column {
                    PasswordField(unlockPwd, { unlockPwd = it }, "密码")
                    if (unlockError.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(unlockError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (encryptAfterUnlock) {
                        doEncrypt(unlockPwd)
                    } else {
                        val key = crypto.unlock(unlockPwd)
                        if (key == null) {
                            unlockError = "密码不正确"
                        } else {
                            val n = note ?: return@TextButton
                            scope.launch {
                                body = crypto.decrypt(key, vm.loadBody(n))
                                unlockedKey = key
                                loaded = true
                                showUnlock = false
                                unlockPwd = ""
                                unlockError = ""
                            }
                        }
                    }
                }) { Text(if (encryptAfterUnlock) "加密" else "解锁") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showUnlock = false
                    if (!loaded) onBack()
                }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, placeholder: String) {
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
