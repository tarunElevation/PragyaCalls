package com.pragya.calls

import android.telecom.Call
import androidx.compose.runtime.mutableStateOf

object CallState {
    var call = mutableStateOf<Call?>(null)
    var state = mutableStateOf(Call.STATE_DISCONNECTED)
    var onUiNeeded: (() -> Unit)? = null
}
