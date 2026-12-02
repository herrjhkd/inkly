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
}
