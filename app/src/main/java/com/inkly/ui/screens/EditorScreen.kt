package com.inkly.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Undo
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inkly.InklyApp
import com.inkly.data.NoteIndex
import com.inkly.ui.AppViewModel
import com.inkly.ui.components.MarkdownPreview
import com.inkly.ui.components.extractAttachmentImages
import com.inkly.ui.theme.Amber
import com.inkly.ui.theme.InkBlue
import com.inkly.ui.theme.Muted
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun EditorScreen(vm: AppViewModel, path: String, onBack: () -> Unit, onOpenNote: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    val crypto = (ctx.applicationContext as InklyApp).crypto
    val all by vm.allNotes.collectAsState()
    val note: NoteIndex? = all.firstOrNull { it.path == path }

    var title by remember(path) { mutableStateOf("") }
    var body by remember(path) { mutableStateOf(TextFieldValue("")) }
    var tagsText by remember(path) { mutableStateOf("") }
    var preview by remember(path) { mutableStateOf(false) }
    var showTags by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var showMove by remember { mutableStateOf(false) }
    var moveTarget by remember { mutableStateOf("") }
    var backlinks by remember { mutableStateOf<List<NoteIndex>>(emptyList()) }
    var showBacklinks by remember { mutableStateOf(false) }
    var createLinkTitle by remember { mutableStateOf<String?>(null) }
    var previewLink by remember { mutableStateOf<NoteIndex?>(null) }
    val undoStack = remember(path) { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember(path) { mutableStateListOf<TextFieldValue>() }
    var pendingSpeech by remember { mutableStateOf<String?>(null) }
    var listening by remember { mutableStateOf(false) }
    var speechError by remember { mutableStateOf("") }
    val recognizer = remember { runCatching { SpeechRecognizer.createSpeechRecognizer(ctx) }.getOrNull() }
    val speechListener = remember {
        object : RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) { listening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { listening = false }
            override fun onError(error: Int) {
                listening = false
                speechError = "没听清或设备不支持语音识别"
            }
            override fun onResults(results: android.os.Bundle?) {
                listening = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) pendingSpeech = text
            }
            override fun onPartialResults(partialResults: android.os.Bundle?) {}
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && recognizer != null) {
            recognizer.setRecognitionListener(speechListener)
            val intent = android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            runCatching { recognizer.startListening(intent) }
        } else if (!granted) {
            speechError = "需要麦克风权限"
        }
    }

    DisposableEffect(recognizer) {
        onDispose { recognizer?.destroy() }
    }

    LaunchedEffect(pendingSpeech) {
        pendingSpeech?.let { text ->
            pushUndo(undoStack, body)
            redoStack.clear()
            val sel = body.selection
            val newText = body.text.substring(0, sel.min) + text + body.text.substring(sel.max)
            body = TextFieldValue(newText, TextRange(sel.min + text.length))
            pendingSpeech = null
        }
    }
    var loaded by remember(path) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()


    // 加密状态
    var unlockedKey by remember(path) { mutableStateOf<ByteArray?>(null) }
    var showUnlock by remember { mutableStateOf(false) }
    var unlockPwd by remember { mutableStateOf("") }
    var unlockError by remember { mutableStateOf("") }
    var encryptAfterUnlock by remember { mutableStateOf(false) }
    var showSetPwd by remember { mutableStateOf(false) }
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var pwdError by remember { mutableStateOf("") }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val dir = (ctx.applicationContext as InklyApp).repository.attachmentsRoot()
            val name = "img_${System.currentTimeMillis()}.jpg"
            runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    File(dir, name).outputStream().use { out -> input.copyTo(out) }
                }
            }
            pushUndo(undoStack, body)
            body = TextFieldValue(
                body.text + "\n![](attachments/$name)\n",
                TextRange(body.text.length + "\n![](attachments/$name)\n".length)
            )
        }
    }

    LaunchedEffect(path, note?.path) {
        val n = note ?: return@LaunchedEffect
        if (!loaded) {
            title = n.title
            tagsText = n.tagList.joinToString(", ")
            if (n.encrypted) showUnlock = true else {
                body = TextFieldValue(vm.loadBody(n))
                loaded = true
            }
        }
    }

    fun saveAndExit() {
        note?.let { n ->
            val tags = tagsText.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
            if (n.encrypted) {
                unlockedKey?.let { key -> vm.saveEncrypted(n, crypto.encrypt(key, body.text)) }
            } else {
                vm.saveNote(n, title, body.text, tags)
            }
        }
        onBack()
    }

    fun doEncrypt(password: String) {
        val key = crypto.unlock(password)
        if (key == null) { unlockError = "密码不正确"; return }
        val n = note ?: return
        vm.saveEncrypted(n, crypto.encrypt(key, body.text))
        unlockedKey = key
        loaded = true
        showUnlock = false
        encryptAfterUnlock = false
        unlockPwd = ""
        unlockError = ""
    }

    fun insert(before: String, after: String = "") {
        pushUndo(undoStack, body)
        redoStack.clear()
        val sel = body.selection
        val text = body.text
        val selected = text.substring(sel.min, sel.max)
        val newText = text.substring(0, sel.min) + before + selected + after + text.substring(sel.max)
        body = TextFieldValue(newText, TextRange(sel.min + before.length + selected.length + after.length))
    }

    fun insertLine(prefix: String) {
        pushUndo(undoStack, body)
        redoStack.clear()
        val sel = body.selection
        val text = body.text
        val lineStart = text.lastIndexOf('\n', sel.min - 1).let { if (it < 0) 0 else it + 1 }
        val newText = text.substring(0, lineStart) + prefix + text.substring(lineStart)
        body = TextFieldValue(newText, TextRange(sel.min + prefix.length))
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
                textStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface),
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
                        if (crypto.hasPassword()) { encryptAfterUnlock = true; showUnlock = true } else showSetPwd = true
                    })
                }
                DropdownMenuItem(text = { Text("删除", color = MaterialTheme.colorScheme.error) }, onClick = {
                    menuOpen = false
                    showDelete = true
                })
            }
        }

        if (!preview) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolBtn("# ") { insertLine("# ") }
                ToolBtn("**") { insert("**", "**") }
                ToolBtn("_") { insert("*", "*") }
                ToolBtn("• ") { insertLine("- ") }
                ToolBtn("☑ ") { insertLine("- [ ] ") }
                ToolBtn("> ") { insertLine("> ") }
                ToolBtn("`") { insert("`", "`") }
                ToolBtn("```") { insert("\n```\n", "\n```\n") }
                IconButton(onClick = {
                    speechError = ""
                    val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        if (recognizer == null) {
                            speechError = "设备不支持语音识别"
                        } else {
                            recognizer.setRecognitionListener(speechListener)
                            val intent = android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                            }
                            runCatching { recognizer.startListening(intent) }
                        }
                    } else {
                        micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }) {
                    Icon(if (listening) Icons.Default.Mic else Icons.Default.Mic, contentDescription = "语音", tint = if (listening) Amber else InkBlue)
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = {
                        if (undoStack.isNotEmpty()) {
                            redoStack.add(body)
                            body = undoStack.removeAt(undoStack.lastIndex)
                        }
                    },
                    enabled = undoStack.isNotEmpty()
                ) { Icon(Icons.Default.Undo, contentDescription = "撤销", tint = if (undoStack.isEmpty()) Muted else InkBlue) }
                IconButton(
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            undoStack.add(body)
                            body = redoStack.removeAt(redoStack.lastIndex)
                        }
                    },
                    enabled = redoStack.isNotEmpty()
                ) { Icon(Icons.Default.Redo, contentDescription = "重做", tint = if (redoStack.isEmpty()) Muted else InkBlue) }
            }
        }

        if (speechError.isNotEmpty()) {
            Text(speechError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }
        Text(
            if (tagsText.isBlank()) "+ 添加标签" else "标签：" + tagsText,
            style = MaterialTheme.typography.labelSmall,
            color = Muted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).clickable { showTags = true }
        )

        if (preview) {
            val scroll = rememberScrollState()
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp)) {
                MarkdownPreview(body.text, Modifier.fillMaxWidth(), onOpenNote = { linkTitle ->
                    val target = vm.allNotes.value.firstOrNull { it.title == linkTitle }
                    if (target != null) {
                        previewLink = target
                    } else {
                        createLinkTitle = linkTitle
                    }
                })
                extractAttachmentImages(body.text).forEach { rel ->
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
                onValueChange = { nv ->
                    if (nv.text != body.text) {
                        if (undoStack.size > 100) undoStack.removeAt(0)
                        undoStack.add(body)
                        redoStack.clear()
                    }
                    body = nv
                },
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
                textStyle = TextStyle(fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface, lineHeight = 25.sp),
                decorationBox = { inner ->
                    if (body.text.isEmpty()) Text("开始写点什么… 支持 Markdown", color = Muted, fontSize = 16.sp)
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
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        textStyle = TextStyle(fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                    )
                }
            },
            confirmButton = { TextButton(onClick = { tagsText = input; showTags = false }) { Text("确定") } },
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
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        BasicTextField(
                            value = moveTarget,
                            onValueChange = { moveTarget = it },
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            textStyle = TextStyle(fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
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
                    PasswordField(p1, { p1 = it }, "密码")
                    Spacer(Modifier.height(8.dp))
                    PasswordField(p2, { p2 = it }, "再输一次")
                    if (pwdError.isNotEmpty()) Text(pwdError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        p1.length < 4 -> pwdError = "至少 4 位"
                        p1 != p2 -> pwdError = "两次输入不一致"
                        crypto.setupPassword(p1) -> {
                            showSetPwd = false
                            pwdError = ""
                            doEncrypt(p1)
                            p1 = ""; p2 = ""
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
                                body = TextFieldValue(crypto.decrypt(key, vm.loadBody(n)))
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
    previewLink?.let { target ->
        AlertDialog(
            onDismissRequest = { previewLink = null },
            title = { Text(target.title) },
            text = {
                Column {
                    Text(
                        target.content.take(220).ifBlank { "（空笔记）" },
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    previewLink = null
                    saveAndExit()
                    onOpenNote(target.path)
                }) { Text("打开") }
            },
            dismissButton = { TextButton(onClick = { previewLink = null }) { Text("关闭") } }
        )
    }

    createLinkTitle?.let { t ->
        AlertDialog(
            onDismissRequest = { createLinkTitle = null },
            title = { Text("新建笔记") },
            text = { Text("还没有标题为「$t」的笔记，要新建一篇吗？") },
            confirmButton = {
                TextButton(onClick = {
                    createLinkTitle = null
                    scope.launch {
                        val n = vm.createNote(t)
                        saveAndExit()
                        onOpenNote(n.path)
                    }
                }) { Text("新建") }
            },
            dismissButton = { TextButton(onClick = { createLinkTitle = null }) { Text("取消") } }
        )
    }
}

private fun pushUndo(stack: MutableList<TextFieldValue>, value: TextFieldValue) {
    if (stack.size > 100) stack.removeAt(0)
    stack.add(value)
}

@Composable
private fun ToolBtn(label: String, onClick: () -> Unit) {
    Text(
        label,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        color = InkBlue,
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, placeholder: String) {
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
