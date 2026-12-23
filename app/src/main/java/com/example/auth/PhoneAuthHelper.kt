package com.example.auth

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit
import android.content.Context

/**
 * Formats a raw phone string into E.164 (`+<digits>`) for Firebase Phone Auth.
 * Returns null if the resulting number is invalid.
 */
fun normalizeToE164(countryCode: String, localNumber: String): String? {
    val ccDigits = countryCode.filter { it.isDigit() }
    val numDigits = localNumber.filter { it.isDigit() }
    if (ccDigits.isEmpty() || numDigits.isEmpty()) return null
    val combined = "+$ccDigits$numDigits"
    val totalDigits = ccDigits.length + numDigits.length
    return if (totalDigits in 7..15) combined else null
}

fun sendPhoneOtp(
    context: Context,
    phoneNumberE164: String,
    resendToken: PhoneAuthProvider.ForceResendingToken?,
    scope: CoroutineScope,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    onAutoVerified: () -> Unit,
    onError: (String) -> Unit,
) {
    val activity = context.findActivity() ?: run {
        onError("Unable to start phone verification without an Activity context.")
        return
    }

    if (!phoneNumberE164.matches(Regex("^\\+[1-9][0-9]{6,14}$"))) {
        onError("Enter a valid mobile number with country code (e.g., +91 9876543210).")
        return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            scope.launch {
                try {
                    Firebase.auth.signInWithCredential(credential).await()
                    onAutoVerified()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("PhoneAuth", "Auto-verification sign-in failed", e)
                    onError(friendlyPhoneAuthError(e))
                }
            }
        }

        override fun onVerificationFailed(exception: FirebaseException) {
            Log.e("PhoneAuth", "Phone verification failed: ${exception.message}", exception)
            onError(friendlyPhoneAuthError(exception))
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken,
        ) {
            onCodeSent(verificationId, token)
        }
    }

    val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(phoneNumberE164)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)

    if (resendToken != null) {
        builder.setForceResendingToken(resendToken)
    }

    try {
        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    } catch (e: Exception) {
        Log.e("PhoneAuth", "Failed to initiate phone verification", e)
        onError(friendlyPhoneAuthError(e))
    }
}

fun verifyPhoneOtp(
    verificationId: String,
    smsCode: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    val cleanCode = smsCode.filter { it.isDigit() }
    if (cleanCode.length != 6) {
        onError("Enter the 6-digit OTP code sent to your mobile number.")
        return
    }
    scope.launch {
        try {
            val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
            Firebase.auth.signInWithCredential(credential).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("PhoneAuth", "OTP verification failed", e)
            onError(friendlyPhoneAuthError(e))
        }
    }
}

private fun friendlyPhoneAuthError(error: Exception): String {
    val code = (error as? FirebaseAuthException)?.errorCode
    val rawMessage = error.message.orEmpty()
    if (rawMessage.contains("region enabled", ignoreCase = true) ||
        rawMessage.contains("17006")
    ) {
        return "SMS is not enabled for this country yet. In Firebase Console, go to Authentication → Settings → SMS region policy and allow this country code (or add a test number under Sign-in method → Phone)."
    }
    return when (code) {
        "ERROR_OPERATION_NOT_ALLOWED" ->
            "Phone OTP login isn't enabled yet in Firebase Console. Enable Phone under Authentication → Sign-in method."
        "ERROR_INVALID_PHONE_NUMBER" ->
            "Invalid mobile number. Include your country code (e.g., +91 9876543210)."
        "ERROR_INVALID_VERIFICATION_CODE" ->
            "Incorrect OTP code. Please check the SMS and try again."
        "ERROR_SESSION_EXPIRED" ->
            "This OTP has expired. Tap Resend OTP to get a new code."
        "ERROR_TOO_MANY_REQUESTS", "ERROR_QUOTA_EXCEEDED" ->
            "Too many OTP attempts right now. Please wait a bit and try again."
        "ERROR_CAPTCHA_CHECK_FAILED" ->
            "Device verification failed. Confirm Phone Auth & app SHA-1/SHA-256 are enabled in Firebase Console."
        else -> when {
            error is FirebaseAuthInvalidCredentialsException ->
                "Invalid phone number or verification code."
            rawMessage.contains("BILLING_NOT_ENABLED", ignoreCase = true) ->
                "Live SMS delivery requires Blaze billing on your Firebase project. For free testing, add test phone numbers under Authentication → Sign-in method → Phone."
            rawMessage.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                "Phone OTP isn't active on the Firebase project yet. Enable Phone Auth under Authentication → Sign-in method."
            rawMessage.contains("MISSING_CLIENT_IDENTIFIER", ignoreCase = true) ->
                "App verification is not ready. Ensure SHA-1/SHA-256 and Play Integrity/reCAPTCHA are enabled in Firebase Console."
            rawMessage.contains("CANNOT_BIND_TO_SERVICE", ignoreCase = true) ->
                "Google Play Store service could not verify this device. Update Google Play Store or use a Firebase test phone number."
            !error.localizedMessage.isNullOrBlank() -> error.localizedMessage!!
            else -> "Could not complete phone verification. Please try again."
        }
    }
}
