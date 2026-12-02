package com.imshad.pyrun

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import io.github.rosemoe.sora.langs.textmate.TextMateColorScheme
import io.github.rosemoe.sora.langs.textmate.TextMateLanguage
import io.github.rosemoe.sora.langs.textmate.registry.FileProviderRegistry
import io.github.rosemoe.sora.langs.textmate.registry.GrammarRegistry
import io.github.rosemoe.sora.langs.textmate.registry.ThemeRegistry
import io.github.rosemoe.sora.langs.textmate.registry.model.ThemeModel
import io.github.rosemoe.sora.langs.textmate.registry.provider.AssetsFileResolver
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.component.EditorAutoCompletion
import io.github.rosemoe.sora.widget.getComponent
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import org.eclipse.tm4e.core.registry.IThemeSource

object EditorSetup {
    private var registryReady = false
    private var font: Typeface? = null

    fun font(context: Context): Typeface {
        font?.let { return it }
        val f = ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE
        font = f
        return f
    }

    @Synchronized
    fun ensureRegistry(context: Context) {
        if (registryReady) return
        FileProviderRegistry.getInstance().addFileProvider(AssetsFileResolver(context.applicationContext.assets))
        val path = "textmate/pyrun-theme.json"
        val themes = ThemeRegistry.getInstance()
        themes.loadTheme(
            ThemeModel(
                IThemeSource.fromInputStream(
                    FileProviderRegistry.getInstance().tryGetInputStream(path), path, null
                ), "pyrun"
            ).apply { isDark = true }
        )
        themes.setTheme("pyrun")
        GrammarRegistry.getInstance().loadGrammars("textmate/languages.json")
        registryReady = true
    }

    fun configure(editor: CodeEditor, context: Context, prefs: Prefs) {
        ensureRegistry(context)
        val tf = font(context)
        editor.typefaceText = tf
        editor.typefaceLineNumber = tf
        editor.colorScheme = TextMateColorScheme.create(ThemeRegistry.getInstance())
        val lang = TextMateLanguage.create("source.python", true)
        lang.setCompleterKeywords(PY_WORDS)
        lang.tabSize = 4
        lang.useTab(false)
        editor.setEditorLanguage(lang)
        editor.tabWidth = 4
        editor.setLineSpacing(2f, 1.12f)
        editor.isHighlightCurrentLine = true
        editor.isHighlightBracketPair = true
        editor.isBlockLineEnabled = true
        editor.isCursorAnimationEnabled = true
        editor.isScalable = true
        editor.setDividerWidth(0f)
        applyColors(editor)
        applyPrefs(editor, prefs)
        editor.getComponent<EditorAutoCompletion>().setEnabledAnimation(true)
    }

    fun applyPrefs(editor: CodeEditor, prefs: Prefs) {
        editor.setTextSize(prefs.fontSize)
        editor.isWordwrap = prefs.wordWrap
        editor.isLineNumberEnabled = prefs.lineNumbers
        editor.props.stickyScroll = prefs.stickyScroll
        editor.nonPrintablePaintingFlags = if (prefs.showWhitespace)
            CodeEditor.FLAG_DRAW_WHITESPACE_LEADING or CodeEditor.FLAG_DRAW_WHITESPACE_IN_SELECTION
        else 0
        editor.getComponent<EditorAutoCompletion>().isEnabled = prefs.autocomplete
    }

