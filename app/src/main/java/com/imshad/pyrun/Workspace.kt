package com.imshad.pyrun

import android.content.Context
import java.io.File

/** Scripts live in the app's private workspace folder. */
class Workspace(context: Context) {
    val root: File = File(context.filesDir, "workspace").apply { mkdirs() }

    fun list(): List<File> =
        root.walkTopDown()
            .onEnter { it == root || (!it.name.startsWith(".") && it.name != "__pycache__") }
            .filter { it.isFile && !it.name.startsWith(".") }
            .sortedByDescending { it.lastModified() }
            .toList()

    fun rel(f: File): String = f.relativeTo(root).path

    fun file(rel: String): File = File(root, rel)

    fun uniqueName(base: String = "untitled", ext: String = ".py"): File {
        var f = File(root, "$base$ext")
        var n = 1
        while (f.exists()) {
            f = File(root, "${base}_$n$ext"); n++
        }
        return f
    }

    fun create(name: String, content: String = ""): File {
        val clean = name.trim().ifEmpty { "untitled.py" }
        var f = File(root, clean)
        if (f.exists()) {
            val dot = clean.lastIndexOf('.')
            val base = if (dot > 0) clean.substring(0, dot) else clean
            val ext = if (dot > 0) clean.substring(dot) else ""
            f = uniqueName(base, ext)
        }
        f.parentFile?.mkdirs()
        f.writeText(content)
        return f
    }

    fun read(f: File): String = if (f.exists()) f.readText() else ""

    fun write(f: File, text: String) {
        f.parentFile?.mkdirs()
        f.writeText(text)
    }
}
