package com.inkly.util

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("inkly_prefs", Context.MODE_PRIVATE)

    var themeMode: Int
        get() = sp.getInt("theme", 0)
        set(value) { sp.edit().putInt("theme", value).apply() }

    var sortMode: Int
        get() = sp.getInt("sort", 0)
        set(value) { sp.edit().putInt("sort", value).apply() }

    var fontSize: Int
        get() = sp.getInt("font_size", 16)
        set(value) { sp.edit().putInt("font_size", value.coerceIn(12, 24)).apply() }

    var lineHeight: Int
        get() = sp.getInt("line_height", 25)
        set(value) { sp.edit().putInt("line_height", value.coerceIn(18, 40)).apply() }
}
