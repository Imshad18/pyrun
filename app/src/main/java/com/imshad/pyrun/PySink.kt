package com.imshad.pyrun

/** Called from Python threads (see pyrun_core.py). Implementations must hop to the UI thread. */
interface PySink {
    fun onOutput(text: String, isErr: Boolean)
    fun onInputRequest(prompt: String)
    fun onImage(path: String)
}
