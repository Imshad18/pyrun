package com.imshad.pyrun

import android.app.Application

class PyRunApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PyEngine.start(this)
    }
}
