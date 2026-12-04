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
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.core.content.ContextCompat
import com.inkly.InklyApp
import com.inkly.data.NoteIndex
import com.inkly.ui.AppViewModel
import com.inkly.ui.components.Heading
import com.inkly.ui.components.MarkdownPreview
import com.inkly.ui.components.MarkdownStyler
import com.inkly.ui.components.extractHeadings
import com.inkly.ui.components.extractAttachmentImages
import com.inkly.ui.components.extractEmbeds
import com.inkly.ui.components.extractWikiLinks
import com.inkly.ui.theme.Amber
import com.inkly.ui.theme.InkBlue
import com.inkly.ui.theme.Muted
import kotlinx.coroutines.launch
import java.io.File

data class Completion(val query: String, val start: Int, val isTag: Boolean)

fun detectCompletion(text: String, cursor: Int): Completion? {
    val before = text.substring(0, cursor.coerceIn(0, text.length))
    val open = before.lastIndexOf("[[")
    if (open >= 0) {
        val seg = before.substring(open)
        if (!seg.contains("]]") && !seg.contains('\n') && seg.length <= 40) {
            return Completion(seg.removePrefix("[["), open, false)
        }
    }
    val m = Regex("""(^|[\s。，,.;；:：])#([^\s#\[\]]{0,20})$""").find(before)
    if (m != null) {
        val tag = m.groupValues[2]
        val start = m.range.last - tag.length
        return Completion(tag, start, true)
    }
    return null
}

