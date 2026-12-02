package com.imshad.pyrun

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan

/**
 * Streaming ANSI SGR parser. Feed chunks, get styled text back.
 * Handles colors (16 / 256 / truecolor), bold, italic, underline, dim,
 * and reports carriage returns / clear-screen so the console can act on them.
 */
class Ansi(private val defaultFg: Int) {
    private var fg: Int? = null
    private var bg: Int? = null
    private var bold = false
    private var italic = false
    private var underline = false
    private var dim = false
    private var pending = ""

    sealed class Piece {
        class Text(val text: CharSequence) : Piece()
        object CarriageReturn : Piece()
        object Clear : Piece()
    }

    fun reset() {
        fg = null; bg = null; bold = false; italic = false; underline = false; dim = false; pending = ""
    }

    fun feed(chunk: String, forceFg: Int? = null): List<Piece> {
        val s = pending + chunk
        pending = ""
        val out = ArrayList<Piece>()
        val sb = SpannableStringBuilder()
        var runStart = 0
        var i = 0

        fun closeRun() {
            if (sb.length > runStart) applyStyle(sb, runStart, sb.length, forceFg)
            runStart = sb.length
        }

        fun flushText() {
            closeRun()
            if (sb.isNotEmpty()) out.add(Piece.Text(SpannableStringBuilder(sb)))
            sb.clear(); sb.clearSpans(); runStart = 0
        }

        while (i < s.length) {
            val c = s[i]
            when {
                c == '\u001b' -> {
                    if (i + 1 >= s.length) { pending = s.substring(i); break }
                    if (s[i + 1] == '[') {
                        var j = i + 2
                        while (j < s.length && (s[j].isDigit() || s[j] == ';' || s[j] == '?')) j++
                        if (j >= s.length) { pending = s.substring(i); break }
                        val cmd = s[j]
                        val params = s.substring(i + 2, j)
                        if (cmd == 'm') {
                            closeRun()
                            applySgr(params)
                        } else if (cmd == 'J' && (params == "2" || params == "3")) {
                            flushText(); out.add(Piece.Clear)
                        } else if (cmd == 'K') {
                            // erase line: ignore
                        }
                        i = j + 1
                        continue
                    } else if (s[i + 1] == ']') {
                        // OSC ... BEL or ST : skip (hyperlinks, titles)
                        var j = i + 2
                        var end = -1
                        while (j < s.length) {
                            if (s[j] == '\u0007') { end = j + 1; break }
                            if (s[j] == '\u001b' && j + 1 < s.length && s[j + 1] == '\\') { end = j + 2; break }
                            j++
                        }
                        if (end == -1) { pending = s.substring(i); break }
                        i = end
                        continue
                    } else {
                        i += 2
                        continue
                    }
                }
                c == '\r' -> {
                    if (i + 1 < s.length && s[i + 1] == '\n') {
                        sb.append('\n'); i += 2; continue
                    }
                    if (i + 1 >= s.length) { pending = "\r"; i++; continue }
                    flushText(); out.add(Piece.CarriageReturn)
                }
                c == '\b' || c == '\u0007' -> { /* ignore */ }
                else -> sb.append(c)
            }
            i++
        }
        flushText()
        // a trailing lone "\r" is kept pending; if nothing follows soon, the next chunk resolves it
        return out
    }

    private fun applyStyle(sb: SpannableStringBuilder, start: Int, end: Int, forceFg: Int?) {
        val flags = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        var color = fg ?: forceFg
        if (dim) color = ((color ?: defaultFg) and 0x00FFFFFF) or 0x99000000.toInt()
        if (color != null) sb.setSpan(ForegroundColorSpan(color), start, end, flags)
        bg?.let { sb.setSpan(BackgroundColorSpan(it), start, end, flags) }
        if (bold && italic) sb.setSpan(StyleSpan(Typeface.BOLD_ITALIC), start, end, flags)
        else if (bold) sb.setSpan(StyleSpan(Typeface.BOLD), start, end, flags)
        else if (italic) sb.setSpan(StyleSpan(Typeface.ITALIC), start, end, flags)
        if (underline) sb.setSpan(UnderlineSpan(), start, end, flags)
    }

    private fun applySgr(params: String) {
        val p = if (params.isEmpty()) listOf(0) else params.split(';').map { it.toIntOrNull() ?: 0 }
        var k = 0
        while (k < p.size) {
            when (val n = p[k]) {
                0 -> { fg = null; bg = null; bold = false; italic = false; underline = false; dim = false }
                1 -> bold = true
                2 -> dim = true
                3 -> italic = true
                4 -> underline = true
                22 -> { bold = false; dim = false }
                23 -> italic = false
                24 -> underline = false
                in 30..37 -> fg = BASIC[n - 30]
                39 -> fg = null
                in 40..47 -> bg = BASIC[n - 40] and 0x00FFFFFF or 0x55000000
                49 -> bg = null
                in 90..97 -> fg = BRIGHT[n - 90]
                in 100..107 -> bg = BRIGHT[n - 100] and 0x00FFFFFF or 0x55000000
                38, 48 -> {
                    var color: Int? = null
                    if (k + 2 < p.size && p[k + 1] == 5) {
                        color = xterm(p[k + 2]); k += 2
                    } else if (k + 4 < p.size && p[k + 1] == 2) {
                        color = 0xFF000000.toInt() or (p[k + 2].coerceIn(0, 255) shl 16) or
                            (p[k + 3].coerceIn(0, 255) shl 8) or p[k + 4].coerceIn(0, 255)
                        k += 4
                    }
                    if (n == 38) fg = color else bg = color
                }
            }
            k++
        }
    }

    companion object {
        // black, red, green, yellow, blue, magenta, cyan, white mapped to the PyRun palette
        val BASIC = intArrayOf(
            0xFF7E5F98.toInt(), 0xFFFF2E88.toInt(), 0xFFC8FF2E.toInt(), 0xFFFFE45C.toInt(),
            0xFFA970FF.toInt(), 0xFFFF8CC0.toInt(), 0xFF4DFFB8.toInt(), 0xFFF6F1E7.toInt()
        )
        val BRIGHT = intArrayOf(
            0xFFBFA6E8.toInt(), 0xFFFF5CA3.toInt(), 0xFFDBFF6B.toInt(), 0xFFFFEE8F.toInt(),
            0xFFC49BFF.toInt(), 0xFFFFB3D9.toInt(), 0xFF8CFFD2.toInt(), 0xFFFFFFFF.toInt()
        )

        fun xterm(n: Int): Int {
            if (n < 8) return BASIC[n]
            if (n < 16) return BRIGHT[n - 8]
            if (n < 232) {
                val i = n - 16
                val steps = intArrayOf(0, 95, 135, 175, 215, 255)
                val r = steps[i / 36]; val g = steps[(i / 6) % 6]; val b = steps[i % 6]
                return 0xFF000000.toInt() or (r shl 16) or (g shl 8) or b
            }
            val v = 8 + (n - 232) * 10
            return 0xFF000000.toInt() or (v shl 16) or (v shl 8) or v
        }
    }
}
