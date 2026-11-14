package com.pragya.calls

import android.telecom.Call
import androidx.compose.runtime.mutableStateOf

object CallState {
    val call = mutableStateOf<Call?>(null)
    val state = mutableStateOf(Call.STATE_NEW)
    val muted = mutableStateOf(false)
    val speaker = mutableStateOf(false)
}
