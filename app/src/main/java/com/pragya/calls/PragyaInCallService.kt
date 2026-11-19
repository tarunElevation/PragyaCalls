package com.pragya.calls

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService

class PragyaInCallService : InCallService() {

    companion object {
        var instance: PragyaInCallService? = null
    }

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            if (CallState.call.value === call) CallState.state.value = state
            if (state == Call.STATE_ACTIVE && !CallState.recording.value &&
                getSharedPreferences("pragya_settings", 0).getBoolean("auto_record", false)) {
                toggleRecord(this@PragyaInCallService)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        if (audioState == null) return
        CallState.muted.value = audioState.isMuted
        CallState.speaker.value = audioState.route == CallAudioState.ROUTE_SPEAKER
    }

    override fun onCallAdded(call: Call) {
        call.registerCallback(callback)
        CallState.calls.value = CallState.calls.value + call
        CallState.call.value = call
        CallState.state.value = call.state
        callAudioState?.let {
            CallState.muted.value = it.isMuted
            CallState.speaker.value = it.route == CallAudioState.ROUTE_SPEAKER
        }
        val i = Intent(this, CallActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        startActivity(i)
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(callback)
        stopRecording()
        val rest = CallState.calls.value - call
        CallState.calls.value = rest
        if (CallState.call.value === call && rest.isNotEmpty()) {
            CallState.call.value = rest.last()
            CallState.state.value = rest.last().state
            return
        }
        if (CallState.call.value === call) {
            CallState.call.value = null
            CallState.state.value = Call.STATE_DISCONNECTED
        }
    }
}
