package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.ChatConversation
import com.example.data.model.LiveStream
import com.example.data.model.NotificationType
import com.example.data.model.PersonAccount
import com.example.data.model.Reel
import com.example.data.model.SavedContact
import com.example.data.model.StoryGroup
import com.example.data.model.UiState
import com.example.data.model.UserLookupEntry
import com.example.data.model.UserLookupResult
import com.example.data.model.UserLookupStatus
import com.example.data.repository.ContactsHelper
import com.example.data.repository.UserLookupHelper
import com.example.ui.components.AddEditContactSheet
import com.example.ui.components.ContactsDirectoryMemberRow
import com.example.ui.components.CreateChannelDialog
import com.example.ui.components.CreateGroupDialog
import com.example.ui.components.LookupResultCard
import com.example.ui.components.MyDiscoverabilitySheet
import com.example.ui.components.QuickContactActionRow
import com.example.ui.components.RegistrationTickBadge
import com.example.ui.components.SavedContactRow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRed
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
import kotlinx.coroutines.delay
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
    myDisplayName: String = "",
    myHandle: String = "",
    myAccountNumber: String = "",
    myLookupPhone: String = "",
    people: List<PersonAccount> = emptyList(),
    contacts: List<SavedContact> = emptyList(),
    userLookupEntries: List<UserLookupEntry> = emptyList(),
    conversations: List<ChatConversation> = emptyList(),
    publicChannels: List<ChatConversation> = emptyList(),
    notifications: List<AppNotification> = emptyList(),
    onSelectReel: (Reel) -> Unit,
    onOpenConversation: (ChatConversation) -> Unit = {},
    onCreateGroup: (title: String, description: String, members: List<PersonAccount>) -> Unit = { _, _, _ -> },
    onCreateChannel: (title: String, description: String, isPublic: Boolean) -> Unit = { _, _, _ -> },
    onJoinChannel: (ChatConversation) -> Unit = {},
    onStartChatWithUser: (PersonAccount) -> Unit = {},
    onStartChatWithContact: (SavedContact) -> Unit = {},
    onStartCallWithContact: (SavedContact, String) -> Unit = { _, _ -> },
    onSaveContact: (SavedContact) -> Unit = {},
    onSavePersonAsContact: (PersonAccount) -> Unit = {},
    onSaveLookupResult: (UserLookupResult) -> Unit = {},
    onStartChatWithLookupResult: (UserLookupResult) -> Unit = {},
    onStartCallWithLookupResult: (UserLookupResult, String) -> Unit = { _, _ -> },
    onVerifyLookupLive: (suspend (String) -> UserLookupResult)? = null,
    onRegisterLookupPhone: (String) -> Unit = {},
    onToggleContactFavorite: (SavedContact) -> Unit = {},
    onDeleteContact: (String) -> Unit = {},
    onSyncDeviceContacts: () -> Unit = {},
    isAutoSyncingContacts: Boolean = false,
    autoSyncSummary: String = "",
    onMarkNotificationRead: (String) -> Unit = {},
    onMarkAllNotificationsRead: () -> Unit = {},
    onDeleteNotification: (String) -> Unit = {},
    onOpenConversationById: (String) -> Unit = {},
    onOpenServices: () -> Unit = {},
    initialTab: Int = 0,
    showAddUserDirectory: Boolean = false,
    onShowAddUserDirectoryChange: (Boolean) -> Unit = {},
    storyGroups: List<StoryGroup> = emptyList(),
    activeLiveStreams: List<LiveStream> = emptyList(),
    onAddStoryClick: () -> Unit = {},
    onOpenStoryGroup: (StoryGroup) -> Unit = {},
    onOpenLiveStream: (LiveStream) -> Unit = {},
    onGoLiveClick: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var searchQuery by remember { mutableStateOf("") }
    var addUserQuery by remember { mutableStateOf("") }
    var contactFilterMode by remember { mutableIntStateOf(0) } // 0=All, 1=Registered, 2=Not registered, 3=Favorites
    var chatCategory by remember { mutableIntStateOf(0) } // 0=All, 1=Direct, 2=Groups, 3=Channels, 4=Unread
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showCreateChannelDialog by remember { mutableStateOf(false) }
    var showNewChatPicker by remember { mutableStateOf(false) }
    var showAddContactSheet by remember { mutableStateOf(false) }
    var showMyLookupSheet by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<SavedContact?>(null) }

    LaunchedEffect(showAddUserDirectory) {
        if (!showAddUserDirectory) {
            contactFilterMode = 0
        }
    }
    var hasContactsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasContactsPermission = granted
        if (granted) {
            onSyncDeviceContacts()
        } else {
            Toast.makeText(context, "Allow contacts access for automatic contact matching", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(hasContactsPermission) {
        if (hasContactsPermission) {
            onSyncDeviceContacts()
        } else {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    val allReels = (reelsState as? UiState.Success)?.data ?: emptyList()
    val unreadChats = remember(conversations, currentUserId) {
        conversations.sumOf { it.unreadCountFor(currentUserId).toInt() }
    }

    val filteredConversations = remember(conversations, searchQuery, currentUserId, chatCategory) {
        val q = searchQuery.trim().lowercase()
        conversations
            .filter { conv ->
                when (chatCategory) {
                    1 -> !conv.isGroup && !conv.isChannel
                    2 -> conv.isGroup
                    3 -> conv.isChannel
                    4 -> conv.unreadCountFor(currentUserId) > 0
                    else -> true
                }
            }
            .filter { conv ->
                q.isEmpty() ||
                    conv.otherName(currentUserId).lowercase().contains(q) ||
                    conv.otherHandle(currentUserId).lowercase().contains(q) ||
                    conv.lastMessage.lowercase().contains(q)
            }
    }

    val discoverableChannels = remember(publicChannels, conversations, searchQuery) {
        val joinedIds = conversations.map { it.id }.toSet()
        val q = searchQuery.trim().lowercase()
        publicChannels
            .filter { it.id !in joinedIds }
            .filter { ch ->
                q.isEmpty() ||
                    ch.title.lowercase().contains(q) ||
                    ch.description.lowercase().contains(q)
            }
    }

    val chattableUsers = remember(people, currentUserId) {
        people.filter { !it.isTreasury && it.ownerUid.isNotBlank() && it.ownerUid != currentUserId }
    }

    // Live-resolve every saved/synced contact against the latest lookup table & member directory
    val liveContacts = remember(contacts, userLookupEntries, people, currentUserId) {
        contacts.map { c ->
            UserLookupHelper.upgradeContactIfRegistered(
                contact = c,
                entries = userLookupEntries,
                people = people,
                myUid = currentUserId
            ) ?: c
        }
    }

    val savedLinkedUids = remember(liveContacts) {
        liveContacts.mapNotNull { it.linkedUid.takeIf { id -> id.isNotBlank() } }.toSet()
    }

    // Merge all registered VibeReel lookup entries not already in people or saved contacts
    val lookupOnlyRegisteredUsers = remember(userLookupEntries, chattableUsers, savedLinkedUids, currentUserId) {
        val peopleUids = chattableUsers.map { it.ownerUid }.toSet()
        userLookupEntries
            .filter { it.ownerUid.isNotBlank() && it.ownerUid != currentUserId && it.ownerUid != "ELIJAH_TREASURY" }
            .filter { it.ownerUid !in peopleUids && it.ownerUid !in savedLinkedUids }
            .distinctBy { it.ownerUid }
            .map { entry ->
                PersonAccount(
                    id = entry.ownerUid,
                    ownerUid = entry.ownerUid,
                    name = entry.displayName.ifBlank { entry.handle.ifBlank { "Member" } },
                    handle = entry.handle.ifBlank { "@zr" },
                    accountNumber = entry.accountNumber
                )
            }
    }

    val allDirectoryUsers = remember(chattableUsers, lookupOnlyRegisteredUsers) {
        (chattableUsers + lookupOnlyRegisteredUsers).distinctBy { it.ownerUid }
    }

    val unsavedDirectoryUsersAll = remember(allDirectoryUsers, savedLinkedUids) {
        allDirectoryUsers.filter { !savedLinkedUids.contains(it.ownerUid) }
    }

    val totalRegisteredCount = remember(liveContacts, unsavedDirectoryUsersAll) {
        liveContacts.count { it.isOnVibeReel } + unsavedDirectoryUsersAll.size
    }
    val totalUnregisteredCount = remember(liveContacts) {
        liveContacts.count { !it.isOnVibeReel }
    }
    val totalFavoritesCount = remember(liveContacts) {
        liveContacts.count { it.isFavorite }
    }
    val totalAllContactsCount = remember(liveContacts, unsavedDirectoryUsersAll) {
        liveContacts.size + unsavedDirectoryUsersAll.size
    }

    val filteredContacts = remember(liveContacts, addUserQuery, contactFilterMode) {
        val q = addUserQuery.trim().lowercase()
        liveContacts
            .filter { c ->
                when (contactFilterMode) {
                    1 -> c.isOnVibeReel
                    2 -> !c.isOnVibeReel
                    3 -> c.isFavorite
                    else -> true
                }
            }
            .filter { c ->
                q.isEmpty() ||
                    c.displayName.lowercase().contains(q) ||
                    c.phoneNumber.lowercase().contains(q) ||
                    c.handle.lowercase().contains(q) ||
                    c.accountNumber.lowercase().contains(q)
            }
            .sortedWith(
                compareByDescending<SavedContact> { it.isFavorite }
                    .thenByDescending { it.isOnVibeReel }
                    .thenBy { it.displayName.lowercase() }
            )
    }

    val contactLookupLocal = remember(addUserQuery, userLookupEntries, people, currentUserId) {
        val q = addUserQuery.trim()
        if (!UserLookupHelper.isLookupStyleQuery(q)) null
        else UserLookupHelper.lookupQuery(q, userLookupEntries, people, currentUserId)
    }
    var contactLookupLive by remember { mutableStateOf<UserLookupResult?>(null) }
    var isContactLookupChecking by remember { mutableStateOf(false) }
    LaunchedEffect(addUserQuery, contactLookupLocal?.status) {
        contactLookupLive = null
        val q = addUserQuery.trim()
        if (onVerifyLookupLive != null && UserLookupHelper.isLookupStyleQuery(q) && contactLookupLocal?.isRegistered != true) {
            isContactLookupChecking = true
            delay(300L)
            val checked = runCatching { onVerifyLookupLive(q) }.getOrNull()
            if (checked != null && checked.isRegistered) {
                contactLookupLive = checked
            }
            isContactLookupChecking = false
        } else {
            isContactLookupChecking = false
        }
    }
    val effectiveContactLookup = if (contactLookupLive?.isRegistered == true) contactLookupLive else contactLookupLocal

    val unsavedDirectoryUsers = remember(unsavedDirectoryUsersAll, addUserQuery, contactFilterMode) {
        if (contactFilterMode == 2 || contactFilterMode == 3) {
            emptyList()
        } else {
            val q = addUserQuery.trim().lowercase()
            unsavedDirectoryUsersAll.filter { u ->
                q.isEmpty() ||
                    u.name.lowercase().contains(q) ||
                    u.handle.lowercase().contains(q) ||
                    u.accountNumber.lowercase().contains(q)
            }
        }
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
                    .padding(start = 60.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        selectedTab == 0 && showAddUserDirectory -> "Add user"
                        selectedTab == 0 -> "Chats"
                        else -> "Activity"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                if (selectedTab == 0 && !showAddUserDirectory) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = SuccessMint.copy(alpha = 0.16f),
                        modifier = Modifier
                            .border(1.dp, SuccessMint.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                contactFilterMode = 0
                                onShowAddUserDirectoryChange(true)
                            }
                            .testTag("open_add_user_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = null,
                                tint = SuccessMint,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Add user",
                                style = MaterialTheme.typography.labelMedium,
                                color = SuccessMint,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Tabs: Chats / Activity (hidden inside Add user so registered/unregistered list has its own focused view)
            if (!(selectedTab == 0 && showAddUserDirectory)) {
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
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Chats", maxLines = 1, style = MaterialTheme.typography.labelMedium)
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
                    text = { Text("Activity", maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("inbox_tab_activity")
                )
            }
            }

            when (selectedTab) {
                0 -> {
                    if (!showAddUserDirectory) {
                        // Clean Chats view: Status & Stories strip + conversations only; registered/unregistered list stays inside Add user
                        Column(modifier = Modifier.fillMaxSize()) {
                            StoriesAndLiveStrip(
                                storyGroups = storyGroups,
                                activeLiveStreams = activeLiveStreams,
                                myDisplayName = myDisplayName.ifBlank { "Me" },
                                currentUserId = currentUserId,
                                onAddStoryClick = onAddStoryClick,
                                onOpenStoryGroup = onOpenStoryGroup,
                                onOpenLiveStream = onOpenLiveStream,
                                onGoLiveClick = onGoLiveClick
                            )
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

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                item {
                                    FilterChip(
                                        selected = chatCategory == 0,
                                        onClick = { chatCategory = 0 },
                                        label = { Text("All (${conversations.size})") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SuccessMint.copy(alpha = 0.22f),
                                            selectedLabelColor = Color.White,
                                            containerColor = ObsidianSurface,
                                            labelColor = MistGray
                                        ),
                                        modifier = Modifier.testTag("chats_filter_all")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = chatCategory == 4,
                                        onClick = { chatCategory = 4 },
                                        label = {
                                            Text(if (unreadChats > 0) "Unread ($unreadChats)" else "Unread")
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF00A884).copy(alpha = 0.28f),
                                            selectedLabelColor = Color.White,
                                            containerColor = ObsidianSurface,
                                            labelColor = if (unreadChats > 0) SuccessMint else MistGray
                                        ),
                                        modifier = Modifier.testTag("chats_filter_unread")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = chatCategory == 1,
                                        onClick = { chatCategory = 1 },
                                        label = { Text("Direct") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SuccessMint.copy(alpha = 0.22f),
                                            selectedLabelColor = Color.White,
                                            containerColor = ObsidianSurface,
                                            labelColor = MistGray
                                        ),
                                        modifier = Modifier.testTag("chats_filter_direct")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = chatCategory == 2,
                                        onClick = { chatCategory = 2 },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Groups, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text("Groups (${conversations.count { it.isGroup }})") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ElectricViolet.copy(alpha = 0.24f),
                                            selectedLabelColor = Color.White,
                                            containerColor = ObsidianSurface,
                                            labelColor = MistGray
                                        ),
                                        modifier = Modifier.testTag("chats_filter_groups")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = chatCategory == 3,
                                        onClick = { chatCategory = 3 },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text("Channels (${conversations.count { it.isChannel }})") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                                            selectedLabelColor = Color.White,
                                            containerColor = ObsidianSurface,
                                            labelColor = MistGray
                                        ),
                                        modifier = Modifier.testTag("chats_filter_channels")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = false,
                                        onClick = { showCreateGroupDialog = true },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Groups, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text("+ Group") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = ElectricViolet.copy(alpha = 0.14f),
                                            labelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("new_group_chip")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = false,
                                        onClick = { showCreateChannelDialog = true },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text("+ Channel") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = NeonCyan.copy(alpha = 0.14f),
                                            labelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("new_channel_chip")
                                    )
                                }
                            }

                            if (filteredConversations.isEmpty() && (chatCategory != 3 || discoverableChannels.isEmpty())) {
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
                                            .background(SuccessMint.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ChatBubble,
                                            contentDescription = null,
                                            tint = SuccessMint,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = "No messages yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Tap Add user to view registered and unregistered contacts and start chatting.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MistGray,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = SuccessMint,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                contactFilterMode = 0
                                                onShowAddUserDirectoryChange(true)
                                            }
                                            .testTag("empty_chats_add_user_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PersonAdd,
                                                contentDescription = null,
                                                tint = Color.Black,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Add user",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.Black,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                                    verticalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    items(filteredConversations, key = { "conv_${it.id}" }) { conv ->
                                        ConversationRow(
                                            conversation = conv,
                                            currentUserId = currentUserId,
                                            onClick = { onOpenConversation(conv) }
                                        )
                                    }
                                    if (chatCategory == 3 && discoverableChannels.isNotEmpty()) {
                                        item(key = "discover_channels_header") {
                                            Text(
                                                text = "Discover Public Channels (${discoverableChannels.size})",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = NeonCyan,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(top = 10.dp, start = 4.dp)
                                            )
                                        }
                                        items(discoverableChannels, key = { "pub_ch_${it.id}" }) { channel ->
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = ObsidianSurface,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .border(1.dp, NeonCyan.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .clip(CircleShape)
                                                            .background(NeonCyan.copy(alpha = 0.18f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Campaign,
                                                            contentDescription = "Public channel",
                                                            tint = NeonCyan
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = channel.title.ifBlank { "Channel" },
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = Color.White,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = channel.description.ifBlank { "${channel.participantUids.size} subscribers" },
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MistGray,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    TextButton(
                                                        onClick = { onJoinChannel(channel) },
                                                        modifier = Modifier.testTag("join_channel_${channel.id}")
                                                    ) {
                                                        Text("Join", color = NeonCyan, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Add User view: shows registered (green) and unregistered (red) lists only when adding a user
                        val savedOnApp = remember(filteredContacts) { filteredContacts.filter { it.isOnVibeReel } }
                        val savedToInvite = remember(filteredContacts) { filteredContacts.filter { !it.isOnVibeReel } }
                        LazyColumn(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "add_user_search") {
                                OutlinedTextField(
                                    value = addUserQuery,
                                    onValueChange = { addUserQuery = it },
                                    placeholder = { Text("Check name, phone, ID, or @handle…", color = MistGray) },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MistGray) },
                                    trailingIcon = {
                                        if (addUserQuery.isNotEmpty()) {
                                            IconButton(onClick = { addUserQuery = "" }) {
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
                                        .testTag("add_user_search_input")
                                )
                            }

                            if (effectiveContactLookup != null) {
                                item(key = "contacts_live_lookup_card") {
                                    val hitUid = effectiveContactLookup.entry?.ownerUid.orEmpty()
                                    LookupResultCard(
                                        result = effectiveContactLookup,
                                        isAlreadySaved = hitUid.isNotBlank() && savedLinkedUids.contains(hitUid),
                                        isChecking = isContactLookupChecking,
                                        onAddRegistered = {
                                            onSaveLookupResult(effectiveContactLookup)
                                        },
                                        onChat = {
                                            onShowAddUserDirectoryChange(false)
                                            onStartChatWithLookupResult(effectiveContactLookup)
                                        },
                                        onAudioCall = {
                                            onShowAddUserDirectoryChange(false)
                                            onStartCallWithLookupResult(effectiveContactLookup, "AUDIO")
                                        },
                                        onVideoCall = {
                                            onShowAddUserDirectoryChange(false)
                                            onStartCallWithLookupResult(effectiveContactLookup, "VIDEO")
                                        },
                                        onSaveUnregistered = {
                                            editingContact = SavedContact(
                                                displayName = "",
                                                phoneNumber = if (effectiveContactLookup.query.startsWith("@")) "" else effectiveContactLookup.query,
                                                handle = if (effectiveContactLookup.query.startsWith("@")) effectiveContactLookup.query else ""
                                            )
                                            showAddContactSheet = true
                                        },
                                        onInvite = {
                                            ContactsHelper.shareInvite(context, effectiveContactLookup.query)
                                        }
                                    )
                                }
                            }

                            item(key = "contacts_filter_chips") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    item {
                                        FilterChip(
                                            selected = contactFilterMode == 0,
                                            onClick = { contactFilterMode = 0 },
                                            label = { Text("All ($totalAllContactsCount)") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                                                selectedLabelColor = Color.White,
                                                containerColor = ObsidianSurface,
                                                labelColor = MistGray
                                            ),
                                            modifier = Modifier.testTag("contacts_filter_all")
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = contactFilterMode == 1,
                                            onClick = { contactFilterMode = 1 },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(16.dp))
                                            },
                                            label = { Text("Registered ($totalRegisteredCount)") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = SuccessMint.copy(alpha = 0.22f),
                                                selectedLabelColor = Color.White,
                                                containerColor = ObsidianSurface,
                                                labelColor = SuccessMint
                                            ),
                                            modifier = Modifier.testTag("contacts_filter_registered")
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = contactFilterMode == 2,
                                            onClick = { contactFilterMode = 2 },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.Cancel, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(16.dp))
                                            },
                                            label = { Text("Not registered ($totalUnregisteredCount)") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ErrorRed.copy(alpha = 0.22f),
                                                selectedLabelColor = Color.White,
                                                containerColor = ObsidianSurface,
                                                labelColor = ErrorRed
                                            ),
                                            modifier = Modifier.testTag("contacts_filter_unregistered")
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = contactFilterMode == 3,
                                            onClick = { contactFilterMode = 3 },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.Star, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                                            },
                                            label = { Text("Favorites ($totalFavoritesCount)") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = WarningAmber.copy(alpha = 0.22f),
                                                selectedLabelColor = Color.White,
                                                containerColor = ObsidianSurface,
                                                labelColor = WarningAmber
                                            ),
                                            modifier = Modifier.testTag("contacts_filter_favorites")
                                        )
                                    }
                                }
                            }

                            item(key = "contacts_auto_status") {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = ObsidianSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(0.8.dp, ObsidianOutline, RoundedCornerShape(16.dp))
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                        QuickContactActionRow(
                                            icon = Icons.Rounded.VerifiedUser,
                                            tint = SuccessMint,
                                            title = if (myAccountNumber.isNotBlank()) "My ID: $myAccountNumber" else "My ZR AH ID & phone",
                                            subtitle = if (myLookupPhone.isNotBlank()) {
                                                "Phone: $myLookupPhone • Friends see green tick"
                                            } else {
                                                "Tap to set your phone number for green-tick lookup"
                                            },
                                            testTag = "quick_my_lookup_row",
                                            onClick = { showMyLookupSheet = true }
                                        )
                                        QuickContactActionRow(
                                            icon = Icons.Rounded.Sync,
                                            tint = if (hasContactsPermission) NeonCyan else WarningAmber,
                                            title = when {
                                                isAutoSyncingContacts -> "Auto-syncing contacts…"
                                                hasContactsPermission -> "Automatic sync active"
                                                else -> "Enable automatic contact sync"
                                            },
                                            subtitle = when {
                                                autoSyncSummary.isNotBlank() -> autoSyncSummary
                                                hasContactsPermission -> "Phone contacts & green/red ticks update automatically"
                                                else -> "Tap to grant permission for automatic matching"
                                            },
                                            testTag = "auto_sync_status_row",
                                            onClick = {
                                                if (!hasContactsPermission) {
                                                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            if (savedOnApp.isNotEmpty()) {
                                item(key = "section_saved_on_app") {
                                    Text(
                                        text = "Contacts on ZR AH (${savedOnApp.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SuccessMint,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                                    )
                                }
                                items(savedOnApp, key = { "saved_${it.id}" }) { contact ->
                                    SavedContactRow(
                                        contact = contact,
                                        onChat = {
                                            onShowAddUserDirectoryChange(false)
                                            onStartChatWithContact(contact)
                                        },
                                        onAudioCall = {
                                            onShowAddUserDirectoryChange(false)
                                            onStartCallWithContact(contact, "AUDIO")
                                        },
                                        onVideoCall = {
                                            onShowAddUserDirectoryChange(false)
                                            onStartCallWithContact(contact, "VIDEO")
                                        },
                                        onInvite = { ContactsHelper.shareInvite(context, contact.displayName) },
                                        onEdit = {
                                            editingContact = contact
                                            showAddContactSheet = true
                                        },
                                        onToggleFavorite = { onToggleContactFavorite(contact) },
                                        onDelete = { onDeleteContact(contact.id) }
                                    )
                                }
                            }

                            if (unsavedDirectoryUsers.isNotEmpty()) {
                                item(key = "section_directory") {
                                    Text(
                                        text = "Registered Members (${unsavedDirectoryUsers.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SuccessMint,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                                    )
                                }
                                items(unsavedDirectoryUsers, key = { "dir_${it.ownerUid}" }) { user ->
                                    ContactsDirectoryMemberRow(
                                        person = user,
                                        onChat = {
                                            onShowAddUserDirectoryChange(false)
                                            onStartChatWithUser(user)
                                        },
                                        onAddContact = { onSavePersonAsContact(user) }
                                    )
                                }
                            }

                            if (savedToInvite.isNotEmpty()) {
                                item(key = "section_invite") {
                                    Text(
                                        text = "Not Registered (${savedToInvite.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ErrorRed,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                                    )
                                }
                                items(savedToInvite, key = { "inv_${it.id}" }) { contact ->
                                    SavedContactRow(
                                        contact = contact,
                                        onChat = {
                                            onShowAddUserDirectoryChange(false)
                                            onStartChatWithContact(contact)
                                        },
                                        onAudioCall = {
                                            onShowAddUserDirectoryChange(false)
                                            onStartCallWithContact(contact, "AUDIO")
                                        },
                                        onVideoCall = {
                                            onShowAddUserDirectoryChange(false)
                                            onStartCallWithContact(contact, "VIDEO")
                                        },
                                        onInvite = { ContactsHelper.shareInvite(context, contact.displayName) },
                                        onEdit = {
                                            editingContact = contact
                                            showAddContactSheet = true
                                        },
                                        onToggleFavorite = { onToggleContactFavorite(contact) },
                                        onDelete = { onDeleteContact(contact.id) }
                                    )
                                }
                            }

                            if (savedOnApp.isEmpty() && savedToInvite.isEmpty() && unsavedDirectoryUsers.isEmpty()) {
                                item(key = "add_user_empty") {
                                    EmptyTabState(
                                        icon = Icons.Rounded.PersonAdd,
                                        tint = SuccessMint,
                                        title = "No users found",
                                        subtitle = if (hasContactsPermission) {
                                            "Search by phone number, Account ID, or @handle above to check registration."
                                        } else {
                                            "Allow contacts access above to see registered and unregistered contacts automatically."
                                        }
                                    )
                                }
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

        // WhatsApp-style New Chat FAB
        if (selectedTab == 0 && !showAddUserDirectory) {
            FloatingActionButton(
                onClick = {
                    contactFilterMode = 0
                    onShowAddUserDirectoryChange(true)
                },
                shape = RoundedCornerShape(16.dp),
                containerColor = Color(0xFF00A884),
                contentColor = Color.Black,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(20.dp)
                    .testTag("new_chat_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChatBubble,
                    contentDescription = "New chat"
                )
            }
        }
    }

    if (showAddContactSheet) {
        AddEditContactSheet(
            people = people,
            lookupEntries = userLookupEntries,
            currentUserId = currentUserId,
            editingContact = editingContact,
            onVerifyLive = onVerifyLookupLive,
            onDismiss = {
                showAddContactSheet = false
                editingContact = null
            },
            onSave = { saved ->
                onSaveContact(saved)
            }
        )
    }

    if (showMyLookupSheet) {
        MyDiscoverabilitySheet(
            myName = myDisplayName,
            myHandle = myHandle,
            myAccountNumber = myAccountNumber,
            currentLookupPhone = myLookupPhone,
            onSavePhone = onRegisterLookupPhone,
            onDismiss = { showMyLookupSheet = false }
        )
    }

    if (showNewChatPicker) {
        var userSearch by remember { mutableStateOf("") }
        val matchingSaved = remember(contacts, userSearch) {
            val q = userSearch.trim().lowercase()
            contacts.filter { it.isOnVibeReel }.filter { c ->
                q.isEmpty() ||
                    c.displayName.lowercase().contains(q) ||
                    c.handle.lowercase().contains(q) ||
                    c.phoneNumber.lowercase().contains(q)
            }
        }
        val filteredUsers = remember(chattableUsers, savedLinkedUids, userSearch) {
            val q = userSearch.trim().lowercase()
            chattableUsers.filter { u ->
                !savedLinkedUids.contains(u.ownerUid) && (
                    q.isEmpty() ||
                        u.name.lowercase().contains(q) ||
                        u.handle.lowercase().contains(q) ||
                        u.accountNumber.lowercase().contains(q)
                    )
            }
        }
        AlertDialog(
            onDismissRequest = { showNewChatPicker = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            title = { Text("New Chat", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = userSearch,
                        onValueChange = { userSearch = it },
                        placeholder = { Text("Name, phone, @handle, or ID", color = MistGray) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val pickerLookupResult = remember(userSearch, userLookupEntries, people, currentUserId) {
                        val q = userSearch.trim()
                        if (!UserLookupHelper.isLookupStyleQuery(q)) null
                        else UserLookupHelper.lookupQuery(q, userLookupEntries, people, currentUserId)
                    }
                    if (pickerLookupResult != null) {
                        val hitUid = pickerLookupResult.entry?.ownerUid.orEmpty()
                        LookupResultCard(
                            result = pickerLookupResult,
                            isAlreadySaved = hitUid.isNotBlank() && savedLinkedUids.contains(hitUid),
                            onAddRegistered = { onSaveLookupResult(pickerLookupResult) },
                            onChat = {
                                showNewChatPicker = false
                                onStartChatWithLookupResult(pickerLookupResult)
                            },
                            onAudioCall = {
                                showNewChatPicker = false
                                onStartCallWithLookupResult(pickerLookupResult, "AUDIO")
                            },
                            onVideoCall = {
                                showNewChatPicker = false
                                onStartCallWithLookupResult(pickerLookupResult, "VIDEO")
                            },
                            onSaveUnregistered = {
                                showNewChatPicker = false
                                editingContact = SavedContact(
                                    displayName = "",
                                    phoneNumber = if (pickerLookupResult.query.startsWith("@")) "" else pickerLookupResult.query,
                                    handle = if (pickerLookupResult.query.startsWith("@")) pickerLookupResult.query else ""
                                )
                                showAddContactSheet = true
                            },
                            onInvite = { ContactsHelper.shareInvite(context, pickerLookupResult.query) }
                        )
                    }
                    if (matchingSaved.isEmpty() && filteredUsers.isEmpty() && pickerLookupResult == null) {
                        Text(
                            text = "No contacts on ZR AH yet. Search by phone, @handle, or ID above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistGray,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else if (matchingSaved.isNotEmpty() || filteredUsers.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (matchingSaved.isNotEmpty()) {
                                item(key = "picker_saved_hdr") {
                                    Text(
                                        text = "Saved Contacts",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SuccessMint,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                items(matchingSaved, key = { "pc_${it.id}" }) { contact ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ObsidianElevated,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                showNewChatPicker = false
                                                onStartChatWithContact(contact)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box {
                                                Box(
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(CircleShape)
                                                        .background(Brush.linearGradient(listOf(SuccessMint, NeonCyan))),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = contact.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "C",
                                                        color = Color.Black,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                RegistrationTickBadge(
                                                    isRegistered = true,
                                                    size = 15.dp,
                                                    borderColor = ObsidianElevated,
                                                    modifier = Modifier.align(Alignment.BottomEnd)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = contact.displayName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = contact.handle.ifBlank { contact.phoneNumber },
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
                            if (filteredUsers.isNotEmpty()) {
                                item(key = "picker_dir_hdr") {
                                    Text(
                                        text = "All Members",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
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
                                            Box {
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
                                                RegistrationTickBadge(
                                                    isRegistered = true,
                                                    size = 15.dp,
                                                    borderColor = ObsidianElevated,
                                                    modifier = Modifier.align(Alignment.BottomEnd)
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
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewChatPicker = false }) {
                    Text("Close", color = MistGray)
                }
            }
        )
    }

    if (showCreateGroupDialog) {
        CreateGroupDialog(
            availableMembers = allDirectoryUsers,
            onDismiss = { showCreateGroupDialog = false },
            onCreate = onCreateGroup
        )
    }

    if (showCreateChannelDialog) {
        CreateChannelDialog(
            onDismiss = { showCreateChannelDialog = false },
            onCreate = onCreateChannel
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (unread > 0) Color(0xFF0D1B18) else Color.Transparent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            conversation.isGroup -> Brush.linearGradient(listOf(ElectricViolet, PulseCoral))
                            conversation.isChannel -> Brush.linearGradient(listOf(NeonCyan, ElectricViolet))
                            else -> Brush.linearGradient(listOf(Color(0xFF00A884), NeonCyan))
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    conversation.isGroup -> Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = "Group",
                        tint = Color.White,
                        modifier = Modifier.size(25.dp)
                    )
                    conversation.isChannel -> Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = "Channel",
                        tint = Color.White,
                        modifier = Modifier.size(25.dp)
                    )
                    else -> Text(
                        text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "Z",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            conversation.isGroup -> name
                            conversation.isChannel -> name
                            else -> name
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unread > 0) Color(0xFF00D084) else MistGray,
                        fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.Normal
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
                            contentDescription = "Read",
                            tint = Color(0xFF53BDEB),
                            modifier = Modifier
                                .size(16.dp)
                                .padding(end = 3.dp)
                        )
                    }
                    Text(
                        text = buildString {
                            if (conversation.isGroup) append("Group • ")
                            else if (conversation.isChannel) append("Channel • ")
                            append(conversation.lastMessage.ifBlank { "Tap to start chatting" })
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (unread > 0) Color.White else MistGray,
                        fontWeight = if (unread > 0) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (unread > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        UnreadBadgePill(unread.toInt(), Color(0xFF00A884), Color.Black)
                    }
                }
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 81.dp, end = 16.dp),
            thickness = 0.5.dp,
            color = ObsidianOutline.copy(alpha = 0.55f)
        )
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
