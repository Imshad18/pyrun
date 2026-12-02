package com.imshad.pyrun

import android.content.Context
import android.content.SharedPreferences

class Prefs(context: Context) {
    val sp: SharedPreferences = context.getSharedPreferences("pyrun", Context.MODE_PRIVATE)

    var fontSize: Float
        get() = sp.getFloat("font_size", 14f)
        set(v) = sp.edit().putFloat("font_size", v).apply()
    var wordWrap: Boolean
        get() = sp.getBoolean("word_wrap", false)
        set(v) = sp.edit().putBoolean("word_wrap", v).apply()
    var lineNumbers: Boolean
        get() = sp.getBoolean("line_numbers", true)
        set(v) = sp.edit().putBoolean("line_numbers", v).apply()
    var showWhitespace: Boolean
        get() = sp.getBoolean("whitespace", true)
        set(v) = sp.edit().putBoolean("whitespace", v).apply()
    var autocomplete: Boolean
        get() = sp.getBoolean("autocomplete", true)
        set(v) = sp.edit().putBoolean("autocomplete", v).apply()
    var stickyScroll: Boolean
        get() = sp.getBoolean("sticky", true)
        set(v) = sp.edit().putBoolean("sticky", v).apply()
    var clearOnRun: Boolean
        get() = sp.getBoolean("clear_on_run", true)
        set(v) = sp.edit().putBoolean("clear_on_run", v).apply()
    var autosave: Boolean
        get() = sp.getBoolean("autosave", true)
        set(v) = sp.edit().putBoolean("autosave", v).apply()
    var keepAwake: Boolean
        get() = sp.getBoolean("keep_awake", true)
        set(v) = sp.edit().putBoolean("keep_awake", v).apply()
    var useChaquoRepo: Boolean
        get() = sp.getBoolean("chaquo_repo", true)
        set(v) = sp.edit().putBoolean("chaquo_repo", v).apply()

    var consoleHeight: Int
        get() = sp.getInt("console_height", -1)
        set(v) = sp.edit().putInt("console_height", v).apply()
    var consoleFolded: Boolean
        get() = sp.getBoolean("console_folded", false)
        set(v) = sp.edit().putBoolean("console_folded", v).apply()

    var openTabs: List<String>
        get() = sp.getString("tabs", "")!!.split('\n').filter { it.isNotBlank() }
        set(v) = sp.edit().putString("tabs", v.joinToString("\n")).apply()
    var currentTab: Int
        get() = sp.getInt("current_tab", 0)
        set(v) = sp.edit().putInt("current_tab", v).apply()
    var firstRunDone: Boolean
        get() = sp.getBoolean("first_run_done", false)
        set(v) = sp.edit().putBoolean("first_run_done", v).apply()
    var wheelsVersion: Int
        get() = sp.getInt("wheels_version", -1)
        set(v) = sp.edit().putInt("wheels_version", v).apply()
}
