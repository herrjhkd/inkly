package com.inkly.data

data class NoteMeta(
    val title: String,
    val tags: List<String>,
    val favorite: Boolean,
    val encrypted: Boolean,
    val created: Long,
    val updated: Long
)

object Frontmatter {
    private const val SEP = "---"

    fun parse(raw: String): Pair<NoteMeta, String> {
        val fallback = NoteMeta("", emptyList(), false, false, 0L, 0L)
        if (!raw.startsWith("$SEP\n") && raw != SEP) {
            return fallback to raw
        }
        val end = raw.indexOf("\n$SEP", 3)
        if (end < 0) return fallback to raw
        val header = raw.substring(3, end).trim()
        val bodyStart = raw.indexOf('\n', end + 1)
        val body = if (bodyStart < 0 || bodyStart + 1 >= raw.length) "" else raw.substring(bodyStart + 1)

        var title = ""
        var tags = emptyList<String>()
        var favorite = false
        var encrypted = false
        var created = 0L
        var updated = 0L

        header.lineSequence().forEach { line ->
            val idx = line.indexOf(':')
            if (idx <= 0) return@forEach
            val key = line.substring(0, idx).trim()
            val value = line.substring(idx + 1).trim()
            when (key) {
                "title" -> title = value
                "tags" -> tags = value.removePrefix("[").removeSuffix("]")
                    .split(",").map { it.trim().trim('"') }.filter { it.isNotEmpty() }
                "favorite" -> favorite = value.equals("true", true)
                "encrypted" -> encrypted = value.equals("true", true)
                "created" -> created = value.toLongOrNull() ?: 0L
                "updated" -> updated = value.toLongOrNull() ?: 0L
            }
        }
        return NoteMeta(title, tags, favorite, encrypted, created, updated) to body
    }

    fun build(meta: NoteMeta, body: String): String {
        val sb = StringBuilder()
        sb.append(SEP).append('\n')
        sb.append("title: ").append(meta.title.replace("\n", " ")).append('\n')
        if (meta.tags.isNotEmpty()) {
            sb.append("tags: ").append(meta.tags.joinToString(", ")).append('\n')
        }
        sb.append("favorite: ").append(meta.favorite).append('\n')
        sb.append("encrypted: ").append(meta.encrypted).append('\n')
        sb.append("created: ").append(meta.created).append('\n')
        sb.append("updated: ").append(meta.updated).append('\n')
        sb.append(SEP).append('\n')
        sb.append(body)
        return sb.toString()
    }
}