    private fun applyColors(editor: CodeEditor) {
        val s = editor.colorScheme
        val bg = 0xFF050505.toInt()
        val lime = 0xFFC8FF2E.toInt()
        val pink = 0xFFFF2E88.toInt()
        val stroke = 0xFF2E1B33.toInt()
        val surface2 = 0xFF160E17.toInt()
        val cream = 0xFFF6F1E7.toInt()
        s.setColor(EditorColorScheme.WHOLE_BACKGROUND, bg)
        s.setColor(EditorColorScheme.LINE_NUMBER_BACKGROUND, bg)
        s.setColor(EditorColorScheme.LINE_DIVIDER, bg)
        s.setColor(EditorColorScheme.LINE_NUMBER, 0xFF5E4470.toInt())
        s.setColor(EditorColorScheme.LINE_NUMBER_CURRENT, lime)
        s.setColor(EditorColorScheme.CURRENT_LINE, 0xFF110A10.toInt())
        s.setColor(EditorColorScheme.SELECTION_INSERT, lime)
        s.setColor(EditorColorScheme.SELECTION_HANDLE, lime)
        s.setColor(EditorColorScheme.SELECTED_TEXT_BACKGROUND, 0xFF4A1A3C.toInt())
        s.setColor(EditorColorScheme.MATCHED_TEXT_BACKGROUND, 0x66FF2E88)
        s.setColor(EditorColorScheme.SCROLL_BAR_THUMB, 0xFF4A2F5A.toInt())
        s.setColor(EditorColorScheme.SCROLL_BAR_THUMB_PRESSED, lime)
        s.setColor(EditorColorScheme.SCROLL_BAR_TRACK, 0x00000000)
        s.setColor(EditorColorScheme.BLOCK_LINE, 0xFF22152A.toInt())
        s.setColor(EditorColorScheme.BLOCK_LINE_CURRENT, 0xFF7A3D8C.toInt())
        s.setColor(EditorColorScheme.SIDE_BLOCK_LINE, 0xFF7A3D8C.toInt())
        s.setColor(EditorColorScheme.NON_PRINTABLE_CHAR, 0xFF3A2440.toInt())
        s.setColor(EditorColorScheme.UNDERLINE, pink)
        s.setColor(EditorColorScheme.HIGHLIGHTED_DELIMITERS_FOREGROUND, lime)
        s.setColor(EditorColorScheme.HIGHLIGHTED_DELIMITERS_UNDERLINE, lime)
        s.setColor(EditorColorScheme.HIGHLIGHTED_DELIMITERS_BACKGROUND, 0x00000000)
        s.setColor(EditorColorScheme.COMPLETION_WND_BACKGROUND, surface2)
        s.setColor(EditorColorScheme.COMPLETION_WND_CORNER, stroke)
        s.setColor(EditorColorScheme.COMPLETION_WND_TEXT_PRIMARY, cream)
        s.setColor(EditorColorScheme.COMPLETION_WND_TEXT_SECONDARY, 0xFFBFA6E8.toInt())
        s.setColor(EditorColorScheme.COMPLETION_WND_ITEM_CURRENT, 0xFF2E1230.toInt())
        s.setColor(EditorColorScheme.TEXT_ACTION_WINDOW_BACKGROUND, surface2)
        s.setColor(EditorColorScheme.TEXT_ACTION_WINDOW_ICON_COLOR, cream)
        s.setColor(EditorColorScheme.STICKY_SCROLL_DIVIDER, stroke)
        s.setColor(EditorColorScheme.LINE_BLOCK_LABEL, surface2)
        s.setColor(EditorColorScheme.PROBLEM_ERROR, pink)
        s.setColor(EditorColorScheme.PROBLEM_WARNING, 0xFFFFE45C.toInt())
        s.setColor(EditorColorScheme.PROBLEM_TYPO, 0xFFA970FF.toInt())
        s.setColor(EditorColorScheme.SNIPPET_BACKGROUND_EDITING, 0x33C8FF2E)
        s.setColor(EditorColorScheme.SNIPPET_BACKGROUND_RELATED, 0x22C8FF2E)
        s.setColor(EditorColorScheme.SNIPPET_BACKGROUND_INACTIVE, 0x11C8FF2E)
        editor.invalidate()
    }

    val PY_WORDS = arrayOf(
        // keywords
        "False", "None", "True", "and", "as", "assert", "async", "await", "break", "class",
        "continue", "def", "del", "elif", "else", "except", "finally", "for", "from", "global",
        "if", "import", "in", "is", "lambda", "nonlocal", "not", "or", "pass", "raise", "return",
        "try", "while", "with", "yield", "match", "case", "self", "cls",
        // builtins
        "abs", "aiter", "all", "anext", "any", "ascii", "bin", "bool", "breakpoint", "bytearray",
        "bytes", "callable", "chr", "classmethod", "compile", "complex", "delattr", "dict", "dir",
        "divmod", "enumerate", "eval", "exec", "filter", "float", "format", "frozenset", "getattr",
        "globals", "hasattr", "hash", "help", "hex", "id", "input", "int", "isinstance",
        "issubclass", "iter", "len", "list", "locals", "map", "max", "memoryview", "min", "next",
        "object", "oct", "open", "ord", "pow", "print", "property", "range", "repr", "reversed",
        "round", "set", "setattr", "slice", "sorted", "staticmethod", "str", "sum", "super",
        "tuple", "type", "vars", "zip", "__name__", "__main__", "__init__", "__str__", "__repr__",
        "Exception", "ValueError", "TypeError", "KeyError", "IndexError", "RuntimeError",
        "StopIteration", "KeyboardInterrupt", "FileNotFoundError", "ZeroDivisionError",
        "AttributeError", "ImportError", "NotImplementedError", "OSError",
        // common modules
        "os", "sys", "math", "random", "time", "datetime", "json", "re", "collections",
        "itertools", "functools", "pathlib", "asyncio", "threading", "subprocess", "typing",
        "dataclasses", "statistics", "string", "urllib", "requests", "numpy", "pandas",
        "matplotlib", "pyplot"
    )
}
