package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.UserLookupResult
import com.example.data.model.UserLookupStatus
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SuccessMint

/**
 * Crisp circular registration tick indicator:
 * - Green tick when registered on VibeReel
 * - Red badge/cross when not registered yet
 */
@Composable
fun RegistrationTickBadge(
    isRegistered: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    borderColor: Color = ObsidianSurface
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(borderColor)
            .padding(1.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isRegistered) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
            contentDescription = if (isRegistered) "Registered on VibeReel" else "Not registered on VibeReel",
            tint = if (isRegistered) SuccessMint else ErrorRed,
            modifier = Modifier.size(size - 2.dp)
        )
    }
}

/**
 * Prominent status banner displayed while adding or editing a contact so the
 * user immediately sees a green tick (registered) or red badge (not registered).
 */
@Composable
fun LookupStatusBanner(
    result: UserLookupResult,
    isChecking: Boolean,
    onInvite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRegistered = result.status == UserLookupStatus.REGISTERED
    val isSelf = result.status == UserLookupStatus.SELF
    val accent = when {
        isChecking -> NeonCyan
        isRegistered || isSelf -> SuccessMint
        else -> ErrorRed
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.13f),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .testTag(
                when {
                    isChecking -> "lookup_status_checking"
                    isRegistered || isSelf -> "lookup_status_registered"
                    else -> "lookup_status_unregistered"
                }
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isChecking) {
                CircularProgressIndicator(
                    color = NeonCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Icon(
                    imageVector = if (isRegistered || isSelf) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                    contentDescription = if (isRegistered || isSelf) "Registered" else "Not registered",
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isChecking -> "Checking registration directory…"
                        isSelf -> "This is your own VibeReel account"
                        isRegistered -> "Registered on VibeReel: ${result.entry?.displayName.orEmpty()}"
                        else -> "Not registered on VibeReel"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        isChecking -> "Verifying phone number, Account ID, or @handle"
                        isSelf -> listOfNotNull(
                            result.entry?.handle?.takeIf { it.isNotBlank() },
                            result.entry?.accountNumber?.takeIf { it.isNotBlank() }?.let { "ID $it" }
                        ).joinToString(" • ").ifBlank { "Verified account" }
                        isRegistered -> {
                            val via = when (result.matchedBy) {
                                "PHONE" -> "matched by phone"
                                "ACCOUNT_ID" -> "matched by ID"
                                "HANDLE" -> "matched by handle"
                                else -> "verified"
                            }
                            val detail = listOfNotNull(
                                result.entry?.handle?.takeIf { it.isNotBlank() },
                                result.entry?.accountNumber?.takeIf { it.isNotBlank() }?.let { "ID $it" }
                            ).joinToString(" • ")
                            if (detail.isNotBlank()) "$detail ($via)" else "Verified ($via)"
                        }
                        else -> "You can still save this contact and invite them to join"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isChecking && !isRegistered && !isSelf) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ErrorRed.copy(alpha = 0.2f),
                    modifier = Modifier
                        .border(1.dp, ErrorRed.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onInvite)
                        .testTag("lookup_banner_invite_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Invite",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive lookup preview card shown in Contacts search and the New Chat dialog
 * whenever someone types a phone number, Account ID, or @handle.
 */
@Composable
fun LookupResultCard(
    result: UserLookupResult,
    isAlreadySaved: Boolean,
    isChecking: Boolean = false,
    onAddRegistered: () -> Unit,
    onChat: () -> Unit,
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit,
    onSaveUnregistered: () -> Unit,
    onInvite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRegistered = result.status == UserLookupStatus.REGISTERED
    val isSelf = result.status == UserLookupStatus.SELF
    val accent = when {
        isChecking -> NeonCyan
        isRegistered || isSelf -> SuccessMint
        else -> ErrorRed
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            .testTag(if (isRegistered || isSelf) "lookup_card_registered" else "lookup_card_unregistered")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        color = NeonCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isRegistered || isSelf) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                            contentDescription = if (isRegistered || isSelf) "Registered" else "Not registered",
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isChecking -> "Looking up \"${result.query}\"…"
                            isSelf -> "You (${result.entry?.displayName.orEmpty()})"
                            isRegistered -> result.entry?.displayName ?: result.query
                            else -> result.query
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            isChecking -> "Checking VibeReel directory"
                            isSelf -> "Registered • Your own account"
                            isRegistered -> {
                                val meta = listOfNotNull(
                                    result.entry?.handle?.takeIf { it.isNotBlank() },
                                    result.entry?.accountNumber?.takeIf { it.isNotBlank() }?.let { "ID $it" }
                                ).joinToString(" • ")
                                if (meta.isNotBlank()) "Registered on VibeReel • $meta" else "Registered on VibeReel"
                            }
                            else -> "Not registered on VibeReel"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isChecking && isRegistered) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isAlreadySaved) {
                        OutlinedButton(
                            onClick = onAddRegistered,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .testTag("lookup_card_add_button")
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add", color = SuccessMint, maxLines = 1)
                        }
                    }
                    Button(
                        onClick = onChat,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .testTag("lookup_card_chat_button")
                    ) {
                        Icon(Icons.Rounded.ChatBubble, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Chat", color = Color.Black, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    IconButton(
                        onClick = onAudioCall,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(ObsidianElevated)
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "Audio call", tint = NeonCyan, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = onVideoCall,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(ObsidianElevated)
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = "Video call", tint = NeonCyan, modifier = Modifier.size(19.dp))
                    }
                }
            } else if (!isChecking && !isSelf) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSaveUnregistered,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .testTag("lookup_card_save_button")
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = MistGray, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save", color = Color.White, maxLines = 1)
                    }
                    Button(
                        onClick = onInvite,
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .testTag("lookup_card_invite_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Invite", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * Bottom sheet letting the current user register their phone number in the
 * normalized lookup table so friends who pick them from Contacts get a green tick.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyDiscoverabilitySheet(
    myName: String,
    myHandle: String,
    myAccountNumber: String,
    currentLookupPhone: String,
    onSavePhone: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var phoneInput by remember(currentLookupPhone) { mutableStateOf(currentLookupPhone) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(SuccessMint.copy(alpha = 0.18f))
                        .border(1.dp, SuccessMint.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = SuccessMint
                    )
                }
                Column {
                    Text(
                        text = "My Lookup Directory Card",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Friends see a green tick when adding these details",
                        style = MaterialTheme.typography.labelSmall,
                        color = MistGray
                    )
                }
            }

            // Summary of active registered lookup keys
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.8.dp, ObsidianOutline, RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LookupKeyInfoRow(label = "Name", value = myName.ifBlank { "Member" }, isActive = true)
                    LookupKeyInfoRow(label = "@handle", value = myHandle.ifBlank { "Not set" }, isActive = myHandle.isNotBlank())
                    LookupKeyInfoRow(label = "Account ID", value = myAccountNumber.ifBlank { "Not set" }, isActive = myAccountNumber.isNotBlank())
                    LookupKeyInfoRow(
                        label = "Phone lookup",
                        value = currentLookupPhone.ifBlank { "Not registered yet" },
                        isActive = currentLookupPhone.isNotBlank()
                    )
                }
            }

            OutlinedTextField(
                value = phoneInput,
                onValueChange = { if (it.length <= 32) phoneInput = it },
                label = { Text("Phone number for lookup") },
                placeholder = { Text("e.g. +1 555 010 2030", color = MistGray) },
                leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null, tint = MistGray) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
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
                    .testTag("my_lookup_phone_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val card = buildString {
                            append(myName.ifBlank { "Member" })
                            if (myHandle.isNotBlank()) append(" ($myHandle)")
                            if (myAccountNumber.isNotBlank()) append(" • ID: $myAccountNumber")
                            if (currentLookupPhone.isNotBlank()) append(" • Phone: $currentLookupPhone")
                        }
                        clipboard.setText(AnnotatedString(card))
                        Toast.makeText(context, "Copied VibeReel contact card", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy", color = NeonCyan)
                }
                OutlinedButton(
                    onClick = {
                        val shareText = buildString {
                            append("Add me on VibeReel!")
                            if (myHandle.isNotBlank()) append(" Handle: $myHandle")
                            if (myAccountNumber.isNotBlank()) append(" | ID: $myAccountNumber")
                            if (currentLookupPhone.isNotBlank()) append(" | Phone: $currentLookupPhone")
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(intent, "Share my VibeReel contact").apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            })
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share", color = SuccessMint)
                }
            }

            Button(
                onClick = {
                    onSavePhone(phoneInput)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_lookup_phone_button")
            ) {
                Text(
                    text = if (phoneInput.isBlank()) "Remove Phone Number" else "Save & Enable Green Tick",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }

            if (currentLookupPhone.isNotBlank()) {
                TextButton(
                    onClick = {
                        onSavePhone("")
                        onDismiss()
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Clear registered phone number", color = ErrorRed)
                }
            }
        }
    }
}

@Composable
private fun LookupKeyInfoRow(label: String, value: String, isActive: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
            contentDescription = null,
            tint = if (isActive) SuccessMint else ErrorRed,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MistGray,
            modifier = Modifier.width(88.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
