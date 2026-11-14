package com.pragya.calls

import android.content.Intent
import android.telecom.Call
import android.telecom.InCallService

class PragyaInCallService : InCallService() {

    companion object {
        var instance: PragyaInCallService? = null
    }

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            CallState.state.value = state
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

    override fun onCallAdded(call: Call) {
        call.registerCallback(callback)
        CallState.call.value = call
        CallState.state.value = call.state
        val i = Intent(this, CallActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        startActivity(i)
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(callback)
        CallState.call.value = null
        CallState.state.value = Call.STATE_DISCONNECTED
    }
}
