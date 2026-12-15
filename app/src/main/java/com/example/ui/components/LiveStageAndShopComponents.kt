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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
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
 * Small floating mini-shop screen pinned on the LIVE broadcast to sell items without leaving the stream.
 */
@Composable
fun LiveMiniShopCard(
    featuredItem: LiveShopItem?,
    totalItemsCount: Int,
    isHost: Boolean,
    isCollapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onOpenShop: () -> Unit,
    onQuickBuy: (LiveShopItem) -> Unit,
    onInspectItem: (LiveShopItem) -> Unit = { onOpenShop() },
    modifier: Modifier = Modifier
) {
    if (featuredItem == null) {
        if (!isHost) return
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ObsidianSurface.copy(alpha = 0.88f),
            modifier = modifier
                .border(1.dp, SuccessMint.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenShop)
                .testTag("live_mini_shop_empty_host_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Storefront,
                    contentDescription = "Sell items",
                    tint = SuccessMint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "+ Sell items",
                    style = MaterialTheme.typography.labelMedium,
                    color = CrispWhite,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        return
    }

    if (isCollapsed) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = ObsidianSurface.copy(alpha = 0.92f),
            shadowElevation = 6.dp,
            modifier = modifier
                .border(1.dp, SuccessMint.copy(alpha = 0.8f), RoundedCornerShape(999.dp))
                .clip(RoundedCornerShape(999.dp))
                .clickable(onClick = onToggleCollapse)
                .testTag("live_mini_shop_collapsed_pill")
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
                    accentHex = featuredItem.accentHex,
                    emojiFontSize = 12.sp,
                    showVideoBadge = false,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                )
                Text(
                    text = "$${"%,.2f".format(featuredItem.priceUsd)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SuccessMint,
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
                .width(196.dp)
                .border(1.2.dp, SuccessMint.copy(alpha = 0.78f), RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .clickable { onInspectItem(featuredItem) }
                .testTag("live_mini_shop_card")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Large Product Photo / Video Hero inside the floating mini-shop screen
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                ) {
                    ShopItemMediaBox(
                        mediaType = featuredItem.mediaType,
                        mediaDataBase64 = featuredItem.mediaDataBase64,
                        emoji = featuredItem.emoji,
                        accentHex = featuredItem.accentHex,
                        emojiFontSize = 40.sp,
                        showVideoBadge = true,
                        contentDescription = featuredItem.title,
                        modifier = Modifier.fillMaxSize()
                    )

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
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(SuccessMint)
                                )
                                Text(
                                    text = when {
                                        featuredItem.mediaType == "VIDEO" -> "VIDEO"
                                        featuredItem.isPinned -> "PINNED"
                                        else -> "SHOP"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                    color = if (featuredItem.mediaType == "VIDEO") NeonCyan else SuccessMint,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f))
                                .clickable(onClick = onToggleCollapse)
                                .testTag("live_mini_shop_collapse_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Minimize shop screen",
                                tint = CrispWhite,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = featuredItem.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = CrispWhite,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${featuredItem.stock} left • ${featuredItem.soldCount} sold",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (featuredItem.stock > 0) MistGray else ErrorRed,
                        maxLines = 1
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "$${"%,.2f".format(featuredItem.priceUsd)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = CrispWhite,
                                fontWeight = FontWeight.ExtraBold
                            )
                            if (totalItemsCount > 1) {
                                Text(
                                    text = "See all ($totalItemsCount)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = NeonCyan,
                                    modifier = Modifier.clickable(onClick = onOpenShop)
                                )
                            }
                        }

                        if (isHost) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SuccessMint.copy(alpha = 0.2f),
                                modifier = Modifier
                                    .border(1.dp, SuccessMint, RoundedCornerShape(10.dp))
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenShop)
                                    .testTag("live_mini_shop_manage_button")
                            ) {
                                Text(
                                    text = "Manage",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SuccessMint,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        } else {
                            val canBuy = featuredItem.inStock
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (canBuy) PulseCoral else ObsidianElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = canBuy) { onQuickBuy(featuredItem) }
                                    .testTag("live_mini_shop_buy_button")
                            ) {
                                Text(
                                    text = if (canBuy) "Buy" else "Sold",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (canBuy) Color.White else SubtleGray,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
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
 * Full LIVE Shop Bottom Sheet: list items, pin to mini-screen, restock, buy with Wallet USD, and inspect orders.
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
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddForm by remember { mutableStateOf(false) }
    var inspectedItem by remember { mutableStateOf<LiveShopItem?>(null) }

    var draftTitle by remember { mutableStateOf("") }
    var draftDesc by remember { mutableStateOf("") }
    var draftPrice by remember { mutableStateOf("") }
    var draftStock by remember { mutableStateOf("5") }
    var draftCategory by remember { mutableStateOf(LiveAndStoriesCatalog.shopCategories.first()) }
    var draftEmoji by remember { mutableStateOf(LiveAndStoriesCatalog.shopEmojiPresets.first()) }
    var draftPin by remember { mutableStateOf(true) }
    var draftMediaType by remember { mutableStateOf("IMAGE") } // IMAGE, VIDEO, EMOJI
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

    val totalRevenue = remember(orders) { orders.sumOf { it.totalUsd } }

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
                    Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = SuccessMint)
                    Text(
                        text = if (isHost) "LIVE Shop Manager" else "LIVE Shop",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CrispWhite
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = ObsidianElevated,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.border(1.dp, ObsidianOutline, RoundedCornerShape(999.dp))
                    ) {
                        Text(
                            text = if (isHost) "Sales $${"%,.2f".format(totalRevenue)}" else "Wallet $${"%,.2f".format(walletBalanceUsd)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuccessMint,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close shop sheet", tint = MistGray)
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ObsidianSurface,
                contentColor = SuccessMint,
                indicator = { tabPositions ->
                    SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = SuccessMint
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Items (${items.size})") },
                    modifier = Modifier.testTag("live_shop_tab_items")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Orders (${orders.size})") },
                    modifier = Modifier.testTag("live_shop_tab_orders")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedTab == 0) {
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
                                containerColor = if (showAddForm) ObsidianElevated else SuccessMint
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("live_shop_toggle_add_item")
                        ) {
                            Icon(
                                imageVector = if (showAddForm) Icons.Rounded.Close else Icons.Rounded.Add,
                                contentDescription = null,
                                tint = if (showAddForm) CrispWhite else Color.Black
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (showAddForm) "Cancel Listing" else "List Item for Sale",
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
                                .border(1.dp, SuccessMint.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .heightIn(max = 360.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Product Photo / Video Selector
                                Text(
                                    text = "Product Media (Photo or Video sells faster)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SuccessMint,
                                    fontWeight = FontWeight.Bold
                                )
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
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("shop_pick_photo_button")
                                    ) {
                                        Icon(Icons.Rounded.Image, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Photo", color = if (draftMediaType == "IMAGE" && draftImageUri != null) SuccessMint else CrispWhite, style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            videoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("shop_pick_video_button")
                                    ) {
                                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Video", color = if (draftMediaType == "VIDEO" && (draftVideoUri != null || draftVideoUrl.isNotBlank())) NeonCyan else CrispWhite, style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            draftImageUri = null
                                            draftVideoUri = null
                                            draftVideoUrl = ""
                                            draftMediaType = "EMOJI"
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("shop_pick_emoji_button")
                                    ) {
                                        Text(draftEmoji, fontSize = 15.sp)
                                    }
                                }

                                // Live Photo / Video Preview
                                when {
                                    draftMediaType == "IMAGE" && draftImageUri != null -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(128.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .border(1.dp, SuccessMint.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                        ) {
                                            AsyncImage(
                                                model = draftImageUri,
                                                contentDescription = "Selected product photo",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            IconButton(
                                                onClick = { draftImageUri = null },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.Black.copy(alpha = 0.65f))
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Remove photo", tint = Color.White, modifier = Modifier.size(16.dp))
                                            }
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                                            ) {
                                                Text("PHOTO READY", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = SuccessMint, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                    }
                                    draftMediaType == "VIDEO" && (draftVideoUri != null || draftVideoUrl.isNotBlank()) -> {
                                        val previewUrl = draftVideoUrl.trim().ifBlank { draftVideoUri?.toString().orEmpty() }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(128.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .border(1.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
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
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.Black.copy(alpha = 0.65f))
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Remove video", tint = Color.White, modifier = Modifier.size(16.dp))
                                            }
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                                            ) {
                                                Text("VIDEO READY", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = NeonCyan, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                    }
                                    draftMediaType == "EMOJI" -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            LiveAndStoriesCatalog.shopEmojiPresets.forEach { emoji ->
                                                val selected = draftEmoji == emoji
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (selected) SuccessMint.copy(alpha = 0.25f) else ObsidianSurface,
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .border(1.dp, if (selected) SuccessMint else ObsidianOutline, RoundedCornerShape(10.dp))
                                                        .clickable { draftEmoji = emoji }
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(text = emoji, fontSize = 18.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (draftMediaType == "VIDEO" && draftVideoUri == null) {
                                    OutlinedTextField(
                                        value = draftVideoUrl,
                                        onValueChange = { draftVideoUrl = it },
                                        placeholder = { Text("Or paste HTTPS product video URL", color = SubtleGray) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                OutlinedTextField(
                                    value = draftTitle,
                                    onValueChange = { if (it.length <= 80) draftTitle = it },
                                    placeholder = { Text("Item name (e.g., Hoodie, Headphones)", color = SubtleGray) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("live_shop_item_title_input")
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = draftPrice,
                                        onValueChange = { draftPrice = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                        placeholder = { Text("Price ($)", color = SubtleGray) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("live_shop_item_price_input")
                                    )
                                    OutlinedTextField(
                                        value = draftStock,
                                        onValueChange = { draftStock = it.filter { ch -> ch.isDigit() } },
                                        placeholder = { Text("Stock", color = SubtleGray) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(0.75f)
                                            .testTag("live_shop_item_stock_input")
                                    )
                                }

                                OutlinedTextField(
                                    value = draftDesc,
                                    onValueChange = { if (it.length <= 240) draftDesc = it },
                                    placeholder = { Text("Short description (optional)", color = SubtleGray) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(LiveAndStoriesCatalog.shopCategories) { cat ->
                                        FilterChip(
                                            selected = draftCategory == cat,
                                            onClick = { draftCategory = cat },
                                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = SuccessMint.copy(alpha = 0.24f),
                                                selectedLabelColor = SuccessMint
                                            )
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Pin to small LIVE screen", style = MaterialTheme.typography.labelMedium, color = MistGray)
                                    Switch(
                                        checked = draftPin,
                                        onCheckedChange = { draftPin = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = SuccessMint)
                                    )
                                }

                                val priceVal = draftPrice.toDoubleOrNull() ?: 0.0
                                val stockVal = draftStock.toIntOrNull() ?: 0
                                val canPublish = draftTitle.isNotBlank() && priceVal > 0.0 && stockVal > 0 && !isProcessing

                                Button(
                                    enabled = canPublish,
                                    onClick = {
                                        val effectiveType = when {
                                            draftMediaType == "IMAGE" && draftImageUri != null -> "IMAGE"
                                            draftMediaType == "VIDEO" && (draftVideoUri != null || draftVideoUrl.isNotBlank()) -> "VIDEO"
                                            else -> "EMOJI"
                                        }
                                        onAddItem(
                                            draftTitle,
                                            draftDesc,
                                            draftCategory,
                                            draftEmoji,
                                            priceVal,
                                            stockVal,
                                            draftPin,
                                            effectiveType,
                                            draftImageUri,
                                            draftVideoUri,
                                            draftVideoUrl
                                        ) {
                                            draftTitle = ""
                                            draftDesc = ""
                                            draftPrice = ""
                                            draftStock = "5"
                                            draftImageUri = null
                                            draftVideoUri = null
                                            draftVideoUrl = ""
                                            draftMediaType = "IMAGE"
                                            showAddForm = false
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("live_shop_publish_item_button")
                                ) {
                                    Text(
                                        text = if (isProcessing) "Listing…" else "Publish Item",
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
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (items.isEmpty()) {
                            item {
                                Text(
                                    text = if (isHost) "Add your first photo or video item above to show it in the LIVE mini-shop screen." else "The host hasn't listed any items yet.",
                                    color = MistGray,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(vertical = 20.dp)
                                )
                            }
                        }
                        items(items, key = { it.id }) { item ->
                            ShopItemCard(
                                item = item,
                                isHost = isHost,
                                isProcessing = isProcessing,
                                onInspect = { inspectedItem = item },
                                onPin = { onPinItem(item, !item.isPinned) },
                                onRestock = { newStock -> onRestockItem(item, newStock) },
                                onDelete = { onDeleteItem(item) },
                                onBuy = { qty -> onBuyItem(item, qty) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (orders.isEmpty()) {
                        item {
                            Text(
                                text = if (isHost) "No orders yet during this LIVE." else "You haven't bought any items in this LIVE yet.",
                                color = MistGray,
                                modifier = Modifier.padding(vertical = 20.dp)
                            )
                        }
                    }
                    items(orders, key = { it.id }) { order ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianElevated)
                                .border(1.dp, ObsidianOutline, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ShopItemMediaBox(
                                mediaType = if (order.itemMediaDataBase64.isNotBlank()) "IMAGE" else "EMOJI",
                                mediaDataBase64 = order.itemMediaDataBase64,
                                emoji = order.itemEmoji,
                                accentHex = "#10B981",
                                emojiFontSize = 20.sp,
                                showVideoBadge = false,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${order.quantity}× ${order.itemTitle}",
                                    color = CrispWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isHost) "Buyer: ${order.buyerName} • PAID" else "Status: PAID",
                                    color = MistGray,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Text(
                                text = "$${"%,.2f".format(order.totalUsd)}",
                                color = SuccessMint,
                                fontWeight = FontWeight.ExtraBold
                            )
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
            onBuy = { qty -> onBuyItem(item, qty) },
            onPinToggle = {
                onPinItem(item, !item.isPinned)
                inspectedItem = null
            },
            onRestock = { newStock ->
                onRestockItem(item, newStock)
                inspectedItem = null
            },
            onDismiss = { inspectedItem = null }
        )
    }
}

@Composable
private fun ShopItemCard(
    item: LiveShopItem,
    isHost: Boolean,
    isProcessing: Boolean,
    onInspect: () -> Unit,
    onPin: () -> Unit,
    onRestock: (Int) -> Unit,
    onDelete: () -> Unit,
    onBuy: (Int) -> Unit
) {
    var qty by remember(item.id, item.stock) { mutableIntStateOf(1) }

    Surface(
        color = ObsidianElevated,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (item.isPinned) SuccessMint else ObsidianOutline,
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onInspect)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShopItemMediaBox(
                    mediaType = item.mediaType,
                    mediaDataBase64 = item.mediaDataBase64,
                    emoji = item.emoji,
                    accentHex = item.accentHex,
                    emojiFontSize = 26.sp,
                    showVideoBadge = true,
                    contentDescription = item.title,
                    modifier = Modifier
                        .size(66.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, ObsidianOutline, RoundedCornerShape(14.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.title,
                            color = CrispWhite,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.isPinned) {
                            Surface(color = SuccessMint.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "PINNED",
                                    color = SuccessMint,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (item.description.isNotBlank()) {
                        Text(
                            text = item.description,
                            color = MistGray,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${item.category} • ${item.stock} left • ${item.soldCount} sold",
                        color = if (item.stock > 0) SubtleGray else ErrorRed,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Text(
                    text = "$${"%,.2f".format(item.priceUsd)}",
                    color = SuccessMint,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isHost) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = onPin,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Icon(Icons.Rounded.PushPin, contentDescription = null, tint = if (item.isPinned) SuccessMint else MistGray, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (item.isPinned) "Unpin" else "Pin", color = if (item.isPinned) SuccessMint else CrispWhite, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { onRestock(item.stock + 5) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("+5 Stock", color = NeonCyan, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove item", tint = ErrorRed, modifier = Modifier.size(18.dp))
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(ObsidianSurface)
                                .clickable(enabled = qty > 1) { qty-- },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity", tint = CrispWhite, modifier = Modifier.size(15.dp))
                        }
                        Text("$qty", color = CrispWhite, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(ObsidianSurface)
                                .clickable(enabled = qty < item.stock) { qty++ },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase quantity", tint = CrispWhite, modifier = Modifier.size(15.dp))
                        }
                    }
                    Button(
                        enabled = item.inStock && !isProcessing,
                        onClick = { onBuy(qty) },
                        colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("buy_item_${item.id}")
                    ) {
                        Text(
                            text = if (item.inStock) "Buy • $${"%,.2f".format(item.priceUsd * qty)}" else "Sold Out",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}
