package com.inkly.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class NoteRepository(private val context: Context, private val db: AppDatabase) {

    private val notesDir: File = File(context.filesDir, "notes").apply { mkdirs() }
    private val attachDir: File = File(context.filesDir, "attachments").apply { mkdirs() }
    private val trashDir: File = File(notesDir, ".trash").apply { mkdirs() }

    data class TrashItem(val path: String, val title: String, val deletedAt: Long)

    fun notesRoot(): File = notesDir
    fun attachmentsRoot(): File = attachDir

    val dao get() = db.noteDao()
    val folderDao get() = db.folderDao()

    suspend fun sync() = withContext(Dispatchers.IO) {
        runCatching {
            runCatching {
                val cutoff = System.currentTimeMillis() - 30L * 24 * 3600 * 1000
                trashDir.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }
            }
            val files = notesDir.walkTopDown()
                .filter { it.isFile && it.name.endsWith(".md", ignoreCase = true) }
                .filter { !it.relativeTo(notesDir).invariantSeparatorsPath.startsWith(".trash/") }
                .toList()
            val items = files.mapNotNull { f ->
                runCatching {
                    val rel = f.relativeTo(notesDir).invariantSeparatorsPath
                    val (meta, body) = Frontmatter.parse(f.readText())
                    val title = meta.title.ifBlank { f.nameWithoutExtension }
                    NoteIndex(
                        path = rel,
                        title = title,
                        content = if (meta.encrypted) "" else body,
                        tags = meta.tags.joinToString(","),
                        folder = rel.substringBeforeLast('/', ""),
                        favorite = meta.favorite,
                        encrypted = meta.encrypted,
                        createdAt = if (meta.created > 0) meta.created else f.lastModified(),
                        updatedAt = if (meta.updated > 0) meta.updated else f.lastModified(),
                        properties = extractProps(body)
                    )
                }.getOrNull()
            }
            val dirs = notesDir.walkTopDown()
                .filter { it.isDirectory && it != notesDir }
                .filter { !it.relativeTo(notesDir).invariantSeparatorsPath.startsWith(".trash") }
                .map { it.relativeTo(notesDir).invariantSeparatorsPath }
                .toList()
            dao.deleteAll()
            dao.insertAll(items)
            folderDao.deleteAll()
            folderDao.insertAll(dirs.map { Folder(it) })
            Log.d("Inkly", "sync ${items.size} notes, ${dirs.size} folders")
        }
    }

    fun readBody(note: NoteIndex): String {
        val f = File(notesDir, note.path)
        if (!f.exists()) return ""
        val (_, body) = Frontmatter.parse(f.readText())
        return body
    }

    suspend fun create(title: String, folder: String = "", bodyTemplate: String = ""): NoteIndex = withContext(Dispatchers.IO) {
        val dir = if (folder.isBlank()) notesDir else File(notesDir, folder).apply { mkdirs() }
        val base = sanitize(title.ifBlank { "未命名" })
        var file = File(dir, "$base.md")
        var n = 2
        while (file.exists()) {
            file = File(dir, "$base ($n).md")
            n++
        }
        val now = System.currentTimeMillis()
        val meta = NoteMeta(title.ifBlank { "未命名" }, emptyList(), false, false, now, now)
        file.writeText(Frontmatter.build(meta, bodyTemplate))
        val rel = file.relativeTo(notesDir).invariantSeparatorsPath
        NoteIndex(rel, meta.title, bodyTemplate, "", folder, false, false, now, now, extractProps(bodyTemplate)).also { dao.upsert(it) }
    }

    suspend fun appendJournal(dateKey: String, text: String) = withContext(Dispatchers.IO) {
        val note = createJournal(dateKey)
        val body = readBody(note)
        save(note, body.trimEnd() + "\n- " + text.trim() + "\n")
    }

    suspend fun createJournal(dateKey: String): NoteIndex = withContext(Dispatchers.IO) {
        val rel = "journal/$dateKey.md"
        val f = File(notesDir, rel)
        if (f.exists()) {
            dao.get(rel)?.let { return@withContext it }
            sync()
            return@withContext dao.get(rel) ?: NoteIndex(rel, dateKey, "", "", "journal", false, false, System.currentTimeMillis(), System.currentTimeMillis())
        }
        f.parentFile?.mkdirs()
        val now = System.currentTimeMillis()
        val body = "# $dateKey\n\n## 今天\n\n## 记录\n\n## 待办\n- [ ] \n"
        f.writeText(Frontmatter.build(NoteMeta(dateKey, listOf("日记"), false, false, now, now), body))
        NoteIndex(rel, dateKey, body, "日记", "journal", false, false, now, now, extractProps(body)).also { dao.upsert(it) }
    }

    suspend fun createFolder(name: String): String = withContext(Dispatchers.IO) {
        val cleaned = name.trim().trim('/')
        val rel = if (cleaned.isBlank()) "" else cleaned
        if (rel.isNotBlank()) {
            File(notesDir, rel).mkdirs()
            folderDao.insertAll(listOf(Folder(rel)))
        }
        rel
    }

    suspend fun moveToFolder(note: NoteIndex, folder: String) = withContext(Dispatchers.IO) {
        val src = File(notesDir, note.path)
        val destDir = if (folder.isBlank()) notesDir else File(notesDir, folder).apply { mkdirs() }
        var dest = File(destDir, src.name)
        var n = 2
        while (dest.exists() && dest.absolutePath != src.absolutePath) {
            dest = File(destDir, "${src.nameWithoutExtension} ($n).md")
            n++
        }
        if (src.exists() && src.absolutePath != dest.absolutePath) {
            src.renameTo(dest)
        }
        if (dest.exists()) {
            val newRel = dest.relativeTo(notesDir).invariantSeparatorsPath
            dao.deletePath(note.path)
            dao.upsert(note.copy(path = newRel, folder = folder))
        }
    }

    suspend fun save(note: NoteIndex, body: String) = withContext(Dispatchers.IO) {
        val f = File(notesDir, note.path)
        f.parentFile?.mkdirs()
        val now = System.currentTimeMillis()
        val meta = NoteMeta(note.title, note.tagList, note.favorite, note.encrypted, note.createdAt, now)
        f.writeText(Frontmatter.build(meta, body))
        dao.upsert(note.copy(content = if (note.encrypted) "" else body, updatedAt = now, properties = if (note.encrypted) "" else extractProps(body)))
    }

    suspend fun saveEncrypted(note: NoteIndex, cipherText: String) = withContext(Dispatchers.IO) {
        val f = File(notesDir, note.path)
        f.parentFile?.mkdirs()
        val now = System.currentTimeMillis()
        val meta = NoteMeta(note.title, note.tagList, note.favorite, true, note.createdAt, now)
        f.writeText(Frontmatter.build(meta, cipherText))
        dao.upsert(note.copy(content = "", encrypted = true, updatedAt = now))
    }

    suspend fun toggleFavorite(note: NoteIndex) = withContext(Dispatchers.IO) {
        val body = readBody(note)
        val now = System.currentTimeMillis()
        val meta = NoteMeta(note.title, note.tagList, !note.favorite, note.encrypted, note.createdAt, now)
        File(notesDir, note.path).writeText(Frontmatter.build(meta, body))
        dao.upsert(note.copy(favorite = !note.favorite, updatedAt = now))
    }

    suspend fun delete(note: NoteIndex) = withContext(Dispatchers.IO) {
        val src = File(notesDir, note.path)
        if (src.exists()) {
            val dest = File(trashDir, note.path)
            dest.parentFile?.mkdirs()
            src.renameTo(dest)
        }
        dao.deletePath(note.path)
    }

    suspend fun trashList(): List<TrashItem> = withContext(Dispatchers.IO) {
        if (!trashDir.exists()) return@withContext emptyList()
        trashDir.walkTopDown()
            .filter { it.isFile && it.name.endsWith(".md", ignoreCase = true) }
            .map { f ->
                val rel = f.relativeTo(trashDir).invariantSeparatorsPath
                val (meta, _) = Frontmatter.parse(runCatching { f.readText() }.getOrDefault(""))
                TrashItem(rel, meta.title.ifBlank { f.nameWithoutExtension }, f.lastModified())
            }
            .sortedByDescending { it.deletedAt }
            .toList()
    }

    suspend fun restore(path: String): Boolean = withContext(Dispatchers.IO) {
        val src = File(trashDir, path)
        if (!src.exists()) return@withContext false
        val dest = File(notesDir, path)
        dest.parentFile?.mkdirs()
        val ok = src.renameTo(dest)
        if (ok) sync()
        ok
    }

    suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        trashDir.deleteRecursively()
        trashDir.mkdirs()
    }

    suspend fun setTags(note: NoteIndex, tags: List<String>) = withContext(Dispatchers.IO) {
        val body = readBody(note)
        val now = System.currentTimeMillis()
        File(notesDir, note.path).writeText(Frontmatter.build(NoteMeta(note.title, tags, note.favorite, note.encrypted, note.createdAt, now), body))
        dao.upsert(note.copy(tags = tags.joinToString(","), updatedAt = now))
    }

    suspend fun setTitle(note: NoteIndex, newTitle: String) = withContext(Dispatchers.IO) {
        val body = readBody(note)
        val now = System.currentTimeMillis()
        val oldFile = File(notesDir, note.path)
        val dir = oldFile.parentFile ?: notesDir
        val base = sanitize(newTitle.ifBlank { "未命名" })
        var target = File(dir, "$base.md")
        var n = 2
        while (target.exists() && target != oldFile) {
            target = File(dir, "$base ($n).md"); n++
        }
        oldFile.writeText(Frontmatter.build(NoteMeta(newTitle, note.tagList, note.favorite, note.encrypted, note.createdAt, now), body))
        if (target != oldFile) oldFile.renameTo(target)
        val newRel = target.relativeTo(notesDir).invariantSeparatorsPath
        dao.deletePath(note.path)
        dao.upsert(note.copy(path = newRel, title = newTitle, updatedAt = now))
    }

    suspend fun backlinks(note: NoteIndex): List<NoteIndex> = withContext(Dispatchers.IO) {
        runCatching { dao.findByContent("%[[${note.title}]]%", note.path) }.getOrDefault(emptyList())
    }

    suspend fun importSharedText(text: String): NoteIndex = withContext(Dispatchers.IO) {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        val title = firstLine.ifBlank { "剪藏" }.take(40)
        create(title, "").also { note ->
            save(note, text)
        }
    }

    suspend fun orphanAttachments(): List<String> = withContext(Dispatchers.IO) {
        val used = mutableSetOf<String>()
        dao.observeAll()
        val notes = runCatching { dao.findByContent("%attachments/%", "") }.getOrDefault(emptyList())
        Regex("""attachments/([^)\s]+)""").findAll(notes.joinToString("\n") { it.content }).forEach {
            used.add(it.groupValues[1])
        }
        attachDir.listFiles()?.filter { it.isFile && it.name !in used }?.map { it.name }?.sorted() ?: emptyList()
    }

    suspend fun deleteAttachment(name: String) = withContext(Dispatchers.IO) {
        File(attachDir, name).delete()
    }

    suspend fun exportHtml(title: String, markdown: String): File = withContext(Dispatchers.IO) {
        val html = buildHtml(title, markdown)
        val dir = File(context.getExternalFilesDir(null), "export").apply { mkdirs() }
        val f = File(dir, sanitize(title) + ".html")
        f.writeText(html)
        f
    }

    private fun markdownToHtml(markdown: String): String = runCatching {
        val parser = org.commonmark.parser.Parser.builder().build()
        val renderer = org.commonmark.renderer.html.HtmlRenderer.builder().build()
        renderer.render(parser.parse(markdown))
    }.getOrDefault(markdown)

    fun htmlFor(title: String, markdown: String): String = buildHtml(title, markdown)

    private fun buildHtml(title: String, markdown: String): String {
        val body = markdownToHtml(markdown)
        return """<!DOCTYPE html>
<html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>$title</title>
<style>
body{font-family:-apple-system,"Noto Sans SC",sans-serif;max-width:720px;margin:0 auto;padding:24px;line-height:1.7;color:#1f2328;background:#fafaf8}
h1,h2,h3{color:#3b5bdb}
code{background:#f2f0eb;padding:2px 5px;border-radius:4px;font-family:monospace}
pre{background:#f2f0eb;padding:12px;border-radius:8px;overflow:auto}
blockquote{border-left:3px solid #3b5bdb;margin:0;padding-left:14px;color:#666}
img{max-width:100%}
table{border-collapse:collapse}td,th{border:1px solid #ddd;padding:6px 10px}
</style></head><body>$body</body></html>"""
    }

    suspend fun createBackupZip(): File = withContext(Dispatchers.IO) {
        val dir = File(context.getExternalFilesDir(null), "backup").apply { mkdirs() }
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())
        val out = File(dir, "inkly-backup-$stamp.zip")
        java.util.zip.ZipOutputStream(out.outputStream().buffered()).use { zos ->
            fun addDir(root: File, prefix: String) {
                root.walkTopDown().filter { it.isFile && !it.relativeTo(root).invariantSeparatorsPath.startsWith(".trash") }.forEach { f ->
                    val rel = f.relativeTo(root).invariantSeparatorsPath
                    zos.putNextEntry(java.util.zip.ZipEntry("$prefix/$rel"))
                    f.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            addDir(notesDir, "notes")
            addDir(attachDir, "attachments")
        }
        out
    }

    suspend fun restoreBackup(uri: android.net.Uri): Int = withContext(Dispatchers.IO) {
        var count = 0
        context.contentResolver.openInputStream(uri)?.use { input ->
            java.util.zip.ZipInputStream(input.buffered()).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    val name = e.name
                    if (!name.contains("..") && (name.startsWith("notes/") || name.startsWith("attachments/"))) {
                        val target = File(context.filesDir, name)
                        target.parentFile?.mkdirs()
                        target.outputStream().use { zis.copyTo(it) }
                        count++
                    }
                    zis.closeEntry()
                    e = zis.nextEntry
                }
            }
        }
        sync()
        count
    }

    fun exportAllToDownloads(): File? {
        return runCatching {
            val dest = File(context.getExternalFilesDir(null), "export-notes").apply { mkdirs() }
            notesDir.copyRecursively(dest, overwrite = true)
            dest
        }.getOrNull()
    }

    private fun extractProps(body: String): String =
        Regex("(?m)^([A-Za-z\\u4e00-\\u9fa5][A-Za-z0-9\\u4e00-\\u9fa5_]*)\\s*::\\s*(.+)$")
            .findAll(body)
            .map { "${it.groupValues[1]}=${it.groupValues[2].trim()}" }
            .joinToString(";")

    private fun sanitize(name: String): String {
        val cleaned = name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().trim('.')
        return cleaned.ifBlank { "未命名" }.take(80)
    }
}
