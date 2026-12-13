package com.example.ui.components

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PersonAccount
import com.example.data.model.SavedContact
import com.example.data.model.UserLookupEntry
import com.example.data.model.UserLookupResult
import com.example.data.model.UserLookupStatus
import com.example.data.repository.ContactsHelper
import com.example.data.repository.UserLookupHelper
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditContactSheet(
    people: List<PersonAccount>,
    lookupEntries: List<UserLookupEntry> = emptyList(),
    currentUserId: String,
    editingContact: SavedContact? = null,
    onVerifyLive: (suspend (String) -> UserLookupResult)? = null,
    onDismiss: () -> Unit,
    onSave: (SavedContact) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nameInput by remember(editingContact) { mutableStateOf(editingContact?.displayName ?: "") }
    var phoneInput by remember(editingContact) {
        mutableStateOf(editingContact?.phoneNumber?.ifBlank { editingContact.accountNumber } ?: "")
    }
    var handleInput by remember(editingContact) { mutableStateOf(editingContact?.handle ?: "") }
    var aboutInput by remember(editingContact) { mutableStateOf(editingContact?.about ?: "") }
    var isFavorite by remember(editingContact) { mutableStateOf(editingContact?.isFavorite ?: false) }
    var pickedFromContactsApp by remember(editingContact) {
        mutableStateOf(editingContact?.source == "CONTACTS_APP_PICK")
    }

    val systemContactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: return@rememberLauncherForActivityResult
            scope.launch {
                val readRes = withContext(Dispatchers.IO) {
                    ContactsHelper.readPickedContact(context.applicationContext, uri)
                }
                readRes.onSuccess { entry ->
                    nameInput = entry.displayName
                    if (entry.phoneNumber.isNotBlank()) {
                        phoneInput = entry.phoneNumber
                    }
                    pickedFromContactsApp = true
                }.onFailure { err ->
                    Toast.makeText(
                        context,
                        err.localizedMessage ?: "Could not read selected contact",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val localLookupResult = remember(lookupEntries, people, currentUserId, phoneInput, handleInput) {
        UserLookupHelper.verifyContactCandidate(
            phone = phoneInput,
            handle = handleInput,
            accountNumber = "",
            entries = lookupEntries,
            people = people,
            myUid = currentUserId
        )
    }

    var liveLookupOverride by remember { mutableStateOf<UserLookupResult?>(null) }
    var isCheckingLive by remember { mutableStateOf(false) }

    val primaryLookupQuery = remember(phoneInput, handleInput) {
        handleInput.trim().ifBlank { phoneInput.trim() }
    }

    LaunchedEffect(primaryLookupQuery, localLookupResult.status) {
        liveLookupOverride = null
        if (onVerifyLive != null && primaryLookupQuery.length >= 3 && !localLookupResult.isRegistered) {
            isCheckingLive = true
            delay(300L)
            val checked = runCatching { onVerifyLive(primaryLookupQuery) }.getOrNull()
            if (checked != null && checked.isRegistered) {
                liveLookupOverride = checked
            }
            isCheckingLive = false
        } else {
            isCheckingLive = false
        }
    }

    val effectiveLookupResult = if (liveLookupOverride?.isRegistered == true) {
        liveLookupOverride ?: localLookupResult
    } else {
        localLookupResult
    }
    val hasIdentifierInput = phoneInput.trim().length >= 3 || handleInput.trim().length >= 2
    val matchedEntry = effectiveLookupResult.takeIf { it.status == UserLookupStatus.REGISTERED }?.entry
    val matchedPerson = remember(people, matchedEntry) {
        matchedEntry?.let { e -> people.firstOrNull { !it.isTreasury && it.ownerUid == e.ownerUid } }
    }
    val phoneFieldCheck = remember(phoneInput, lookupEntries, people, currentUserId) {
        val q = phoneInput.trim()
        if (q.length < 3) null
        else UserLookupHelper.lookupQuery(q, lookupEntries, people, currentUserId)
    }
    val handleFieldCheck = remember(handleInput, lookupEntries, people, currentUserId) {
        val q = handleInput.trim()
        if (q.length < 2) null
        else UserLookupHelper.lookupQuery(q, lookupEntries, people, currentUserId)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = ObsidianElevated,
        unfocusedContainerColor = ObsidianElevated,
        focusedBorderColor = SuccessMint,
        unfocusedBorderColor = ObsidianOutline,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(SuccessMint.copy(alpha = 0.2f))
                        .border(1.dp, SuccessMint.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonAdd,
                        contentDescription = null,
                        tint = SuccessMint
                    )
                }
                Column {
                    Text(
                        text = if (editingContact == null) "New Contact" else "Edit Contact",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Pick from Contacts app or enter details manually",
                        style = MaterialTheme.typography.labelSmall,
                        color = MistGray
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    runCatching {
                        systemContactPickerLauncher.launch(ContactsHelper.buildPickContactIntent())
                    }.onFailure {
                        Toast.makeText(
                            context,
                            "No Contacts app available on this device",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("sheet_pick_from_contacts_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Contacts,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Pick from Contacts app",
                    color = NeonCyan,
                    fontWeight = FontWeight.SemiBold
                )
            }

            OutlinedTextField(
                value = nameInput,
                onValueChange = { if (it.length <= 60) nameInput = it },
                label = { Text("Name") },
                placeholder = { Text("e.g. Jordan Blake", color = MistGray) },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = MistGray) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("contact_name_input")
            )

            OutlinedTextField(
                value = phoneInput,
                onValueChange = { if (it.length <= 32) phoneInput = it },
                label = { Text("Phone or Account ID") },
                placeholder = { Text("+1 555 010 2030 or 0732884216", color = MistGray) },
                leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null, tint = MistGray) },
                trailingIcon = {
                    val status = phoneFieldCheck
                    if (status != null) {
                        val ok = status.isRegistered || (liveLookupOverride?.isRegistered == true && handleInput.isBlank())
                        Icon(
                            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                            contentDescription = if (ok) "Registered" else "Not registered",
                            tint = if (ok) SuccessMint else ErrorRed,
                            modifier = Modifier.testTag(if (ok) "phone_lookup_tick_green" else "phone_lookup_tick_red")
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("contact_phone_input")
            )

            OutlinedTextField(
                value = handleInput,
                onValueChange = { if (it.length <= 32) handleInput = it },
                label = { Text("@handle (optional)") },
                placeholder = { Text("@creator", color = MistGray) },
                trailingIcon = {
                    val status = handleFieldCheck
                    if (status != null) {
                        val ok = status.isRegistered || (liveLookupOverride?.isRegistered == true)
                        Icon(
                            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                            contentDescription = if (ok) "Registered" else "Not registered",
                            tint = if (ok) SuccessMint else ErrorRed,
                            modifier = Modifier.testTag(if (ok) "handle_lookup_tick_green" else "handle_lookup_tick_red")
                        )
                    }
                },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("contact_handle_input")
            )

            OutlinedTextField(
                value = aboutInput,
                onValueChange = { if (it.length <= 120) aboutInput = it },
                label = { Text("About / Note (optional)") },
                placeholder = { Text("Hey there! I am using VibeReel", color = MistGray) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            if (hasIdentifierInput) {
                LookupStatusBanner(
                    result = effectiveLookupResult,
                    isChecking = isCheckingLive,
                    onInvite = {
                        ContactsHelper.shareInvite(context, nameInput.ifBlank { phoneInput.ifBlank { handleInput } })
                    }
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = isFavorite,
                    onClick = { isFavorite = !isFavorite },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                            tint = if (isFavorite) WarningAmber else MistGray,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text("Favorite") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = WarningAmber.copy(alpha = 0.18f),
                        selectedLabelColor = WarningAmber,
                        containerColor = ObsidianElevated,
                        labelColor = MistGray
                    )
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        ContactsHelper.openSaveToDeviceContacts(
                            context = context,
                            displayName = nameInput,
                            phoneNumber = phoneInput,
                            note = handleInput.ifBlank { aboutInput }
                        ).onFailure {
                            Toast.makeText(
                                context,
                                "No Contacts app available to save contact",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Contacts,
                            contentDescription = null,
                            tint = MistGray,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text("Save to phone") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = ObsidianElevated,
                        labelColor = MistGray
                    ),
                    modifier = Modifier.testTag("save_to_phone_contacts_chip")
                )
            }

            Button(
                onClick = {
                    val cleanName = nameInput.trim()
                    val cleanPhone = phoneInput.trim()
                    val formattedHandle = ContactsHelper.cleanHandle(
                        handleInput.ifBlank { matchedEntry?.handle ?: matchedPerson?.handle ?: "" }
                    )
                    val linkedUid = matchedEntry?.ownerUid ?: matchedPerson?.ownerUid ?: editingContact?.linkedUid.orEmpty()
                    val acctNum = matchedEntry?.accountNumber ?: matchedPerson?.accountNumber ?: editingContact?.accountNumber.orEmpty()
                    val toSave = SavedContact(
                        id = editingContact?.id ?: "",
                        displayName = cleanName,
                        phoneNumber = cleanPhone,
                        handle = formattedHandle,
                        accountNumber = acctNum,
                        linkedUid = linkedUid,
                        about = aboutInput.trim().ifBlank {
                            if (matchedEntry != null) "On VibeReel • ${matchedEntry.handle.ifBlank { "Verified" }}"
                            else "Hey there! I am using VibeReel"
                        },
                        isFavorite = isFavorite,
                        source = when {
                            pickedFromContactsApp -> "CONTACTS_APP_PICK"
                            else -> editingContact?.source ?: "MANUAL"
                        }
                    )
                    onSave(toSave)
                    onDismiss()
                },
                enabled = nameInput.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_contact_button")
            ) {
                Text(
                    text = if (editingContact == null) "Save Contact" else "Update Contact",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun QuickContactActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(tint),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = Color.Black, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MistGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SavedContactRow(
    contact: SavedContact,
    onChat: () -> Unit,
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit,
    onInvite: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 0.8.dp,
                color = if (contact.isFavorite) WarningAmber.copy(alpha = 0.45f) else ObsidianOutline,
                shape = RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                if (contact.isOnVibeReel) onChat() else onInvite()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            if (contact.isOnVibeReel) {
                                Brush.linearGradient(listOf(SuccessMint, NeonCyan))
                            } else {
                                Brush.linearGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = contact.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "C",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (contact.isOnVibeReel) Color.Black else Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                RegistrationTickBadge(
                    isRegistered = contact.isOnVibeReel,
                    size = 18.dp,
                    modifier = Modifier.align(Alignment.BottomEnd)
                )
                if (contact.isFavorite) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(ObsidianSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Favorite",
                            tint = WarningAmber,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (contact.isOnVibeReel) {
                        listOfNotNull(
                            "Registered",
                            contact.handle.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                    } else {
                        listOfNotNull(
                            "Not registered",
                            contact.phoneNumber.ifBlank { contact.handle }.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (contact.isOnVibeReel) SuccessMint else ErrorRed,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (contact.isOnVibeReel) {
                IconButton(onClick = onChat, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.ChatBubble, contentDescription = "Message", tint = SuccessMint, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onAudioCall, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Call, contentDescription = "Audio call", tint = NeonCyan, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onVideoCall, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Videocam, contentDescription = "Video call", tint = NeonCyan, modifier = Modifier.size(20.dp))
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ErrorRed.copy(alpha = 0.16f),
                    modifier = Modifier
                        .border(1.dp, ErrorRed.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onInvite)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(14.dp))
                        Text("Invite", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Contact options", tint = MistGray, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Edit contact") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = { menuOpen = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (contact.isFavorite) "Remove favorite" else "Add to favorites") },
                        leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null, tint = WarningAmber) },
                        onClick = { menuOpen = false; onToggleFavorite() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = PulseCoral) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = PulseCoral) },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
fun ContactsDirectoryMemberRow(
    person: PersonAccount,
    onChat: () -> Unit,
    onAddContact: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.8.dp, ObsidianOutline, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onChat)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(NeonCyan, ElectricViolet))),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = person.name.firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                RegistrationTickBadge(
                    isRegistered = true,
                    size = 16.dp,
                    modifier = Modifier.align(Alignment.BottomEnd)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = person.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${person.handle} • ID ${person.accountNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = SuccessMint.copy(alpha = 0.16f),
                modifier = Modifier
                    .border(1.dp, SuccessMint.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onAddContact)
                    .testTag("add_member_contact_${person.ownerUid}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(14.dp))
                    Text("Add", style = MaterialTheme.typography.labelSmall, color = SuccessMint, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