@Composable
fun EditorScreen(vm: AppViewModel, path: String, onBack: () -> Unit, onOpenNote: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    val crypto = (ctx.applicationContext as InklyApp).crypto
    val all by vm.allNotes.collectAsState()
    val allTags by vm.tags.collectAsState()
    val fs by vm.fontSize.collectAsState()
    val lh by vm.lineHeight.collectAsState()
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
    var backlinks by remember { mutableStateOf<List<Pair<NoteIndex, String>>>(emptyList()) }
    var showBacklinks by remember { mutableStateOf(false) }
    var loaded by remember(path) { mutableStateOf(false) }
    var completion by remember { mutableStateOf<Completion?>(null) }
    var showLinks by remember { mutableStateOf(false) }
    var outLinks by remember { mutableStateOf<List<String>>(emptyList()) }
    var createLinkTitle by remember { mutableStateOf<String?>(null) }
    var previewLink by remember { mutableStateOf<Pair<NoteIndex, String>?>(null) }
    val scope = rememberCoroutineScope()

    val undoStack = remember(path) { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember(path) { mutableStateListOf<TextFieldValue>() }

    var unlockedKey by remember(path) { mutableStateOf<ByteArray?>(null) }
    var showUnlock by remember { mutableStateOf(false) }
    var unlockPwd by remember { mutableStateOf("") }
    var unlockError by remember { mutableStateOf("") }
    var encryptAfterUnlock by remember { mutableStateOf(false) }
    var showSetPwd by remember { mutableStateOf(false) }
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var pwdError by remember { mutableStateOf("") }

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
            runCatching {
                recognizer.startListening(android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                })
            }
        } else if (!granted) speechError = "需要麦克风权限"
    }

    DisposableEffect(recognizer) { onDispose { recognizer?.destroy() } }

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
            val snippet = "\n![](attachments/$name)\n"
            body = TextFieldValue(body.text + snippet, TextRange(body.text.length + snippet.length))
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

    fun applyCompletion(chosen: String) {
        val comp = completion ?: return
        if (chosen.isBlank()) { completion = null; return }
        pushUndo(undoStack, body)
        redoStack.clear()
        val text = body.text
        val cursor = body.selection.start
        val insert = if (comp.isTag) "#$chosen " else "[[$chosen]]"
        val newText = text.substring(0, comp.start) + insert + text.substring(cursor.coerceAtMost(text.length))
        body = TextFieldValue(newText, TextRange(comp.start + insert.length))
        completion = null
    }

    LaunchedEffect(body.text, title, tagsText) {
        if (!loaded || note == null) return@LaunchedEffect
        kotlinx.coroutines.delay(2500)
        val tags = tagsText.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
        if (note.encrypted) {
            unlockedKey?.let { key -> vm.saveEncrypted(note, crypto.encrypt(key, body.text)) }
        } else {
            vm.saveNote(note, title, body.text, tags)
        }
    }

    BackHandler { saveAndExit() }

    val knownTitles = remember(all) { all.map { it.title }.toSet() }
    val scheme = MaterialTheme.colorScheme
    val styler = remember(scheme) {
        MarkdownStyler(
            headingColor = scheme.primary,
            codeBg = scheme.surfaceVariant,
            linkColor = scheme.primary,
            muted = scheme.onSurfaceVariant
        )
    }
    var showOutline by remember { mutableStateOf(false) }
    val embedNotes = remember(body.text, all) {
        extractEmbeds(body.text).mapNotNull { t -> all.firstOrNull { it.title == t } }
    }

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
                DropdownMenuItem(text = { Text("插入链接") }, onClick = {
                    menuOpen = false
                    val t = body.text
                    val cursor = body.selection.start
                    body = TextFieldValue(t.substring(0, cursor) + "[[" + t.substring(cursor), TextRange(cursor + 2))
                    completion = Completion("", cursor, false)
                })
                DropdownMenuItem(text = { Text("大纲") }, onClick = {
                    menuOpen = false
                    showOutline = true
                })
                DropdownMenuItem(text = { Text("插入图片") }, onClick = {
                    menuOpen = false
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                })
                DropdownMenuItem(text = { Text("移动到文件夹") }, onClick = {
                    menuOpen = false
                    moveTarget = note?.folder ?: ""
                    showMove = true
                })
                DropdownMenuItem(text = { Text("导出 PDF") }, onClick = {
                    menuOpen = false
                    runCatching {
                        val repo = (ctx.applicationContext as InklyApp).repository
                        val safeTitle = title.ifBlank { "未命名" }
                        val html = repo.htmlFor(safeTitle, body.text)
                        val web = android.webkit.WebView(ctx).apply {
                            settings.javaScriptEnabled = false
                            webViewClient = object : android.webkit.WebViewClient() {
                                override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                                    val pm = ctx.getSystemService(android.content.Context.PRINT_SERVICE) as android.print.PrintManager
                                    pm.print(safeTitle, view!!.createPrintDocumentAdapter(safeTitle), null)
                                }
                            }
                            loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                        }
                        web.tag
                    }
                })
                DropdownMenuItem(text = { Text("导出 HTML") }, onClick = {
                    menuOpen = false
                    scope.launch {
                        runCatching {
                            val f = vm.exportHtml(title.ifBlank { "未命名" }, body.text)
                            val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/html"
                                putExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri.fromFile(f))
                                putExtra(android.content.Intent.EXTRA_TEXT, f.readText())
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            ctx.startActivity(android.content.Intent.createChooser(share, "导出 HTML"))
                        }
                    }
                })
                DropdownMenuItem(text = { Text("出链与反链") }, onClick = {
                    menuOpen = false
                    note?.let { n ->
                        scope.launch {
                            outLinks = extractWikiLinks(body.text)
                            backlinks = vm.backlinkContexts(n)
                            showLinks = true
                        }
                    }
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
                ToolBtn("[[") {
                    val t = body.text
                    val cursor = body.selection.start
                    body = TextFieldValue(t.substring(0, cursor) + "[[" + t.substring(cursor), TextRange(cursor + 2))
                    completion = Completion("", cursor, false)
                }
                IconButton(onClick = {
                    speechError = ""
                    val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        if (recognizer == null) speechError = "设备不支持语音识别" else {
                            recognizer.setRecognitionListener(speechListener)
                            runCatching {
                                recognizer.startListening(android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                                })
                            }
                        }
                    } else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                }) { Icon(Icons.Default.Mic, contentDescription = "语音", tint = if (listening) Amber else InkBlue) }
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

        if (completion != null && !preview) {
            val comp = completion!!
            val matches = if (comp.isTag) {
                allTags.filter { it.contains(comp.query, true) }.take(8)
            } else {
                all.map { it.title }.filter { it.contains(comp.query, true) }.distinct().take(8)
            }
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column {
                    LazyColumn(Modifier.heightIn(max = 200.dp)) {
                        items(matches) { m ->
                            Text(
                                if (comp.isTag) "#$m" else m,
                                modifier = Modifier.fillMaxWidth().clickable { applyCompletion(m) }.padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        item {
                            Text(
                                "新建「${comp.query}」",
                                modifier = Modifier.fillMaxWidth().clickable { applyCompletion(comp.query) }.padding(12.dp),
                                color = InkBlue
                            )
                        }
                    }
                }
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
                MarkdownPreview(
                    body.text,
                    Modifier.fillMaxWidth(),
                    knownTitles = knownTitles,
                    fontSize = fs.toFloat(),
                    onOpenNote = { linkTitle ->
                        val target = vm.allNotes.value.firstOrNull { it.title == linkTitle }
                        if (target != null) {
                            previewLink = target to (target.content.take(220))
                        } else {
                            createLinkTitle = linkTitle
                        }
                    }
                )
                embedNotes.forEach { e ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text("引用：${e.title}", fontWeight = FontWeight.SemiBold, color = InkBlue)
                            Text(e.content.take(160).ifBlank { "（空笔记）" }, style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                    }
                }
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
                    completion = detectCompletion(nv.text, nv.selection.start)
                },
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
                textStyle = TextStyle(fontSize = fs.sp, color = MaterialTheme.colorScheme.onSurface, lineHeight = lh.sp),
                visualTransformation = styler,
                decorationBox = { inner ->
                    if (body.text.isEmpty()) Text("开始写点什么… 支持 Markdown", color = Muted, fontSize = 16.sp)
                    inner()
                }
            )
        }
    }

    if (showOutline) {
        val headings = extractHeadings(body.text)
        AlertDialog(
            onDismissRequest = { showOutline = false },
            title = { Text("大纲（${headings.size}）") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (headings.isEmpty()) {
                        Text("正文里还没有 # 标题", color = Muted)
                    }
                    headings.forEach { h ->
                        Text(
                            h.title,
                            modifier = Modifier.fillMaxWidth()
                                .clickable {
                                    body = body.copy(selection = TextRange(h.offset))
                                    showOutline = false
                                }
                                .padding(start = ((h.level - 1) * 12).dp, top = 6.dp, bottom = 6.dp),
                            color = if (h.level == 1) InkBlue else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showOutline = false }) { Text("关闭") } }
        )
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
            text = { Text("文件会移入回收站，可在设置里恢复。") },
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

    if (showLinks) {
        AlertDialog(
            onDismissRequest = { showLinks = false },
            title = { Text("链接") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("出链（${outLinks.size}）", fontWeight = FontWeight.SemiBold)
                    if (outLinks.isEmpty()) Text("本文没有引用别的笔记", color = Muted, style = MaterialTheme.typography.bodySmall)
                    outLinks.forEach { l -> Text("· $l", modifier = Modifier.padding(vertical = 3.dp)) }
                    Spacer(Modifier.height(12.dp))
                    Text("反向链接（${backlinks.size}）", fontWeight = FontWeight.SemiBold)
                    if (backlinks.isEmpty()) Text("还没有笔记引用这篇", color = Muted, style = MaterialTheme.typography.bodySmall)
                    backlinks.forEach { (n, ctxLine) ->
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text(n.title, color = InkBlue)
                            if (ctxLine.isNotBlank()) {
                                Text("…$ctxLine…", style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 2)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLinks = false }) { Text("关闭") } }
        )
    }

    previewLink?.let { (target, snippet) ->
        AlertDialog(
            onDismissRequest = { previewLink = null },
            title = { Text(target.title) },
            text = { Text(snippet.ifBlank { "（空笔记）" }, style = MaterialTheme.typography.bodySmall, color = Muted) },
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
