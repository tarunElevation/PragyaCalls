package com.pragya.calls

import android.app.Activity
import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import java.util.concurrent.TimeUnit

object PhoneVerification {
    fun e164(number: String): String? {
        val raw = number.trim()
        val digits = raw.filter { it.isDigit() }
        return when {
            raw.startsWith("+") && digits.length in 8..15 -> "+$digits"
            digits.length == 10 -> "+91$digits"
            digits.length == 12 && digits.startsWith("91") -> "+$digits"
            else -> null
        }
    }

    fun start(
        activity: Activity,
        number: String,
        onCodeSent: (String) -> Unit,
        onVerified: () -> Unit,
        onError: (String) -> Unit
    ) {
        val phone = e164(number)
        if (phone == null) {
            onError("Enter a valid phone number with country code.")
            return
        }
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                complete(activity.applicationContext, credential, number, onVerified, onError)
            }
            override fun onVerificationFailed(e: com.google.firebase.FirebaseException) {
                onError(e.localizedMessage ?: "Phone verification failed.")
            }
            override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
                onCodeSent(id)
            }
        }
        try {
            val options = PhoneAuthOptions.newBuilder(FirebaseAuth.getInstance())
                .setPhoneNumber(phone)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(callbacks)
                .build()
            PhoneAuthProvider.verifyPhoneNumber(options)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Could not start phone verification.")
        }
    }

    fun verify(
        context: Context,
        verificationId: String,
        code: String,
        number: String,
        onVerified: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (code.length != 6 || !code.all { it.isDigit() }) {
            onError("Enter the 6-digit verification code.")
            return
        }
        val credential = PhoneAuthProvider.getCredential(verificationId, code)
        complete(context, credential, number, onVerified, onError)
    }

    private fun complete(
        context: Context,
        credential: PhoneAuthCredential,
        number: String,
        onVerified: () -> Unit,
        onError: (String) -> Unit
    ) {
        val auth = FirebaseAuth.getInstance()
        val user = auth.currentUser
        val task = if (user != null) user.linkWithCredential(credential)
                   else auth.signInWithCredential(credential)
        task.addOnSuccessListener {
            MyPhoto.markVerified(context, number)
            onVerified()
        }.addOnFailureListener { error ->
            onError(error.localizedMessage ?: "Could not link phone to this account. Existing account data was not switched.")
        }
    }
}
