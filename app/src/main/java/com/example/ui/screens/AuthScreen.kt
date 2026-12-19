package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.auth.AuthManager
import com.example.auth.CloudflareAuthClient
import com.example.auth.CloudflareSession
import com.example.auth.PhoneAlreadyRegisteredException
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
import kotlinx.coroutines.launch

private enum class AuthMethodTab {
    PHONE,
    GOOGLE,
    EMAIL
}

@Composable
fun AuthScreen(
    @Suppress("UNUSED_PARAMETER") resumeVerificationTrigger: Int = 0,
    @Suppress("UNUSED_PARAMETER") restoredPendingE164: String = "",
    @Suppress("UNUSED_PARAMETER") onVerificationInProgressChanged: (inProgress: Boolean, e164Phone: String) -> Unit = { _, _ -> },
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
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var displayNameInput by rememberSaveable { mutableStateOf("") }
    var emailInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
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
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var isDuplicatePhoneError by rememberSaveable { mutableStateOf(false) }
    var savedLoggedPhone by remember { mutableStateOf(PhoneLoginHelper.getLastPhone(context)) }
    var smsChallengeToken by rememberSaveable { mutableStateOf<String?>(null) }
    var smsTargetE164 by rememberSaveable { mutableStateOf("") }
    var smsCodeInput by rememberSaveable { mutableStateOf("") }
    var statusMessage by rememberSaveable { mutableStateOf<String?>(null) }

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
    val previewDisplay = remember(phoneInput, defaultDialDigits) {
        PhoneLoginHelper.formatPhoneDisplay(phoneInput, defaultDialDigits)
    }
    val previewId = remember(previewE164) { PhoneLoginHelper.normalizePhoneAsAccountId(previewE164) }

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

    fun clearSavedLoggedPhone() {
        PhoneLoginHelper.clearAllSavedPhones(context)
        CloudflareAuthClient.clearSession(context)
        savedLoggedPhone = ""
        smsChallengeToken = null
        smsTargetE164 = ""
        smsCodeInput = ""
        isDuplicatePhoneError = false
        errorMessage = null
        statusMessage = "Saved phone removed from this device."
        onPhoneSubmitted("")
    }

    fun submitPhoneNoSms() {
        if (isLoading) return
        val clean = phoneInput.trim()
        errorMessage = null
        statusMessage = null
        isDuplicatePhoneError = false
        smsChallengeToken = null
        smsTargetE164 = ""
        smsCodeInput = ""
        if (!PhoneLoginHelper.isValidLoginPhone(clean)) {
            errorMessage = "Please enter a valid phone number (6 to 15 digits)."
            return
        }
        val e164 = PhoneLoginHelper.toE164Phone(clean, defaultDialDigits)
        if (!PhoneLoginHelper.isValidE164Phone(e164)) {
            errorMessage = "Include a valid country code (for example +256712345678)."
            return
        }
        isLoading = true
        scope.launch {
            CloudflareAuthClient.registerWithPhoneNoSms(
                context = context,
                e164Phone = e164,
                displayName = displayNameInput.trim(),
                countryIso = resolvedCountry.isoCode
            ).onSuccess { session ->
                val confirmed = PhoneLoginHelper.toE164Phone(
                    session.user.phone.ifBlank { e164 },
                    defaultDialDigits
                )
                persistCountryAndPhone(confirmed)
                savedLoggedPhone = confirmed
                onCloudflareAuthenticated(session)
            }.onFailure { err ->
                if (err is PhoneAlreadyRegisteredException) {
                    isDuplicatePhoneError = true
                    smsTargetE164 = e164
                    errorMessage = err.message ?: "This phone number is already registered. Verify via SMS code to sign in with it."
                } else {
                    errorMessage = err.localizedMessage ?: "Could not register your phone number right now. Please try again."
                }
            }
            isLoading = false
        }
    }

    fun requestSmsLoginForExistingPhone() {
        if (isLoading) return
        val target = smsTargetE164.ifBlank { PhoneLoginHelper.toE164Phone(phoneInput.trim(), defaultDialDigits) }
        if (!PhoneLoginHelper.isValidE164Phone(target)) {
            errorMessage = "Enter a valid phone number first."
            return
        }
        isLoading = true
        errorMessage = null
        statusMessage = null
        scope.launch {
            CloudflareAuthClient.sendVerificationCode(target, purpose = "LOGIN")
                .onSuccess { challenge ->
                    smsTargetE164 = target
                    smsChallengeToken = challenge.challengeToken
                    statusMessage = "6-digit code sent to ${challenge.maskedPhone}."
                }
                .onFailure { err ->
                    errorMessage = err.localizedMessage ?: "Could not send SMS code right now. Ensure SMS delivery is configured."
                }
            isLoading = false
        }
    }

    fun verifySmsLoginCode() {
        if (isLoading) return
        val token = smsChallengeToken.orEmpty()
        val target = smsTargetE164
        val cleanCode = smsCodeInput.filter { it.isDigit() }
        if (token.isBlank() || target.isBlank()) {
            errorMessage = "Request a new SMS verification code."
            return
        }
        if (cleanCode.length != 6) {
            errorMessage = "Enter the 6-digit verification code."
            return
        }
        isLoading = true
        errorMessage = null
        scope.launch {
            CloudflareAuthClient.verifyCode(
                context = context,
                e164Phone = target,
                otpCode = cleanCode,
                challengeToken = token,
                displayName = displayNameInput.trim(),
                countryIso = resolvedCountry.isoCode,
                persistSession = true
            ).onSuccess { session ->
                val confirmed = PhoneLoginHelper.toE164Phone(
                    session.user.phone.ifBlank { target },
                    defaultDialDigits
                )
                persistCountryAndPhone(confirmed)
                savedLoggedPhone = confirmed
                smsChallengeToken = null
                smsCodeInput = ""
                onCloudflareAuthenticated(session)
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Invalid or expired code. Please try again."
            }
            isLoading = false
        }
    }

    fun submitEmailAuth() {
        if (isLoading) return
        errorMessage = null
        isDuplicatePhoneError = false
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

    fun submitGoogleSignIn() {
        if (isLoading) return
        errorMessage = null
        isDuplicatePhoneError = false
        isLoading = true
        scope.launch {
            AuthManager.signInWithGoogle(context)
                .onFailure { err ->
                    if (err !is GetCredentialCancellationException) {
                        errorMessage = err.localizedMessage
                            ?: "Could not sign in with Google right now. Please try again."
                    }
                }
            isLoading = false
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(NeonCyan, PulseCoral, ElectricViolet)))
                    .padding(2.5.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.elijah_launcher_fg),
                    contentDescription = "Elijah app icon",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = when (authMethod) {
                        AuthMethodTab.PHONE -> "Sign In"
                        AuthMethodTab.GOOGLE -> "Google Sign In"
                        AuthMethodTab.EMAIL -> "Email Sign In"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when (authMethod) {
                        AuthMethodTab.PHONE -> "Continue with your phone number (no SMS needed) or choose Google right beside it."
                        AuthMethodTab.GOOGLE -> "Sign in quickly with your Google account."
                        AuthMethodTab.EMAIL -> "Sign in securely with your Elijah email account."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray,
                    textAlign = TextAlign.Center
                )
            }

            // Auth method selector (Phone | Google | Email)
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
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            authMethodName = AuthMethodTab.PHONE.name
                            errorMessage = null
                            isDuplicatePhoneError = false
                        }
                        .testTag("auth_method_phone_tab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Phone",
                            color = if (authMethod == AuthMethodTab.PHONE) NeonCyan else MistGray,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (authMethod == AuthMethodTab.GOOGLE) NeonCyan.copy(alpha = 0.2f) else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            authMethodName = AuthMethodTab.GOOGLE.name
                            errorMessage = null
                            isDuplicatePhoneError = false
                        }
                        .testTag("auth_method_google_tab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Google",
                            color = if (authMethod == AuthMethodTab.GOOGLE) NeonCyan else MistGray,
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
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            authMethodName = AuthMethodTab.EMAIL.name
                            errorMessage = null
                            isDuplicatePhoneError = false
                        }
                        .testTag("auth_method_email_tab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Email",
                            color = if (authMethod == AuthMethodTab.EMAIL) NeonCyan else MistGray,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            if (authMethod == AuthMethodTab.GOOGLE) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Google account",
                            tint = NeonCyan,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Sign in with Google",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "One tap to sign in and sync your chats, groups, channels, and profile across devices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistGray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PulseCoral.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, PulseCoral.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = PulseCoral,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                Button(
                    onClick = { submitGoogleSignIn() },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.Black,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Signing in…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Continue with Google",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else if (authMethod == AuthMethodTab.EMAIL) {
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

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PulseCoral.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, PulseCoral.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = PulseCoral,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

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
            } else {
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
                            .padding(horizontal = 14.dp, vertical = 12.dp),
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
                    value = displayNameInput,
                    onValueChange = { if (it.length <= 60) displayNameInput = it },
                    label = { Text("Your name (optional)") },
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
                        .testTag("login_display_name_input")
                )

                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = {
                        if (it.length <= 24) {
                            phoneInput = it
                            if (it.trim().startsWith("+")) {
                                selectedCountryIso = CountryCurrencyHelper.resolveFromPhone(it, selectedCountry).isoCode
                            }
                            errorMessage = null
                            isDuplicatePhoneError = false
                        }
                    },
                    label = { Text("Phone number") },
                    placeholder = { Text("0712345678 or ${resolvedCountry.dialCode}…", color = MistGray) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Phone,
                            contentDescription = null,
                            tint = when {
                                isDuplicatePhoneError -> PulseCoral
                                isPhoneValid -> SuccessMint
                                else -> MistGray
                            }
                        )
                    },
                    trailingIcon = {
                        if (isPhoneValid && !isDuplicatePhoneError) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Valid phone number",
                                tint = SuccessMint
                            )
                        }
                    },
                    isError = isDuplicatePhoneError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianElevated,
                        unfocusedContainerColor = ObsidianElevated,
                        focusedBorderColor = if (isDuplicatePhoneError) PulseCoral else SuccessMint,
                        unfocusedBorderColor = if (isDuplicatePhoneError) PulseCoral else ObsidianOutline,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_phone_input")
                )

                if (isPhoneValid && !isDuplicatePhoneError) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SuccessMint.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                SuccessMint.copy(alpha = 0.45f),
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
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = SuccessMint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Number: $previewDisplay",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "Elijah ID: $previewId • Currency: ${resolvedCountry.currencyCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MistGray
                            )
                        }
                    }
                }

                if (savedLoggedPhone.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ObsidianOutline, RoundedCornerShape(12.dp))
                            .testTag("saved_phone_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Saved phone: ${PhoneLoginHelper.maskPhoneForDisplay(savedLoggedPhone)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MistGray,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { clearSavedLoggedPhone() },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("clear_saved_phone_button")
                            ) {
                                Text("Remove", color = PulseCoral, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SuccessMint.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SuccessMint.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .testTag("auth_status_banner")
                    ) {
                        Text(
                            text = statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = SuccessMint,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (!smsChallengeToken.isNullOrBlank()) {
                    OutlinedTextField(
                        value = smsCodeInput,
                        onValueChange = { if (it.length <= 6) smsCodeInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("6-digit SMS code") },
                        placeholder = { Text("123456", color = MistGray) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                            .testTag("auth_sms_code_input")
                    )
                    Button(
                        onClick = { verifySmsLoginCode() },
                        enabled = !isLoading && smsCodeInput.length == 6,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("verify_sms_login_button")
                    ) {
                        Text("Verify & Sign In", fontWeight = FontWeight.Bold)
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    val cardColor = if (isDuplicatePhoneError) WarningAmber else PulseCoral
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardColor.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, cardColor.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                            .testTag("auth_error_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = cardColor
                            )
                            if (isDuplicatePhoneError) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextButton(
                                        onClick = { requestSmsLoginForExistingPhone() },
                                        enabled = !isLoading,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("sms_login_duplicate_phone_button")
                                    ) {
                                        Text("Sign in via SMS", color = NeonCyan, fontWeight = FontWeight.SemiBold)
                                    }
                                    TextButton(
                                        onClick = { clearSavedLoggedPhone() },
                                        enabled = !isLoading,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("clear_duplicate_saved_phone_button")
                                    ) {
                                        Text("Clear saved", color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }

                // Primary side-by-side choice: Phone OR Google directly on the same row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { submitPhoneNoSms() },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SuccessMint,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(54.dp)
                            .testTag("continue_phone_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Checking…", fontWeight = FontWeight.Bold, maxLines = 1)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Use Phone",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    Button(
                        onClick = { submitGoogleSignIn() },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan.copy(alpha = 0.16f),
                            contentColor = NeonCyan
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .border(1.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .testTag("phone_next_to_google_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Google",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            TextButton(
                onClick = {
                    val clean = phoneInput.trim()
                    persistCountryAndPhone(clean)
                    onContinueAsGuest(clean)
                },
                enabled = !isLoading,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("continue_as_guest_button")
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
                                .heightIn(min = 48.dp)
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
