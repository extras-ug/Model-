package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.auth.AuthManager
import com.example.auth.PhoneLoginHelper
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class PhoneAuthStep {
    ENTER_PHONE,
    VERIFY_CODE
}

@Composable
fun AuthScreen(
    onPhoneSubmitted: (String) -> Unit = {},
    onContinueAsGuest: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(PhoneAuthStep.ENTER_PHONE) }
    var phoneInput by remember { mutableStateOf(PhoneLoginHelper.getLastPhone(context)) }
    var otpInput by remember { mutableStateOf("") }
    var activeE164 by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var resendCountdown by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val isPhoneValid = remember(phoneInput) { PhoneLoginHelper.isValidLoginPhone(phoneInput) }
    val previewE164 = remember(phoneInput) { PhoneLoginHelper.toE164Phone(phoneInput) }
    val previewId = remember(phoneInput) { PhoneLoginHelper.normalizePhoneAsAccountId(phoneInput) }
    val isVipNumber = remember(phoneInput) { PhoneLoginHelper.isVipPhoneNumber(phoneInput) }

    LaunchedEffect(Unit) {
        AuthManager.attemptAutoSignIn(context)
    }

    LaunchedEffect(step, resendCountdown) {
        if (step == PhoneAuthStep.VERIFY_CODE && resendCountdown > 0) {
            delay(1_000L)
            resendCountdown -= 1
        }
    }

    fun requestSmsCode(targetE164: String, token: PhoneAuthProvider.ForceResendingToken? = null) {
        isLoading = true
        errorMessage = null
        infoMessage = null
        PhoneLoginHelper.savePendingPhone(context, phoneInput.trim())
        AuthManager.sendPhoneVerificationCode(
            context = context,
            e164Phone = targetE164,
            resendToken = token,
            onCodeSent = { newVerificationId, newToken ->
                verificationId = newVerificationId
                resendToken = newToken
                activeE164 = targetE164
                otpInput = ""
                resendCountdown = 60
                step = PhoneAuthStep.VERIFY_CODE
                infoMessage = "Verification code sent by SMS to ${PhoneLoginHelper.maskPhoneForDisplay(targetE164)}."
                isLoading = false
            },
            onAutoVerified = { credential ->
                scope.launch {
                    val res = AuthManager.verifyPhoneCredential(context, credential, targetE164)
                    res.onSuccess {
                        onPhoneSubmitted(targetE164)
                    }.onFailure { err ->
                        errorMessage = err.localizedMessage ?: "Phone verification failed."
                    }
                    isLoading = false
                }
            },
            onFailed = { message ->
                errorMessage = message
                isLoading = false
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianBlack, Color(0xFF0E1426), ObsidianBlack)
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 390.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(NeonCyan, PulseCoral, ElectricViolet)))
                    .border(2.5.dp, Color.White.copy(alpha = 0.75f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (step == PhoneAuthStep.ENTER_PHONE) Icons.Rounded.PlayArrow else Icons.Rounded.Sms,
                    contentDescription = "Elijah logo",
                    tint = Color.White,
                    modifier = Modifier.size(46.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (step == PhoneAuthStep.ENTER_PHONE) "Elijah" else "Verify Your Number",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (step == PhoneAuthStep.ENTER_PHONE) {
                        "Enter your phone number to receive a 6-digit SMS code proving you own the number"
                    } else {
                        "Enter the 6-digit code sent to ${activeE164.ifBlank { previewE164 }}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray,
                    textAlign = TextAlign.Center
                )
            }

            if (step == PhoneAuthStep.ENTER_PHONE) {
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = {
                        if (it.length <= 24) {
                            phoneInput = it
                            errorMessage = null
                            infoMessage = null
                        }
                    },
                    label = { Text("Phone number") },
                    placeholder = { Text("0732884316 or +256732884316", color = MistGray) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Phone,
                            contentDescription = null,
                            tint = if (isPhoneValid) SuccessMint else MistGray
                        )
                    },
                    trailingIcon = {
                        if (isPhoneValid) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Valid phone number",
                                tint = SuccessMint
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianElevated,
                        unfocusedContainerColor = ObsidianElevated,
                        focusedBorderColor = SuccessMint,
                        unfocusedBorderColor = ObsidianOutline,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_phone_input")
                )

                if (isPhoneValid) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isVipNumber) WarningAmber.copy(alpha = 0.14f) else SuccessMint.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (isVipNumber) WarningAmber.copy(alpha = 0.55f) else SuccessMint.copy(alpha = 0.45f),
                                RoundedCornerShape(12.dp)
                            )
                            .testTag("login_id_preview_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isVipNumber) Icons.Rounded.VerifiedUser else Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isVipNumber) WarningAmber else SuccessMint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "SMS Code Destination: $previewE164",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = if (isVipNumber) {
                                    "VIP UGX account linked to 0732884316 • Verify by SMS to unlock"
                                } else {
                                    "Elijah ID: $previewId"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isVipNumber) WarningAmber else MistGray
                            )
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = otpInput,
                    onValueChange = { raw ->
                        val digitsOnly = raw.filter { it.isDigit() }.take(6)
                        otpInput = digitsOnly
                        errorMessage = null
                    },
                    label = { Text("6-digit verification code") },
                    placeholder = { Text("123456", color = MistGray) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = if (otpInput.length == 6) SuccessMint else NeonCyan
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        letterSpacing = 6.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianElevated,
                        unfocusedContainerColor = ObsidianElevated,
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = ObsidianOutline,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_otp_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            if (!isLoading) {
                                step = PhoneAuthStep.ENTER_PHONE
                                otpInput = ""
                                errorMessage = null
                                infoMessage = null
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier.testTag("change_phone_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = MistGray,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Change number", color = MistGray, style = MaterialTheme.typography.labelMedium)
                    }

                    TextButton(
                        onClick = {
                            if (!isLoading && resendCountdown == 0 && activeE164.isNotBlank()) {
                                requestSmsCode(activeE164, resendToken)
                            }
                        },
                        enabled = !isLoading && resendCountdown == 0,
                        modifier = Modifier.testTag("resend_otp_button")
                    ) {
                        Text(
                            text = if (resendCountdown > 0) "Resend in ${resendCountdown}s" else "Resend code",
                            color = if (resendCountdown > 0) MistGray else NeonCyan,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (!infoMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NeonCyan.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = infoMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PulseCoral.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PulseCoral, RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = PulseCoral,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (step == PhoneAuthStep.ENTER_PHONE) {
                Button(
                    onClick = {
                        if (isLoading) return@Button
                        val clean = phoneInput.trim()
                        if (!PhoneLoginHelper.isValidLoginPhone(clean)) {
                            errorMessage = "Please enter a valid phone number (6 to 15 digits) to receive your verification code."
                            return@Button
                        }
                        val e164 = PhoneLoginHelper.toE164Phone(clean)
                        if (!PhoneLoginHelper.isValidE164Phone(e164)) {
                            errorMessage = "Include a valid country code (for example +256732884316)."
                            return@Button
                        }
                        requestSmsCode(e164)
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SuccessMint,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("send_otp_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.Black,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Sending SMS code…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Send Verification Code",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Button(
                    onClick = {
                        if (isLoading) return@Button
                        val vId = verificationId
                        if (vId.isNullOrBlank()) {
                            errorMessage = "No active verification session. Tap Resend code."
                            return@Button
                        }
                        if (otpInput.length != 6) {
                            errorMessage = "Enter the full 6-digit verification code from your SMS."
                            return@Button
                        }
                        isLoading = true
                        errorMessage = null
                        scope.launch {
                            val res = AuthManager.verifyPhoneCode(
                                context = context,
                                verificationId = vId,
                                smsCode = otpInput,
                                expectedE164Phone = activeE164.ifBlank { previewE164 }
                            )
                            res.onSuccess { user ->
                                val confirmed = user.phoneNumber?.takeIf { it.isNotBlank() } ?: activeE164
                                onPhoneSubmitted(confirmed)
                            }.onFailure { err ->
                                errorMessage = err.localizedMessage ?: "Invalid verification code. Please try again."
                            }
                            isLoading = false
                        }
                    },
                    enabled = !isLoading && otpInput.length == 6,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("verify_otp_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.Black,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Verifying code…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Verify Code & Sign In",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = ObsidianOutline)
                Text("OR", style = MaterialTheme.typography.labelSmall, color = MistGray)
                HorizontalDivider(modifier = Modifier.weight(1f), color = ObsidianOutline)
            }

            OutlinedButton(
                onClick = {
                    if (isLoading) return@OutlinedButton
                    val clean = phoneInput.trim()
                    if (PhoneLoginHelper.isValidLoginPhone(clean)) {
                        PhoneLoginHelper.savePendingPhone(context, clean)
                        onPhoneSubmitted(clean)
                    }
                    errorMessage = null
                    infoMessage = null
                    isLoading = true
                    scope.launch {
                        val res = AuthManager.signInWithGoogle(context)
                        res.onFailure { err ->
                            if (err !is GetCredentialCancellationException) {
                                errorMessage = err.localizedMessage ?: "Sign in failed. Please try again."
                            }
                        }
                        isLoading = false
                    }
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("google_sign_in_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Continue with Google",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            }

            TextButton(
                onClick = {
                    val clean = phoneInput.trim()
                    if (PhoneLoginHelper.isValidLoginPhone(clean)) {
                        PhoneLoginHelper.savePendingPhone(context, clean)
                    }
                    onContinueAsGuest(clean)
                },
                enabled = !isLoading,
                modifier = Modifier.testTag("continue_as_guest_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonOutline,
                    contentDescription = null,
                    tint = MistGray,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Continue as Guest",
                    style = MaterialTheme.typography.labelLarge,
                    color = MistGray
                )
            }

            Text(
                text = "Your SMS verification code confirms you own your phone number. Live SMS delivery uses Firebase Phone Auth.",
                style = MaterialTheme.typography.labelSmall,
                color = MistGray,
                textAlign = TextAlign.Center
            )
        }
    }
}
