package com.imshad.pyrun

import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.text.style.StyleSpan
import android.widget.TextView
import androidx.core.widget.NestedScrollView

/** Console output view: batches writes from Python threads and renders ANSI. */
class Console(private val text: TextView, private val scroll: NestedScrollView) {
    private val main = Handler(Looper.getMainLooper())
    private val ansiOut = Ansi(COLOR_TEXT)
    private val ansiErr = Ansi(COLOR_ERR)
    private val pending = ArrayList<Pair<String, Boolean>>()
    private var scheduled = false
    private val buffer: Editable

    init {
        text.setText("", TextView.BufferType.EDITABLE)
        buffer = text.editableText
    }

    /** Thread-safe. */
    fun write(s: String, isErr: Boolean) {
        synchronized(pending) {
            val last = pending.lastOrNull()
            if (last != null && last.second == isErr) pending[pending.size - 1] = Pair(last.first + s, isErr)
            else pending.add(Pair(s, isErr))
            if (!scheduled) {
                scheduled = true
                main.postDelayed(::drain, 33)
            }
        }
    }

    /** Must be called on main thread: flush anything queued right now. */
    fun drain() {
        val items = synchronized(pending) {
            scheduled = false
            pending.toList().also { pending.clear() }
        }
        if (items.isEmpty()) return
        val stick = atBottom()
        for ((s, err) in items) {
            val parser = if (err) ansiErr else ansiOut
            for (piece in parser.feed(s, if (err) COLOR_ERR else null)) {
                when (piece) {
                    is Ansi.Piece.Text -> buffer.append(piece.text)
                    is Ansi.Piece.CarriageReturn -> {
                        val ls = buffer.lastIndexOf('\n') + 1
                        if (ls < buffer.length) buffer.delete(ls, buffer.length)
                    }
                    is Ansi.Piece.Clear -> buffer.clear()
                }
            }
        }
        trim()
        if (stick) scrollToEnd()
    }

    private fun Editable.lastIndexOf(c: Char): Int {
        for (i in length - 1 downTo 0) if (this[i] == c) return i
        return -1
    }

    private fun trim() {
        if (buffer.length > MAX_CHARS) {
            var cut = buffer.length - KEEP_CHARS
            val nl = buffer.indexOf('\n', cut)
            if (nl in cut until cut + 2000) cut = nl + 1
            buffer.delete(0, cut)
        }
    }

    private fun Editable.indexOf(c: Char, from: Int): Int {
        for (i in from until length) if (this[i] == c) return i
        return -1
    }

    fun system(msg: String, color: Int, bold: Boolean = false) {
        drain()
        val sb = SpannableStringBuilder()
        if (buffer.isNotEmpty() && buffer[buffer.length - 1] != '\n') sb.append('\n')
        val start = sb.length
        sb.append(msg).append('\n')
        sb.setSpan(ForegroundColorSpan(color), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (bold) sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        buffer.append(sb)
        scrollToEnd()
    }

    fun echo(line: String) {
        drain()
        val sb = SpannableStringBuilder(line).append('\n')
        sb.setSpan(ForegroundColorSpan(COLOR_ECHO), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(StyleSpan(Typeface.BOLD), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        buffer.append(sb)
        scrollToEnd()
    }

    fun image(path: String) {
        drain()
        val bmp = BitmapFactory.decodeFile(path) ?: return
        val maxW = (text.width - text.paddingLeft - text.paddingRight).coerceAtLeast(200)
        val scale = minOf(1f, maxW.toFloat() / bmp.width)
        val d = BitmapDrawable(text.resources, bmp)
        d.setBounds(0, 0, (bmp.width * scale).toInt(), (bmp.height * scale).toInt())
        val sb = SpannableStringBuilder()
        if (buffer.isNotEmpty() && buffer[buffer.length - 1] != '\n') sb.append('\n')
        val s = sb.length
        sb.append("￼")
        sb.setSpan(ImageSpan(d), s, s + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append('\n')
        buffer.append(sb)
        scroll.postDelayed({ scrollToEnd() }, 50)
    }

    fun clear() {
        synchronized(pending) { pending.clear() }
        ansiOut.reset(); ansiErr.reset()
        buffer.clear()
    }

    fun plainText(): String = buffer.toString()

    private fun atBottom(): Boolean {
        val child = scroll.getChildAt(0) ?: return true
        return child.bottom - (scroll.height + scroll.scrollY) < 120
    }

    fun scrollToEnd() {
        scroll.post { scroll.fullScroll(NestedScrollView.FOCUS_DOWN) }
    }

    companion object {
        const val COLOR_TEXT = 0xFFF6F1E7.toInt()
        const val COLOR_ERR = 0xFFFF2E88.toInt()
        const val COLOR_ECHO = 0xFFC8FF2E.toInt()
        const val COLOR_SYS = 0xFF7E5F98.toInt()
        const val COLOR_OK = 0xFFC8FF2E.toInt()
        const val COLOR_VIOLET = 0xFFA970FF.toInt()
        private const val MAX_CHARS = 400_000
        private const val KEEP_CHARS = 250_000
    }
}
