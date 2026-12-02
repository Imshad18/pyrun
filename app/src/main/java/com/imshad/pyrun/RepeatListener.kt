package com.imshad.pyrun

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View

/** Fires [action] on press and keeps repeating while held (for arrow keys). */
class RepeatListener(private val action: () -> Unit) : View.OnTouchListener {
    private val handler = Handler(Looper.getMainLooper())
    private var view: View? = null
    private val repeater = object : Runnable {
        override fun run() {
            action()
            handler.postDelayed(this, 45)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(v: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                view = v
                v.isPressed = true
                action()
                handler.postDelayed(repeater, 380)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(repeater)
                v.isPressed = false
                view = null
                return true
            }
        }
        return false
    }
}
