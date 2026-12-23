package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.auth.normalizeToE164
import com.example.auth.sendPhoneOtp
import com.example.auth.verifyPhoneOtp
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PhoneOtpSheet(
    onDismiss: () -> Unit,
    onAuthSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val presetCodes = remember { listOf("+91", "+1", "+44", "+971", "+61") }
    var countryCode by remember { mutableStateOf("+91") }
    var localNumber by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var sentToDisplay by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var secondsLeft by remember { mutableIntStateOf(0) }
    var isSending by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(verificationId, secondsLeft) {
        if (verificationId != null && secondsLeft > 0) {
            delay(1000)
            secondsLeft -= 1
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (verificationId == null) Icons.Outlined.PhoneAndroid else Icons.Outlined.Sms,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp),
                )
                Column {
                    Text(
                        text = if (verificationId == null) "Sign in with Mobile OTP" else "Enter Verification Code",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (verificationId == null) {
                            "We'll send a 6-digit SMS code via Firebase Auth."
                        } else {
                            "Code sent to $sentToDisplay"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (verificationId == null) {
                Text("Country code", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    presetCodes.forEach { code ->
                        FilterChip(
                            selected = countryCode == code,
                            onClick = { countryCode = code; errorMessage = null },
                            label = { Text(code) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = countryCode,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '+' }.take(5)
                            countryCode = if (cleaned.startsWith("+")) cleaned else "+$cleaned"
                            errorMessage = null
                        },
                        label = { Text("Code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.width(88.dp),
                    )
                    OutlinedTextField(
                        value = localNumber,
                        onValueChange = {
                            localNumber = it.filter { ch -> ch.isDigit() || ch == ' ' }.take(15)
                            errorMessage = null
                        },
                        label = { Text("Mobile number") },
                        placeholder = { Text("98765 43210") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("otp_phone_input"),
                    )
                }

                AnimatedVisibility(visible = errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Button(
                    onClick = {
                        val e164 = normalizeToE164(countryCode, localNumber)
                        if (e164 == null) {
                            errorMessage = "Enter a valid mobile number with country code."
                            return@Button
                        }
                        errorMessage = null
                        isSending = true
                        sendPhoneOtp(
                            context = context,
                            phoneNumberE164 = e164,
                            resendToken = null,
                            scope = scope,
                            onCodeSent = { id, token ->
                                isSending = false
                                verificationId = id
                                resendToken = token
                                sentToDisplay = e164
                                secondsLeft = 60
                            },
                            onAutoVerified = {
                                isSending = false
                                onAuthSuccess()
                            },
                            onError = { msg ->
                                isSending = false
                                errorMessage = msg
                            },
                        )
                    },
                    enabled = !isSending && localNumber.any { it.isDigit() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("send_otp_button"),
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Sending OTP…")
                    } else {
                        Text("Send OTP")
                    }
                }
            } else {
                OutlinedTextField(
                    value = otpCode,
                    onValueChange = {
                        otpCode = it.filter { ch -> ch.isDigit() }.take(6)
                        errorMessage = null
                    },
                    label = { Text("6-digit OTP code") },
                    placeholder = { Text("••••••") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("otp_code_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            verificationId = null
                            otpCode = ""
                            errorMessage = null
                        },
                        enabled = !isVerifying && !isSending,
                    ) {
                        Text("Change number")
                    }
                    TextButton(
                        onClick = {
                            errorMessage = null
                            isSending = true
                            sendPhoneOtp(
                                context = context,
                                phoneNumberE164 = sentToDisplay,
                                resendToken = resendToken,
                                scope = scope,
                                onCodeSent = { id, token ->
                                    isSending = false
                                    verificationId = id
                                    resendToken = token
                                    secondsLeft = 60
                                },
                                onAutoVerified = {
                                    isSending = false
                                    onAuthSuccess()
                                },
                                onError = { msg ->
                                    isSending = false
                                    errorMessage = msg
                                },
                            )
                        },
                        enabled = secondsLeft == 0 && !isSending && !isVerifying,
                    ) {
                        Text(
                            if (secondsLeft > 0) "Resend in ${secondsLeft}s" else "Resend OTP",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                AnimatedVisibility(visible = errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Button(
                    onClick = {
                        val id = verificationId ?: return@Button
                        errorMessage = null
                        isVerifying = true
                        verifyPhoneOtp(
                            verificationId = id,
                            smsCode = otpCode,
                            scope = scope,
                            onSuccess = {
                                isVerifying = false
                                onAuthSuccess()
                            },
                            onError = { msg ->
                                isVerifying = false
                                errorMessage = msg
                            },
                        )
                    },
                    enabled = !isVerifying && otpCode.length == 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("verify_otp_button"),
                ) {
                    if (isVerifying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Verifying…")
                    } else {
                        Text("Verify & Sign In")
                    }
                }
            }
        }
    }
}
