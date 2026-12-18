package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.auth.AuthManager
import com.example.auth.CloudflareAuthClient
import com.example.auth.CloudflareSession
import com.example.auth.PhoneLoginHelper
import com.example.data.model.CountryCurrency
import com.example.data.model.CountryCurrencyHelper
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class PhoneAuthStep {
    ENTER_PHONE,
    VERIFY_CODE
}

private enum class AuthMethodTab {
    PHONE,
    EMAIL
}

@Composable
fun AuthScreen(
    resumeVerificationTrigger: Int = 0,
    restoredPendingE164: String = "",
    onVerificationInProgressChanged: (inProgress: Boolean, e164Phone: String) -> Unit = { _, _ -> },
    onPhoneSubmitted: (String) -> Unit = {},
    onCountryCurrencySelected: (CountryCurrency) -> Unit = {},
    onCloudflareAuthenticated: (CloudflareSession) -> Unit = {},
    onContinueAsGuest: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var authMethodName by rememberSaveable { mutableStateOf(AuthMethodTab.PHONE.name) }
    val authMethod = remember(authMethodName) {
        runCatching { AuthMethodTab.valueOf(authMethodName) }.getOrDefault(AuthMethodTab.PHONE)
    }
    var stepName by rememberSaveable { mutableStateOf(PhoneAuthStep.ENTER_PHONE.name) }
    val step = remember(stepName) {
        runCatching { PhoneAuthStep.valueOf(stepName) }.getOrDefault(PhoneAuthStep.ENTER_PHONE)
    }
    var phoneInput by rememberSaveable { mutableStateOf(PhoneLoginHelper.getLastPhone(context)) }
    var emailInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var displayNameInput by rememberSaveable { mutableStateOf("") }
    var isRegisterMode by rememberSaveable { mutableStateOf(false) }
    var selectedCountryIso by rememberSaveable {
        val savedIso = PhoneLoginHelper.getSavedCountryIso(context)
        val initial = CountryCurrencyHelper.findByIso(savedIso)
            ?: CountryCurrencyHelper.detectDeviceCountry(context)
        mutableStateOf(initial.isoCode)
    }
    val selectedCountry = remember(selectedCountryIso) {
        CountryCurrencyHelper.findByIso(selectedCountryIso) ?: CountryCurrencyHelper.defaultUganda
    }
    var showCountryPicker by remember { mutableStateOf(false) }
    var otpInput by rememberSaveable { mutableStateOf("") }
    var activeE164 by rememberSaveable { mutableStateOf("") }
    var challengeToken by rememberSaveable { mutableStateOf<String?>(null) }
    var resendCountdown by rememberSaveable { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var infoMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var verifiedSimPhone by rememberSaveable { mutableStateOf<String?>(null) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var smsUnavailableNeedsGoogle by rememberSaveable { mutableStateOf(false) }
    var verificationInProgress by rememberSaveable {
        mutableStateOf(PhoneLoginHelper.isVerificationInProgress(context))
    }

    val resolvedCountry = remember(phoneInput, selectedCountry) {
        if (phoneInput.trim().startsWith("+")) {
            CountryCurrencyHelper.resolveFromPhone(phoneInput, selectedCountry)
        } else {
            selectedCountry
        }
    }
    val defaultDialDigits = remember(resolvedCountry) {
        resolvedCountry.dialCode.filter { it.isDigit() }
    }
    val isPhoneValid = remember(phoneInput) { PhoneLoginHelper.isValidLoginPhone(phoneInput) }
    val previewE164 = remember(phoneInput, defaultDialDigits) {
        PhoneLoginHelper.toE164Phone(phoneInput, defaultDialDigits)
    }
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

    fun persistCountryAndPhone(rawPhone: String) {
        val activeCountry = if (rawPhone.trim().startsWith("+")) {
            CountryCurrencyHelper.resolveFromPhone(rawPhone, selectedCountry)
        } else {
            selectedCountry
        }
        PhoneLoginHelper.saveLoginCountry(context, activeCountry.isoCode, activeCountry.currencyCode)
        onCountryCurrencySelected(activeCountry)
        if (PhoneLoginHelper.isValidLoginPhone(rawPhone)) {
            PhoneLoginHelper.savePendingPhone(context, rawPhone)
            onPhoneSubmitted(rawPhone)
        }
    }

    fun triggerGoogleSignIn() {
        if (isLoading) return
        val clean = phoneInput.trim()
        persistCountryAndPhone(clean)
        errorMessage = null
        infoMessage = null
        smsUnavailableNeedsGoogle = false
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
    }

    fun triggerPnvVerification() {
        if (isLoading) return
        errorMessage = null
        infoMessage = null
        smsUnavailableNeedsGoogle = false
        isLoading = true
        scope.launch {
            AuthManager.verifyWithFirebasePnv(context)
                .onSuccess { verifiedPhone ->
                    phoneInput = verifiedPhone
                    val country = CountryCurrencyHelper.resolveFromPhone(verifiedPhone, selectedCountry)
                    selectedCountryIso = country.isoCode
                    persistCountryAndPhone(verifiedPhone)
                    verifiedSimPhone = verifiedPhone
                    infoMessage = "SIM verified via Firebase PNV: ${PhoneLoginHelper.maskPhoneForDisplay(verifiedPhone)}. Finish sign-in below to unlock your account."
                }
                .onFailure { err ->
                    errorMessage = err.localizedMessage
                        ?: "Instant SIM verification is unavailable on this device. Try SMS verification below."
                }
            isLoading = false
        }
    }

    fun setVerificationState(inProgress: Boolean, e164Phone: String = "") {
        verificationInProgress = inProgress
        PhoneLoginHelper.setVerificationInProgress(context, inProgress, e164Phone)
        onVerificationInProgressChanged(inProgress, e164Phone)
    }

    fun requestSmsCode(targetE164: String) {
        if (isLoading) return
        isLoading = true
        errorMessage = null
        infoMessage = null
        smsUnavailableNeedsGoogle = false
        activeE164 = targetE164
        setVerificationState(true, targetE164)
        persistCountryAndPhone(phoneInput.trim().ifBlank { targetE164 })
        scope.launch {
            CloudflareAuthClient.sendVerificationCode(
                e164Phone = targetE164,
                purpose = "LOGIN"
            ).onSuccess { challenge ->
                challengeToken = challenge.challengeToken
                activeE164 = targetE164
                otpInput = ""
                resendCountdown = 60
                stepName = PhoneAuthStep.VERIFY_CODE.name
                setVerificationState(false)
                infoMessage = "Verification code sent via Cloudflare to ${challenge.maskedPhone}."
            }.onFailure { err ->
                setVerificationState(false)
                errorMessage = err.localizedMessage ?: "Could not send verification code right now."
                smsUnavailableNeedsGoogle = true
            }
            isLoading = false
        }
    }

    fun submitEmailAuth() {
        if (isLoading) return
        errorMessage = null
        infoMessage = null
        smsUnavailableNeedsGoogle = false
        isLoading = true
        scope.launch {
            val result = if (isRegisterMode) {
                CloudflareAuthClient.registerWithEmail(
                    context = context,
                    email = emailInput,
                    password = passwordInput,
                    displayName = displayNameInput,
                    countryIso = selectedCountry.isoCode
                )
            } else {
                CloudflareAuthClient.loginWithEmail(
                    context = context,
                    email = emailInput,
                    password = passwordInput
                )
            }
            result.onSuccess { session ->
                onCloudflareAuthenticated(session)
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Sign in failed. Please check your credentials."
            }
            isLoading = false
        }
    }

    LaunchedEffect(resumeVerificationTrigger) {
        if (resumeVerificationTrigger > 0 &&
            challengeToken.isNullOrBlank() &&
            !isLoading
        ) {
            val target = restoredPendingE164
                .ifBlank { activeE164 }
                .ifBlank { PhoneLoginHelper.getPendingVerifyE164(context) }
            if (target.isNotBlank() && PhoneLoginHelper.isValidE164Phone(target)) {
                setVerificationState(false)
            }
        }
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
            verticalArrangement = Arrangement.spacedBy(13.dp)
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
                    text = if (authMethod == AuthMethodTab.EMAIL) {
                        "Sign in securely with your Cloudflare-backed Elijah account"
                    } else if (step == PhoneAuthStep.ENTER_PHONE) {
                        "Verified by our Cloudflare backend — wallet currency matches your country"
                    } else {
                        "Enter the 6-digit code sent to ${activeE164.ifBlank { previewE164 }}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray,
                    textAlign = TextAlign.Center
                )
            }

            // Auth method selector (Phone OTP vs Email/Password)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianElevated)
                    .border(1.dp, ObsidianOutline, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (authMethod == AuthMethodTab.PHONE) NeonCyan.copy(alpha = 0.2f) else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            authMethodName = AuthMethodTab.PHONE.name
                            errorMessage = null
                            infoMessage = null
                        }
                        .testTag("auth_method_phone_tab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Phone Code",
                            color = if (authMethod == AuthMethodTab.PHONE) NeonCyan else MistGray,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (authMethod == AuthMethodTab.EMAIL) NeonCyan.copy(alpha = 0.2f) else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            authMethodName = AuthMethodTab.EMAIL.name
                            errorMessage = null
                            infoMessage = null
                        }
                        .testTag("auth_method_email_tab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Email & Password",
                            color = if (authMethod == AuthMethodTab.EMAIL) NeonCyan else MistGray,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            if (authMethod == AuthMethodTab.EMAIL) {
                if (isRegisterMode) {
                    OutlinedTextField(
                        value = displayNameInput,
                        onValueChange = { if (it.length <= 60) displayNameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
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
                            .testTag("auth_display_name_input")
                    )
                }
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = {
                        emailInput = it
                        errorMessage = null
                    },
                    label = { Text("Email address") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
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
                        .testTag("auth_email_input")
                )
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = {
                        passwordInput = it
                        errorMessage = null
                    },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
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
                        .testTag("auth_password_input")
                )
                Button(
                    onClick = { submitEmailAuth() },
                    enabled = !isLoading && emailInput.contains("@") && passwordInput.length >= 8,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("auth_email_submit_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.Black,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Text(
                        text = if (isRegisterMode) "Create Account" else "Sign In",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(
                    onClick = {
                        isRegisterMode = !isRegisterMode
                        errorMessage = null
                    },
                    modifier = Modifier.testTag("auth_toggle_register_button")
                ) {
                    Text(
                        text = if (isRegisterMode) "Already have an account? Sign In" else "New here? Create an account",
                        color = NeonCyan
                    )
                }
            } else if (step == PhoneAuthStep.ENTER_PHONE) {
                // Country & Currency Selector
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ObsidianOutline, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showCountryPicker = true }
                        .testTag("login_country_picker_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(text = resolvedCountry.flagEmoji, fontSize = 20.sp)
                            Column {
                                Text(
                                    text = "${resolvedCountry.countryName} (${resolvedCountry.dialCode})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Account currency: ${resolvedCountry.currencyCode} (${resolvedCountry.currencySymbol})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "Choose country",
                            tint = MistGray
                        )
                    }
                }

                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = {
                        if (it.length <= 24) {
                            phoneInput = it
                            if (it.trim().startsWith("+")) {
                                selectedCountryIso = CountryCurrencyHelper.resolveFromPhone(it, selectedCountry).isoCode
                            }
                            errorMessage = null
                            infoMessage = null
                            smsUnavailableNeedsGoogle = false
                        }
                    },
                    label = { Text("Phone number") },
                    placeholder = { Text("0732884216 or ${resolvedCountry.dialCode}…", color = MistGray) },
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
                                    text = "SMS Destination: $previewE164",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = if (isVipNumber) {
                                    "VIP Account • 0732884216 • UGX 500,000,000"
                                } else {
                                    "Elijah ID: $previewId • Currency: ${resolvedCountry.currencyCode}"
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
                        otpInput = raw.filter { it.isDigit() }.take(6)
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
                                stepName = PhoneAuthStep.ENTER_PHONE.name
                                otpInput = ""
                                challengeToken = null
                                setVerificationState(false)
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
                                requestSmsCode(activeE164)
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
                val cardColor = if (smsUnavailableNeedsGoogle) WarningAmber else PulseCoral
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cardColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, cardColor.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = cardColor
                        )
                        if (smsUnavailableNeedsGoogle) {
                            Button(
                                onClick = { triggerGoogleSignIn() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonCyan,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sms_fallback_google_button")
                            ) {
                                Text("Continue with Google instead", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (authMethod == AuthMethodTab.EMAIL) {
                // Email auth actions are rendered inline above
            } else if (step == PhoneAuthStep.ENTER_PHONE) {
                if (!verifiedSimPhone.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SuccessMint.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SuccessMint.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                            .testTag("pnv_verified_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SIM Verified • ${verifiedSimPhone.orEmpty()}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SuccessMint,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Continue with Google to link your cloud account.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGray
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { triggerGoogleSignIn() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SuccessMint,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("pnv_continue_google_button")
                            ) {
                                Text("Continue", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        if (isLoading) return@Button
                        val clean = phoneInput.trim()
                        if (!PhoneLoginHelper.isValidLoginPhone(clean)) {
                            errorMessage = "Please enter a valid phone number (6 to 15 digits) to receive your verification code."
                            return@Button
                        }
                        val e164 = PhoneLoginHelper.toE164Phone(clean, defaultDialDigits)
                        if (!PhoneLoginHelper.isValidE164Phone(e164)) {
                            errorMessage = "Include a valid country code (for example +256732884216)."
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
                        Text("Verifying…", fontWeight = FontWeight.Bold)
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

                OutlinedButton(
                    onClick = { triggerPnvVerification() },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pnv_instant_verify_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Instant SIM Verify (Zero SMS Wait)",
                        style = MaterialTheme.typography.titleSmall,
                        color = NeonCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = "If you use phone sign-in, you may receive an SMS message for verification and standard rates apply.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .testTag("sms_rates_notice")
                )
            } else {
                Button(
                    onClick = {
                        if (isLoading) return@Button
                        val token = challengeToken
                        if (token.isNullOrBlank()) {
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
                            val targetPhone = activeE164.ifBlank { previewE164 }
                            val res = CloudflareAuthClient.verifyCode(
                                context = context,
                                e164Phone = targetPhone,
                                otpCode = otpInput,
                                challengeToken = token,
                                countryIso = selectedCountry.isoCode,
                                persistSession = true
                            )
                            res.onSuccess { session ->
                                val confirmed = session.user.phone.ifBlank { targetPhone }
                                persistCountryAndPhone(confirmed)
                                onCloudflareAuthenticated(session)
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
                onClick = { triggerGoogleSignIn() },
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
                    persistCountryAndPhone(clean)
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
        }
    }

    if (showCountryPicker) {
        AlertDialog(
            onDismissRequest = { showCountryPicker = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            title = { Text("Select Country & Currency", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(CountryCurrencyHelper.supportedCountries, key = { it.isoCode }) { country ->
                        val isSelected = country.isoCode == resolvedCountry.isoCode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) NeonCyan.copy(alpha = 0.16f) else Color.Transparent)
                                .clickable {
                                    selectedCountryIso = country.isoCode
                                    PhoneLoginHelper.saveLoginCountry(context, country.isoCode, country.currencyCode)
                                    onCountryCurrencySelected(country)
                                    showCountryPicker = false
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(country.flagEmoji, fontSize = 18.sp)
                                Column {
                                    Text(
                                        text = country.countryName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        text = "${country.dialCode} • ${country.currencyCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MistGray
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCountryPicker = false }) {
                    Text("Close", color = NeonCyan)
                }
            }
        )
    }
}
