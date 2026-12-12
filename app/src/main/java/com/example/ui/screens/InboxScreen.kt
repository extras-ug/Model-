package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.ChatConversation
import com.example.data.model.NotificationType
import com.example.data.model.PersonAccount
import com.example.data.model.Reel
import com.example.data.model.UiState
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.creatorFollowKey
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ActivityEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val reel: Reel? = null
)

@Composable
fun InboxScreen(
    reelsState: UiState<List<Reel>>,
    likedReelIds: Set<String>,
    savedReelIds: Set<String>,
    followingIds: Set<String>,
    currentUserId: String = "",
    people: List<PersonAccount> = emptyList(),
    conversations: List<ChatConversation> = emptyList(),
    notifications: List<AppNotification> = emptyList(),
    onSelectReel: (Reel) -> Unit,
    onOpenConversation: (ChatConversation) -> Unit = {},
    onStartChatWithUser: (PersonAccount) -> Unit = {},
    onMarkNotificationRead: (String) -> Unit = {},
    onMarkAllNotificationsRead: () -> Unit = {},
    onDeleteNotification: (String) -> Unit = {},
    onOpenConversationById: (String) -> Unit = {},
    onOpenServices: () -> Unit = {},
    initialTab: Int = 0
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var searchQuery by remember { mutableStateOf("") }
    var showNewChatPicker by remember { mutableStateOf(false) }

    val allReels = (reelsState as? UiState.Success)?.data ?: emptyList()
    val unreadChats = remember(conversations, currentUserId) {
        conversations.sumOf { it.unreadCountFor(currentUserId).toInt() }
    }
    val unreadAlerts = remember(notifications) {
        notifications.count { !it.isRead }
    }

    val filteredConversations = remember(conversations, searchQuery, currentUserId) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) conversations
        else conversations.filter { conv ->
            conv.otherName(currentUserId).lowercase().contains(q) ||
                conv.otherHandle(currentUserId).lowercase().contains(q) ||
                conv.lastMessage.lowercase().contains(q)
        }
    }

    val chattableUsers = remember(people, currentUserId) {
        people.filter { !it.isTreasury && it.ownerUid.isNotBlank() && it.ownerUid != currentUserId }
    }

    val activityEntries = remember(allReels, likedReelIds, savedReelIds, followingIds) {
        buildList {
            allReels.filter { likedReelIds.contains(it.id) }.forEach { reel ->
                add(
                    ActivityEntry(
                        id = "like_${reel.id}",
                        title = "You liked ${reel.creatorHandle}'s reel",
                        subtitle = reel.caption.ifBlank { reel.soundTitle },
                        icon = Icons.Rounded.Favorite,
                        tint = PulseCoral,
                        reel = reel
                    )
                )
            }
            allReels.filter { savedReelIds.contains(it.id) }.forEach { reel ->
                add(
                    ActivityEntry(
                        id = "save_${reel.id}",
                        title = "Saved ${reel.creatorHandle}'s clip",
                        subtitle = reel.soundTitle,
                        icon = Icons.Rounded.Bookmark,
                        tint = WarningAmber,
                        reel = reel
                    )
                )
            }
            allReels
                .distinctBy { it.creatorFollowKey() }
                .filter { followingIds.contains(it.creatorFollowKey()) }
                .forEach { reel ->
                    add(
                        ActivityEntry(
                            id = "follow_${reel.creatorFollowKey()}",
                            title = "Following ${reel.creatorHandle}",
                            subtitle = "${reel.creatorName} • Latest reels appear in Following",
                            icon = Icons.Rounded.PersonAdd,
                            tint = NeonCyan,
                            reel = reel
                        )
                    )
                }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 56.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (selectedTab) {
                        0 -> "Chats"
                        1 -> "Notifications"
                        else -> "Activity"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                if (selectedTab == 1 && unreadAlerts > 0) {
                    TextButton(
                        onClick = onMarkAllNotificationsRead,
                        modifier = Modifier.testTag("mark_all_notifications_read")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MarkChatRead,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Read all", color = NeonCyan, maxLines = 1)
                    }
                }
            }

            // Tabs: Chats / Alerts / Activity
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ObsidianBlack,
                contentColor = Color.White,
                indicator = { positions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(positions[selectedTab]),
                        color = if (selectedTab == 0) SuccessMint else NeonCyan
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text("Chats", maxLines = 1)
                            if (unreadChats > 0) {
                                UnreadBadgePill(unreadChats, SuccessMint, Color.Black)
                            }
                        }
                    },
                    modifier = Modifier.testTag("inbox_tab_chats")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text("Alerts", maxLines = 1)
                            if (unreadAlerts > 0) {
                                UnreadBadgePill(unreadAlerts, PulseCoral, Color.White)
                            }
                        }
                    },
                    modifier = Modifier.testTag("inbox_tab_alerts")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Activity", maxLines = 1) },
                    modifier = Modifier.testTag("inbox_tab_activity")
                )
            }

            when (selectedTab) {
                0 -> {
                    // WhatsApp-style Chats Tab
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search chats…", color = MistGray) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MistGray) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = MistGray)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ObsidianSurface,
                            unfocusedContainerColor = ObsidianSurface,
                            focusedBorderColor = SuccessMint,
                            unfocusedBorderColor = ObsidianOutline,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("chats_search_input")
                    )

                    if (filteredConversations.isEmpty()) {
                        EmptyTabState(
                            icon = Icons.Rounded.ChatBubble,
                            tint = SuccessMint,
                            title = "No messages yet",
                            subtitle = "Tap the + button to start a real-time chat with any registered user."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredConversations, key = { it.id }) { conv ->
                                ConversationRow(
                                    conversation = conv,
                                    currentUserId = currentUserId,
                                    onClick = { onOpenConversation(conv) }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    // Real-time Notifications Tab
                    if (notifications.isEmpty()) {
                        EmptyTabState(
                            icon = Icons.Rounded.Notifications,
                            tint = NeonCyan,
                            title = "You're all caught up",
                            subtitle = "Likes, comments, messages, and money transfers will show up here in real time."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(notifications, key = { it.id }) { notif ->
                                NotificationRow(
                                    notification = notif,
                                    onClick = {
                                        if (!notif.isRead) onMarkNotificationRead(notif.id)
                                        when (notif.type) {
                                            NotificationType.MESSAGE -> {
                                                if (notif.targetId.isNotBlank()) {
                                                    selectedTab = 0
                                                    onOpenConversationById(notif.targetId)
                                                }
                                            }
                                            NotificationType.LIKE,
                                            NotificationType.COMMENT -> {
                                                val target = allReels.firstOrNull { it.id == notif.targetId }
                                                if (target != null) onSelectReel(target)
                                            }
                                            NotificationType.PAYMENT,
                                            NotificationType.DISBURSEMENT -> onOpenServices()
                                            else -> Unit
                                        }
                                    },
                                    onDelete = { onDeleteNotification(notif.id) }
                                )
                            }
                        }
                    }
                }

                else -> {
                    // Activity Tab
                    if (activityEntries.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_reels_1796826358507),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(140.dp)
                                    .clip(RoundedCornerShape(24.dp))
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Likes, saves, and follows will appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MistGray,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(activityEntries, key = { it.id }) { entry ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = ObsidianSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(enabled = entry.reel != null) {
                                            entry.reel?.let(onSelectReel)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(entry.tint.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = entry.icon,
                                                contentDescription = null,
                                                tint = entry.tint
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = entry.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MistGray,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (entry.reel != null) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Open reel",
                                                tint = MistGray
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // New Chat FAB (WhatsApp-style)
        if (selectedTab == 0) {
            FloatingActionButton(
                onClick = { showNewChatPicker = true },
                containerColor = SuccessMint,
                contentColor = Color.Black,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("new_chat_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChatBubble,
                    contentDescription = "Start new chat"
                )
            }
        }
    }

    if (showNewChatPicker) {
        var userSearch by remember { mutableStateOf("") }
        val filteredUsers = remember(chattableUsers, userSearch) {
            val q = userSearch.trim().lowercase()
            if (q.isEmpty()) chattableUsers
            else chattableUsers.filter { u ->
                u.name.lowercase().contains(q) ||
                    u.handle.lowercase().contains(q) ||
                    u.accountNumber.lowercase().contains(q)
            }
        }
        AlertDialog(
            onDismissRequest = { showNewChatPicker = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            title = { Text("New Chat", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = userSearch,
                        onValueChange = { userSearch = it },
                        placeholder = { Text("Name, @handle, or ID", color = MistGray) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filteredUsers.isEmpty()) {
                        Text(
                            text = "No other registered users found yet. Invite someone to sign in with Google to start chatting.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistGray,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filteredUsers, key = { it.id }) { user ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ObsidianElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showNewChatPicker = false
                                            onStartChatWithUser(user)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Brush.linearGradient(listOf(NeonCyan, SuccessMint))),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = user.name.firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                                                color = Color.Black,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = user.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${user.handle} • ID ${user.accountNumber}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MistGray,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewChatPicker = false }) {
                    Text("Close", color = MistGray)
                }
            }
        )
    }
}

@Composable
private fun ConversationRow(
    conversation: ChatConversation,
    currentUserId: String,
    onClick: () -> Unit
) {
    val name = conversation.otherName(currentUserId)
    val unread = conversation.unreadCountFor(currentUserId)
    val isLastMine = conversation.lastMessageSenderId == currentUserId
    val timeLabel = remember(conversation.lastMessageAt) { formatShortTime(conversation.lastMessageAt) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (unread > 0) SuccessMint.copy(alpha = 0.5f) else ObsidianOutline,
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(SuccessMint, NeonCyan))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "E",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unread > 0) SuccessMint else MistGray
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isLastMine && conversation.lastMessage.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier
                                .size(14.dp)
                                .padding(end = 3.dp)
                        )
                    }
                    Text(
                        text = conversation.lastMessage.ifBlank { "Tap to say hello" },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (unread > 0) Color.White else MistGray,
                        fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (unread > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        UnreadBadgePill(unread.toInt(), SuccessMint, Color.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    notification: AppNotification,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val (icon, tint) = when (notification.type) {
        NotificationType.LIKE -> Icons.Rounded.Favorite to PulseCoral
        NotificationType.COMMENT -> Icons.Rounded.RateReview to NeonCyan
        NotificationType.FOLLOW -> Icons.Rounded.PersonAdd to NeonCyan
        NotificationType.MESSAGE -> Icons.Rounded.ChatBubble to SuccessMint
        NotificationType.PAYMENT,
        NotificationType.DISBURSEMENT -> Icons.Rounded.AccountBalanceWallet to WarningAmber
        NotificationType.SYSTEM -> Icons.Rounded.Notifications to MistGray
    }
    val timeLabel = remember(notification.createdAt) { formatShortTime(notification.createdAt) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (notification.isRead) ObsidianSurface else ObsidianElevated,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (notification.isRead) ObsidianOutline else tint.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = notification.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = if (notification.isRead) FontWeight.Medium else FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MistGray
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = notification.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete notification",
                    tint = MistGray,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyTabState(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(30.dp))
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MistGray,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun UnreadBadgePill(count: Int, bg: Color, fg: Color) {
    Surface(shape = CircleShape, color = bg) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

private fun formatShortTime(millis: Long): String {
    if (millis <= 0L) return ""
    val now = System.currentTimeMillis()
    val diff = now - millis
    return when {
        diff < 60_000L -> "now"
        diff < 86_400_000L -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
    }
}
