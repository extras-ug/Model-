package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.LiveAndStoriesCatalog
import com.example.data.model.LiveGuest
import com.example.data.model.LiveShopItem
import com.example.data.model.LiveShopOrder
import com.example.data.model.LiveStream
import com.example.data.model.PersonAccount
import com.example.data.model.UserLookupEntry
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SubtleGray
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber

data class InvitableLiveUser(
    val uid: String,
    val displayName: String,
    val handle: String
)

/**
 * Compact picture-in-picture stage tiles for approved guests/co-hosts currently ON LIVE.
 */
@Composable
fun LiveStageGuestsOverlay(
    approvedGuests: List<LiveGuest>,
    isHost: Boolean,
    currentUserId: String,
    onToggleMyMedia: (LiveGuest, Boolean, Boolean) -> Unit,
    onRemoveOrLeave: (LiveGuest) -> Unit,
    modifier: Modifier = Modifier
) {
    if (approvedGuests.isEmpty()) return

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.End
    ) {
        approvedGuests.take(4).forEach { guest ->
            val isMe = guest.userId == currentUserId
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurface.copy(alpha = 0.88f),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .width(102.dp)
                    .border(
                        width = 1.5.dp,
                        color = if (guest.role == "CO_HOST") NeonCyan else SuccessMint,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .testTag("live_stage_guest_tile_${guest.userId}")
            ) {
                Column(
                    modifier = Modifier.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .align(Alignment.Center)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        if (guest.isCameraOn) listOf(ElectricViolet, NeonCyan)
                                        else listOf(ObsidianElevated, ObsidianOutline)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = guest.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "G",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        if (isHost || isMe) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(PulseCoral)
                                    .clickable { onRemoveOrLeave(guest) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = if (isMe) "Leave stage" else "Remove guest",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isMe) "You" else guest.displayName,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = CrispWhite,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .clickable(enabled = isMe) {
                                    onToggleMyMedia(guest, !guest.isMuted, guest.isCameraOn)
                                }
                                .padding(3.dp)
                        ) {
                            Icon(
                                imageVector = if (guest.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = if (guest.isMuted) "Guest muted" else "Guest mic on",
                                tint = if (guest.isMuted) WarningAmber else SuccessMint,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .clickable(enabled = isMe) {
                                    onToggleMyMedia(guest, guest.isMuted, !guest.isCameraOn)
                                }
                                .padding(3.dp)
                        ) {
                            Icon(
                                imageVector = if (guest.isCameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                contentDescription = if (guest.isCameraOn) "Camera on" else "Camera off",
                                tint = if (guest.isCameraOn) NeonCyan else MistGray,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Banner shown to a viewer when the host invites them onto the LIVE stage.
 */
@Composable
fun LiveHostInviteBanner(
    hostName: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface.copy(alpha = 0.96f),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, NeonCyan, RoundedCornerShape(16.dp))
            .testTag("live_host_invite_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.GroupAdd,
                contentDescription = "LIVE invite",
                tint = NeonCyan,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$hostName invited you on LIVE!",
                    style = MaterialTheme.typography.labelLarge,
                    color = CrispWhite,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Join the stage as a co-host",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray
                )
            }
            OutlinedButton(
                onClick = onDecline,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("live_invite_decline_button")
            ) {
                Text("No", color = MistGray, style = MaterialTheme.typography.labelSmall)
            }
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("live_invite_accept_button")
            ) {
                Text("Join", color = Color.Black, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/**
 * Small floating Images & Videos screen pinned on the LIVE broadcast without leaving the stream.
 */
@Composable
fun LiveMiniShopCard(
    featuredItem: LiveShopItem?,
    totalItemsCount: Int,
    isHost: Boolean,
    isCollapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onOpenShop: () -> Unit,
    onQuickBuy: (LiveShopItem) -> Unit = {},
    onInspectItem: (LiveShopItem) -> Unit = { onOpenShop() },
    modifier: Modifier = Modifier
) {
    if (featuredItem == null) {
        if (!isHost) return
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ObsidianSurface.copy(alpha = 0.88f),
            modifier = modifier
                .border(1.dp, NeonCyan.copy(alpha = 0.78f), RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenShop)
                .testTag("live_mini_media_empty_host_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = "Add images and videos",
                    tint = NeonCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "+ Images & Videos",
                    style = MaterialTheme.typography.labelMedium,
                    color = CrispWhite,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        return
    }

    val isVideo = featuredItem.mediaType == "VIDEO"
    val accent = if (isVideo) NeonCyan else SuccessMint

    if (isCollapsed) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = ObsidianSurface.copy(alpha = 0.92f),
            shadowElevation = 6.dp,
            modifier = modifier
                .border(1.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(999.dp))
                .clip(RoundedCornerShape(999.dp))
                .clickable(onClick = onToggleCollapse)
                .testTag("live_mini_media_collapsed_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShopItemMediaBox(
                    mediaType = featuredItem.mediaType,
                    mediaDataBase64 = featuredItem.mediaDataBase64,
                    emoji = featuredItem.emoji,
                    accentHex = if (isVideo) "#00F0FF" else "#10B981",
                    emojiFontSize = 12.sp,
                    showVideoBadge = false,
                    contentDescription = featuredItem.title,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                )
                Text(
                    text = if (isVideo) "Video" else "Photo",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.ExtraBold
                )
                if (totalItemsCount > 1) {
                    Text(
                        text = "+${totalItemsCount - 1}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MistGray
                    )
                }
            }
        }
        return
    }

    AnimatedVisibility(
        visible = true,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianSurface.copy(alpha = 0.95f),
            shadowElevation = 10.dp,
            modifier = Modifier
                .width(188.dp)
                .border(1.2.dp, accent.copy(alpha = 0.82f), RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .clickable { onInspectItem(featuredItem) }
                .testTag("live_mini_media_card")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Large Photo / Video Preview inside the floating LIVE card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                ) {
                    ShopItemMediaBox(
                        mediaType = featuredItem.mediaType,
                        mediaDataBase64 = featuredItem.mediaDataBase64,
                        emoji = featuredItem.emoji,
                        accentHex = if (isVideo) "#00F0FF" else "#10B981",
                        emojiFontSize = 36.sp,
                        showVideoBadge = true,
                        contentDescription = featuredItem.title,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Top bar badge + minimize button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                                Text(
                                    text = if (isVideo) "VIDEO" else "PHOTO",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                    color = accent,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f))
                                .clickable(onClick = onToggleCollapse)
                                .testTag("live_mini_media_collapse_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Minimize media preview",
                                tint = CrispWhite,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    // Bottom dark gradient scrim for title readability
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                )
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = featuredItem.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 9.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (totalItemsCount > 1) "See all ($totalItemsCount)" else "Images & Videos",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = NeonCyan,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenShop)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.2f),
                        modifier = Modifier
                            .border(1.dp, accent, RoundedCornerShape(999.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                if (isHost) onOpenShop() else onInspectItem(featuredItem)
                            }
                            .testTag(if (isHost) "live_mini_media_manage_button" else "live_mini_media_view_button")
                    ) {
                        Text(
                            text = if (isHost) "Manage" else "View",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Modal bottom sheet for managing LIVE join requests, approving viewers, and inviting/adding people directly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveGuestsBottomSheet(
    stream: LiveStream,
    isHost: Boolean,
    currentUserId: String,
    guests: List<LiveGuest>,
    people: List<PersonAccount>,
    userLookupEntries: List<UserLookupEntry>,
    onApproveOrDecline: (LiveGuest, Boolean) -> Unit,
    onInviteOrAdd: (InvitableLiveUser, Boolean) -> Unit,
    onRemoveGuest: (LiveGuest) -> Unit,
    onRequestJoin: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    val pendingRequests = remember(guests) { guests.filter { it.isPendingRequest } }
    val invitedUsers = remember(guests) { guests.filter { it.isInvited } }
    val approvedGuests = remember(guests) { guests.filter { it.isOnStage } }
    val myGuestEntry = remember(guests, currentUserId) { guests.firstOrNull { it.userId == currentUserId } }

    val invitableUsers = remember(people, userLookupEntries, currentUserId, guests, searchQuery) {
        val map = linkedMapOf<String, InvitableLiveUser>()
        people.filter { it.ownerUid.isNotBlank() && it.ownerUid != currentUserId && !it.isTreasury }.forEach {
            map[it.ownerUid] = InvitableLiveUser(it.ownerUid, it.name.ifBlank { "Member" }, it.handle.ifBlank { "@member" })
        }
        userLookupEntries.filter { it.ownerUid.isNotBlank() && it.ownerUid != currentUserId }.forEach {
            map.putIfAbsent(it.ownerUid, InvitableLiveUser(it.ownerUid, it.displayName.ifBlank { "Member" }, it.handle.ifBlank { "@member" }))
        }
        val q = searchQuery.trim().lowercase()
        map.values.filter { u ->
            q.isEmpty() || u.displayName.lowercase().contains(q) || u.handle.lowercase().contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = CrispWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, tint = NeonCyan)
                    Text(
                        text = "LIVE Guests",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CrispWhite
                    )
                    if (pendingRequests.isNotEmpty() && isHost) {
                        Surface(color = PulseCoral, shape = RoundedCornerShape(999.dp)) {
                            Text(
                                text = "${pendingRequests.size} pending",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close guests sheet", tint = MistGray)
                }
            }

            if (isHost) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = ObsidianSurface,
                    contentColor = NeonCyan,
                    indicator = { tabPositions ->
                        SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = NeonCyan
                        )
                    }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Stage (${approvedGuests.size}) • Req (${pendingRequests.size})", maxLines = 1) },
                        modifier = Modifier.testTag("live_guests_tab_stage")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Add People", maxLines = 1) },
                        modifier = Modifier.testTag("live_guests_tab_add")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (!isHost) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "On stage (${approvedGuests.size + 1})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MistGray
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianElevated)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(PulseCoral),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(stream.hostName.firstOrNull()?.uppercaseChar()?.toString() ?: "H", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stream.hostName, color = CrispWhite, fontWeight = FontWeight.Bold)
                            Text("Host • ${stream.hostHandle}", color = MistGray, style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    approvedGuests.forEach { guest ->
                        GuestSimpleRow(
                            name = guest.displayName,
                            subtitle = "${guest.role.replace('_', ' ')} • ${guest.handle}",
                            trailing = {
                                if (guest.userId == currentUserId) {
                                    OutlinedButton(onClick = { onRemoveGuest(guest) }) {
                                        Text("Leave", color = PulseCoral)
                                    }
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    when {
                        myGuestEntry == null -> {
                            Button(
                                onClick = onRequestJoin,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("sheet_request_join_live_button")
                            ) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Request to Join LIVE", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                        myGuestEntry.isPendingRequest -> {
                            OutlinedButton(
                                onClick = { onRemoveGuest(myGuestEntry) },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Request pending… Tap to cancel", color = WarningAmber)
                            }
                        }
                        myGuestEntry.isOnStage -> {
                            Button(
                                onClick = { onRemoveGuest(myGuestEntry) },
                                colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Leave LIVE Stage", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (pendingRequests.isNotEmpty()) {
                        item {
                            Text("Join requests (${pendingRequests.size})", style = MaterialTheme.typography.labelLarge, color = WarningAmber)
                        }
                        items(pendingRequests, key = { "req_${it.userId}" }) { req ->
                            GuestSimpleRow(
                                name = req.displayName,
                                subtitle = "Requested to join • ${req.handle}",
                                trailing = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        IconButton(
                                            onClick = { onApproveOrDecline(req, false) },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(ObsidianOutline)
                                                .testTag("decline_guest_${req.userId}")
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Decline request", tint = MistGray, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { onApproveOrDecline(req, true) },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(SuccessMint)
                                                .testTag("approve_guest_${req.userId}")
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = "Approve request", tint = Color.Black, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            )
                        }
                    }

                    if (approvedGuests.isNotEmpty()) {
                        item {
                            Text("On LIVE stage (${approvedGuests.size})", style = MaterialTheme.typography.labelLarge, color = SuccessMint)
                        }
                        items(approvedGuests, key = { "live_${it.userId}" }) { g ->
                            GuestSimpleRow(
                                name = g.displayName,
                                subtitle = "${g.role.replace('_', ' ')} • ${if (g.isMuted) "Muted" else "Mic on"}",
                                trailing = {
                                    OutlinedButton(
                                        onClick = { onRemoveGuest(g) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("remove_guest_${g.userId}")
                                    ) {
                                        Text("Remove", color = PulseCoral, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            )
                        }
                    }

                    if (invitedUsers.isNotEmpty()) {
                        item {
                            Text("Pending invites (${invitedUsers.size})", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                        }
                        items(invitedUsers, key = { "inv_${it.userId}" }) { inv ->
                            GuestSimpleRow(
                                name = inv.displayName,
                                subtitle = "Invited • waiting to accept",
                                trailing = {
                                    OutlinedButton(
                                        onClick = { onRemoveGuest(inv) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        Text("Cancel", color = MistGray, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            )
                        }
                    }

                    if (pendingRequests.isEmpty() && approvedGuests.isEmpty() && invitedUsers.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("No guests or pending requests yet", color = MistGray)
                                Button(
                                    onClick = { selectedTab = 1 },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text("Add People to LIVE", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search users by name or @handle…", color = SubtleGray) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MistGray) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = ObsidianOutline,
                            focusedContainerColor = ObsidianElevated,
                            unfocusedContainerColor = ObsidianElevated,
                            focusedTextColor = CrispWhite,
                            unfocusedTextColor = CrispWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_add_people_search")
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 310.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (invitableUsers.isEmpty()) {
                            item {
                                Text(
                                    text = "No matching registered users found.",
                                    color = MistGray,
                                    modifier = Modifier.padding(vertical = 18.dp)
                                )
                            }
                        }
                        items(invitableUsers, key = { it.uid }) { user ->
                            val existing = guests.firstOrNull { it.userId == user.uid }
                            GuestSimpleRow(
                                name = user.displayName,
                                subtitle = user.handle,
                                trailing = {
                                    when {
                                        existing?.isOnStage == true -> {
                                            Text("On stage", color = SuccessMint, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                        existing?.isPendingRequest == true -> {
                                            Button(
                                                onClick = { onApproveOrDecline(existing, true) },
                                                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text("Approve", color = Color.Black, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        existing?.isInvited == true -> {
                                            Text("Invited", color = NeonCyan, style = MaterialTheme.typography.labelSmall)
                                        }
                                        else -> {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                OutlinedButton(
                                                    onClick = { onInviteOrAdd(user, false) },
                                                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 2.dp),
                                                    shape = RoundedCornerShape(999.dp),
                                                    modifier = Modifier.testTag("invite_live_${user.uid}")
                                                ) {
                                                    Text("Invite", color = NeonCyan, style = MaterialTheme.typography.labelSmall)
                                                }
                                                Button(
                                                    onClick = { onInviteOrAdd(user, true) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                    shape = RoundedCornerShape(999.dp),
                                                    modifier = Modifier.testTag("add_direct_live_${user.uid}")
                                                ) {
                                                    Text("Add", color = Color.Black, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuestSimpleRow(
    name: String,
    subtitle: String,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianElevated)
            .border(1.dp, ObsidianOutline, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(ElectricViolet, NeonCyan))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = name, color = CrispWhite, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = subtitle, color = MistGray, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

/**
 * Full LIVE Images & Videos Bottom Sheet: upload photos or videos, filter by All/Photos/Videos,
 * pin any photo or video to the small floating screen on LIVE, and tap any item for full preview.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveShopBottomSheet(
    isHost: Boolean,
    walletBalanceUsd: Double,
    items: List<LiveShopItem>,
    orders: List<LiveShopOrder>,
    isProcessing: Boolean,
    onAddItem: (
        title: String,
        description: String,
        category: String,
        emoji: String,
        priceUsd: Double,
        stock: Int,
        pinImmediately: Boolean,
        mediaType: String,
        imageUri: Uri?,
        videoUri: Uri?,
        videoUrl: String,
        onDone: () -> Unit
    ) -> Unit,
    onPinItem: (LiveShopItem, Boolean) -> Unit,
    onRestockItem: (LiveShopItem, Int) -> Unit,
    onDeleteItem: (LiveShopItem) -> Unit,
    onBuyItem: (LiveShopItem, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0=All, 1=Photos, 2=Videos
    var showAddForm by remember { mutableStateOf(false) }
    var inspectedItem by remember { mutableStateOf<LiveShopItem?>(null) }

    var draftCaption by remember { mutableStateOf("") }
    var draftPin by remember { mutableStateOf(true) }
    var draftMediaType by remember { mutableStateOf("IMAGE") } // IMAGE, VIDEO
    var draftImageUri by remember { mutableStateOf<Uri?>(null) }
    var draftVideoUri by remember { mutableStateOf<Uri?>(null) }
    var draftVideoUrl by remember { mutableStateOf("") }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            draftImageUri = uri
            draftVideoUri = null
            draftVideoUrl = ""
            draftMediaType = "IMAGE"
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            draftVideoUri = uri
            draftImageUri = null
            draftVideoUrl = ""
            draftMediaType = "VIDEO"
        }
    }

    val photoItems = remember(items) { items.filter { it.mediaType != "VIDEO" } }
    val videoItems = remember(items) { items.filter { it.mediaType == "VIDEO" } }
    val visibleItems = remember(items, photoItems, videoItems, selectedTab) {
        when (selectedTab) {
            1 -> photoItems
            2 -> videoItems
            else -> items
        }
    }
    val rows = remember(visibleItems) { visibleItems.chunked(2) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = CrispWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = NeonCyan)
                    Text(
                        text = "LIVE Images & Videos",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CrispWhite
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("live_media_sheet_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close images and videos", tint = MistGray)
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ObsidianSurface,
                contentColor = NeonCyan,
                indicator = { tabPositions ->
                    SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = NeonCyan
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("All (${items.size})", maxLines = 1) },
                    modifier = Modifier.testTag("live_media_tab_all")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Photos (${photoItems.size})", maxLines = 1) },
                    modifier = Modifier.testTag("live_media_tab_photos")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Videos (${videoItems.size})", maxLines = 1) },
                    modifier = Modifier.testTag("live_media_tab_videos")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isHost) {
                    Button(
                        onClick = { showAddForm = !showAddForm },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (showAddForm) ObsidianElevated else NeonCyan
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("live_media_toggle_add_button")
                    ) {
                        Icon(
                            imageVector = if (showAddForm) Icons.Rounded.Close else Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (showAddForm) CrispWhite else Color.Black
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (showAddForm) "Cancel" else "Add Photo or Video",
                            color = if (showAddForm) CrispWhite else Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isHost && showAddForm) {
                    Surface(
                        color = ObsidianElevated,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(12.dp)
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        imagePicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("media_pick_photo_button")
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (draftMediaType == "IMAGE" && draftImageUri != null) "Change Photo" else "Pick Photo",
                                        color = if (draftMediaType == "IMAGE" && draftImageUri != null) SuccessMint else CrispWhite,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        videoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("media_pick_video_button")
                                ) {
                                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (draftMediaType == "VIDEO" && draftVideoUri != null) "Change Video" else "Pick Video",
                                        color = if (draftMediaType == "VIDEO" && (draftVideoUri != null || draftVideoUrl.isNotBlank())) NeonCyan else CrispWhite,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            when {
                                draftMediaType == "IMAGE" && draftImageUri != null -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(160.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(1.dp, SuccessMint.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                    ) {
                                        AsyncImage(
                                            model = draftImageUri,
                                            contentDescription = "Selected photo preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        IconButton(
                                            onClick = { draftImageUri = null },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.65f))
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove photo", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.68f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                                        ) {
                                            Text(
                                                text = "PHOTO READY",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                color = SuccessMint,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                draftMediaType == "VIDEO" && (draftVideoUri != null || draftVideoUrl.isNotBlank()) -> {
                                    val previewUrl = draftVideoUrl.trim().ifBlank { draftVideoUri?.toString().orEmpty() }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(160.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(1.dp, NeonCyan.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                    ) {
                                        ReelVideoPlayer(
                                            videoUrl = previewUrl,
                                            isActive = true,
                                            isPausedByUser = false,
                                            isMuted = true,
                                            accentColor = NeonCyan,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        IconButton(
                                            onClick = {
                                                draftVideoUri = null
                                                draftVideoUrl = ""
                                            },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.65f))
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove video", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.68f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                                        ) {
                                            Text(
                                                text = "VIDEO READY",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                color = NeonCyan,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (draftVideoUri == null && draftImageUri == null) {
                                OutlinedTextField(
                                    value = draftVideoUrl,
                                    onValueChange = {
                                        draftVideoUrl = it
                                        if (it.isNotBlank()) draftMediaType = "VIDEO"
                                    },
                                    placeholder = { Text("Or paste HTTPS video link", color = SubtleGray) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("live_media_video_url_input")
                                )
                            }

                            OutlinedTextField(
                                value = draftCaption,
                                onValueChange = { if (it.length <= 80) draftCaption = it },
                                placeholder = { Text("Caption or title (optional)", color = SubtleGray) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("live_media_caption_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Pin to small LIVE screen", style = MaterialTheme.typography.labelMedium, color = MistGray)
                                Switch(
                                    checked = draftPin,
                                    onCheckedChange = { draftPin = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = NeonCyan)
                                )
                            }

                            val hasImage = draftMediaType == "IMAGE" && draftImageUri != null
                            val hasVideo = draftMediaType == "VIDEO" && (draftVideoUri != null || draftVideoUrl.isNotBlank())
                            val canPost = (hasImage || hasVideo) && !isProcessing

                            Button(
                                enabled = canPost,
                                onClick = {
                                    val isVideoUpload = hasVideo
                                    val resolvedTitle = draftCaption.trim()
                                        .ifBlank { if (isVideoUpload) "Featured Video" else "Featured Photo" }
                                    onAddItem(
                                        resolvedTitle,
                                        "",
                                        "Media",
                                        if (isVideoUpload) "🎬" else "🖼️",
                                        1.0,
                                        1,
                                        draftPin,
                                        if (isVideoUpload) "VIDEO" else "IMAGE",
                                        if (hasImage) draftImageUri else null,
                                        if (hasVideo) draftVideoUri else null,
                                        if (hasVideo) draftVideoUrl.trim() else ""
                                    ) {
                                        draftCaption = ""
                                        draftImageUri = null
                                        draftVideoUri = null
                                        draftVideoUrl = ""
                                        draftMediaType = "IMAGE"
                                        showAddForm = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("live_media_post_button")
                            ) {
                                Text(
                                    text = if (isProcessing) "Posting…" else "Post to LIVE",
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (rows.isEmpty()) {
                        item {
                            Surface(
                                color = ObsidianElevated,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 28.dp, horizontal = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = when (selectedTab) {
                                            1 -> Icons.Rounded.Image
                                            2 -> Icons.Rounded.Videocam
                                            else -> Icons.Rounded.PhotoLibrary
                                        },
                                        contentDescription = null,
                                        tint = NeonCyan.copy(alpha = 0.8f),
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = when {
                                            isHost && selectedTab == 1 -> "No photos yet. Tap Add Photo or Video to share images."
                                            isHost && selectedTab == 2 -> "No videos yet. Tap Add Photo or Video to share clips."
                                            isHost -> "Add photos or videos to showcase right on your LIVE screen."
                                            selectedTab == 1 -> "No photos shared in this LIVE yet."
                                            selectedTab == 2 -> "No videos shared in this LIVE yet."
                                            else -> "No images or videos shared in this LIVE yet."
                                        },
                                        color = MistGray,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                    items(rows, key = { pair -> pair.joinToString("_") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { item ->
                                LiveMediaGridTile(
                                    item = item,
                                    isHost = isHost,
                                    onInspect = { inspectedItem = item },
                                    onPinToggle = { onPinItem(item, !item.isPinned) },
                                    onDelete = { onDeleteItem(item) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedItem?.let { item ->
        ShopItemShowcaseDialog(
            item = item,
            isHost = isHost,
            isProcessing = isProcessing,
            onPinToggle = {
                onPinItem(item, !item.isPinned)
                inspectedItem = null
            },
            onDelete = {
                onDeleteItem(item)
                inspectedItem = null
            },
            onDismiss = { inspectedItem = null }
        )
    }
}

@Composable
private fun LiveMediaGridTile(
    item: LiveShopItem,
    isHost: Boolean,
    onInspect: () -> Unit,
    onPinToggle: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVideo = item.mediaType == "VIDEO"
    val accent = if (isVideo) NeonCyan else SuccessMint

    Box(
        modifier = modifier
            .height(164.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (item.isPinned) 1.5.dp else 1.dp,
                color = if (item.isPinned) accent else ObsidianOutline,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onInspect)
            .testTag("live_media_tile_${item.id}")
    ) {
        ShopItemMediaBox(
            mediaType = item.mediaType,
            mediaDataBase64 = item.mediaDataBase64,
            emoji = item.emoji,
            accentHex = if (isVideo) "#00F0FF" else "#10B981",
            emojiFontSize = 36.sp,
            showVideoBadge = true,
            contentDescription = item.title,
            modifier = Modifier.fillMaxSize()
        )

        // Top badges & host quick actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.68f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = when {
                        item.isPinned -> "PINNED"
                        isVideo -> "VIDEO"
                        else -> "PHOTO"
                    },
                    color = accent,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            if (isHost) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .clickable(onClick = onPinToggle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = if (item.isPinned) "Unpin" else "Pin to LIVE",
                            tint = if (item.isPinned) accent else Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .clickable(onClick = onDelete),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Remove media",
                            tint = ErrorRed,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // Bottom caption scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f))
                    )
                )
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(
                text = item.title,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

