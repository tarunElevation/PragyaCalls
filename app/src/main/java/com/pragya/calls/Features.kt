package com.pragya.calls

import androidx.compose.runtime.mutableStateOf

object AutoRedial {
    val on = mutableStateOf(false)
    var tries = 0
}
