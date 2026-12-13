package com.example

import android.Manifest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthManager
import com.example.auth.authStateFlow
import com.example.data.model.MainTab
import com.example.data.model.Reel
import com.example.data.model.ServiceSection
import com.example.data.model.UiState
import com.example.data.repository.GuestLocalStore
import com.example.data.repository.VibeReelRepository
import com.example.notifications.ElijahNotificationHelper
import com.example.studio.StudioToolId
import com.example.ui.components.ActiveCallOverlay
import com.example.ui.components.IncomingCallBanner
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.CommentsBottomSheet
import com.example.ui.screens.CreateReelScreen
import com.example.ui.screens.CreativeStudioScreen
import com.example.ui.screens.CreatorProfileBottomSheet
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.ElijahScienceAiScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ServicesScreen
import com.example.ui.screens.SoundDetailBottomSheet
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.VibeReelTheme
import com.example.ui.viewmodel.VibeReelViewModel
import com.example.ui.viewmodel.creatorFollowKey
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            VibeReelTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var useGuestMode by rememberSaveable { mutableStateOf(false) }

    val user = currentUser
    if (user != null) {
        key(user.uid) {
            ElijahMainShell(
                currentUserId = user.uid,
                isGuestMode = false,
                initialDisplayName = user.displayName,
                initialPhotoUrl = user.photoUrl?.toString(),
                initialEmail = user.email,
                onSignOut = {
                    useGuestMode = false
                    scope.launch {
                        AuthManager.signOut(context)
                    }
                },
                onSignedInFromGuest = {}
            )
        }
    } else if (useGuestMode) {
        key(GuestLocalStore.GUEST_USER_ID) {
            ElijahMainShell(
                currentUserId = GuestLocalStore.GUEST_USER_ID,
                isGuestMode = true,
                initialDisplayName = "Guest Creator",
                initialPhotoUrl = null,
                initialEmail = null,
                onSignOut = { useGuestMode = false },
                onSignedInFromGuest = { useGuestMode = false }
            )
        }
    } else {
        AuthScreen(
            onContinueAsGuest = { useGuestMode = true }
        )
    }
}

@Composable
fun ElijahMainShell(
    currentUserId: String,
    isGuestMode: Boolean,
    initialDisplayName: String?,
    initialPhotoUrl: String?,
    initialEmail: String? = null,
    onSignOut: () -> Unit,
    onSignedInFromGuest: () -> Unit
) {
    val context = LocalContext.current
    val shellScope = rememberCoroutineScope()

    val viewModel: VibeReelViewModel = viewModel(
        key = "${currentUserId}_${isGuestMode}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                VibeReelViewModel(
                    repository = VibeReelRepository(
                        context = app,
                        userId = currentUserId,
                        isGuestMode = isGuestMode
                    ),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName,
                    initialPhotoUrl = initialPhotoUrl,
                    initialEmail = initialEmail
                )
            }
        }
    )

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedServiceSection by viewModel.selectedServiceSection.collectAsStateWithLifecycle()
    val feedMode by viewModel.feedMode.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedHashtag by viewModel.selectedHashtag.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val publicReelsState by viewModel.publicReelsState.collectAsStateWithLifecycle()
    val myReels by viewModel.myReels.collectAsStateWithLifecycle()
    val likedReelIds by viewModel.likedReelIds.collectAsStateWithLifecycle()
    val savedReelIds by viewModel.savedReelIds.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val bankAccount by viewModel.bankAccount.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val selectedLedgerPersonId by viewModel.selectedLedgerPersonId.collectAsStateWithLifecycle()
    val selectedPersonTransactions by viewModel.selectedPersonTransactions.collectAsStateWithLifecycle()
    val bankTransactions by viewModel.bankTransactions.collectAsStateWithLifecycle()
    val savingsVaults by viewModel.savingsVaults.collectAsStateWithLifecycle()
    val loans by viewModel.loans.collectAsStateWithLifecycle()
    val adCampaigns by viewModel.adCampaigns.collectAsStateWithLifecycle()
    val studioExports by viewModel.studioExports.collectAsStateWithLifecycle()
    val savedArchitectureProject by viewModel.savedArchitectureProject.collectAsStateWithLifecycle()
    val savedMolecules by viewModel.savedMolecules.collectAsStateWithLifecycle()
    val techProjects by viewModel.techProjects.collectAsStateWithLifecycle()
    val sounds by viewModel.sounds.collectAsStateWithLifecycle()
    val libraryClips by viewModel.libraryClips.collectAsStateWithLifecycle()
    val trendingHashtags by viewModel.trendingHashtags.collectAsStateWithLifecycle()
    val studioCatalog by viewModel.studioCatalog.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadNotificationsCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val userLookupEntries by viewModel.userLookupEntries.collectAsStateWithLifecycle()
    val myLookupPhone by viewModel.myLookupPhone.collectAsStateWithLifecycle()
    val unreadMessagesCount by viewModel.unreadMessagesCount.collectAsStateWithLifecycle()
    val activeConversation by viewModel.activeConversation.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val chatUploadState by viewModel.chatUploadState.collectAsStateWithLifecycle()
    val resolvedChatMediaPaths by viewModel.resolvedChatMediaPaths.collectAsStateWithLifecycle()
    val loadingChatMediaIds by viewModel.loadingChatMediaIds.collectAsStateWithLifecycle()
    val incomingCall by viewModel.incomingCall.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val activeCallClips by viewModel.activeCallClips.collectAsStateWithLifecycle()
    val totalUnreadInboxCount = unreadNotificationsCount + unreadMessagesCount
    val activeCommentReelId by viewModel.activeCommentReelId.collectAsStateWithLifecycle()
    val activeCommentsState by viewModel.activeCommentsState.collectAsStateWithLifecycle()
    val showDiscoverOverlay by viewModel.showDiscoverOverlay.collectAsStateWithLifecycle()
    val elijahScienceState by viewModel.elijahScienceState.collectAsStateWithLifecycle()
    val showCreateSheet by viewModel.showCreateSheet.collectAsStateWithLifecycle()
    val isPublishing by viewModel.isPublishing.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var overlayReelId by remember { mutableStateOf<String?>(null) }
    var showActivityOverlay by remember { mutableStateOf(false) }
    var inboxInitialTab by remember { mutableStateOf(0) }
    var activeStudioTool by remember { mutableStateOf<StudioToolId?>(null) }
    var activeSoundTitle by remember { mutableStateOf<String?>(null) }
    var activeCreatorReel by remember { mutableStateOf<Reel?>(null) }
    var preselectedCreateSound by remember { mutableStateOf<String?>(null) }
    var preselectedCreateVideoUri by remember { mutableStateOf<Uri?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        ElijahNotificationHelper.ensureChannel(context)
    }

    LaunchedEffect(Unit) {
        ElijahNotificationHelper.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ElijahNotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Trigger system notification only for newly arriving unread items after initial load
    var seenNotificationIds by remember { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(notifications) {
        val prev = seenNotificationIds
        val currentIds = notifications.map { it.id }.toSet()
        if (prev != null) {
            notifications
                .filter { !it.isRead && !prev.contains(it.id) }
                .take(3)
                .forEach { n ->
                    ElijahNotificationHelper.showNotification(
                        context = context,
                        title = n.title,
                        body = n.body,
                        notificationKey = n.id
                    )
                }
        }
        seenNotificationIds = currentIds
    }

    var localToastMessage by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage, localToastMessage) {
        val msg = localToastMessage ?: statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            localToastMessage = null
            viewModel.clearStatusMessage()
        }
    }

    if (activeConversation != null) {
        BackHandler { viewModel.closeConversation() }
    } else if (overlayReelId != null) {
        BackHandler { overlayReelId = null }
    } else if (activeStudioTool != null) {
        BackHandler { activeStudioTool = null }
    } else if (showDiscoverOverlay) {
        BackHandler { viewModel.closeDiscoverOverlay() }
    } else if (showActivityOverlay) {
        BackHandler { showActivityOverlay = false }
    } else if (selectedTab != MainTab.FEED && !showCreateSheet) {
        BackHandler { viewModel.selectTab(MainTab.FEED) }
    }

    val allPublicReels = (publicReelsState as? UiState.Success)?.data ?: emptyList()
    val promotedReelIds = remember(adCampaigns) {
        adCampaigns.filter { it.status == "ACTIVE" }.map { it.reelId }.toSet()
    }
    val combinedReels = remember(allPublicReels, myReels) {
        (myReels + allPublicReels).distinctBy { it.id }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && !showCreateSheet && overlayReelId == null && !showActivityOverlay && activeConversation == null && activeStudioTool == null) {
                    ElijahBottomBar(
                        selectedTab = selectedTab,
                        onSelectTab = viewModel::selectTab,
                        onOpenCreate = {
                            preselectedCreateSound = null
                            preselectedCreateVideoUri = null
                            viewModel.openCreateSheet()
                        }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !showCreateSheet && overlayReelId == null && !showActivityOverlay && activeConversation == null && activeStudioTool == null) {
                    ElijahNavigationRail(
                        selectedTab = selectedTab,
                        onSelectTab = viewModel::selectTab,
                        onOpenCreate = {
                            preselectedCreateSound = null
                            preselectedCreateVideoUri = null
                            viewModel.openCreateSheet()
                        }
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    val openConv = activeConversation
                    if (openConv != null) {
                        ChatThreadScreen(
                            conversation = openConv,
                            messages = activeMessages,
                            currentUserId = currentUserId,
                            uploadState = chatUploadState,
                            resolvedMediaPaths = resolvedChatMediaPaths,
                            loadingMediaIds = loadingChatMediaIds,
                            onBack = viewModel::closeConversation,
                            onSendMessage = { text, reply -> viewModel.sendChatMessage(text, reply) },
                            onSendMediaUri = { uri, caption, reply ->
                                viewModel.sendChatMediaFromUri(context, uri, caption, reply)
                            },
                            onSendVoiceNote = { file, durationMs, reply ->
                                viewModel.sendChatVoiceNote(context, file, durationMs, reply)
                            },
                            onSendVideoLink = { url, caption, reply ->
                                viewModel.sendChatVideoLink(url, caption, reply)
                            },
                            onSendTone = { wavBytes, fileName, durationMs, label, reply ->
                                viewModel.sendChatTone(context, wavBytes, fileName, durationMs, label, reply)
                            },
                            onStartAudioCall = viewModel::startAudioCall,
                            onStartVideoCall = viewModel::startVideoCall,
                            isContactSaved = remember(contacts, openConv, currentUserId) {
                                val peerUid = openConv.otherUid(currentUserId)
                                contacts.any { it.linkedUid == peerUid }
                            },
                            onSaveContact = viewModel::saveActiveConversationAsContact,
                            onLoadMedia = { msg, onReady ->
                                viewModel.loadChatMedia(context, msg, onReady)
                            },
                            onMarkRead = viewModel::markActiveConversationRead,
                            onDeleteMessage = viewModel::deleteChatMessage
                        )
                    } else if (overlayReelId != null) {
                        FeedScreen(
                            reelsState = UiState.Success(combinedReels),
                            feedMode = feedMode,
                            likedReelIds = likedReelIds,
                            savedReelIds = savedReelIds,
                            followingIds = followingIds,
                            promotedReelIds = promotedReelIds,
                            adCampaigns = adCampaigns,
                            isMuted = isMuted,
                            initialReelId = overlayReelId,
                            isOverlayViewer = true,
                            onBackOverlay = { overlayReelId = null },
                            onSelectFeedMode = viewModel::selectFeedMode,
                            onOpenDiscover = {
                                overlayReelId = null
                                viewModel.openDiscoverOverlay()
                            },
                            onToggleMute = viewModel::toggleMute,
                            onToggleLike = viewModel::toggleLike,
                            onOpenComments = { reel -> viewModel.openComments(reel.id) },
                            onToggleBookmark = viewModel::toggleBookmark,
                            onToggleFollow = viewModel::toggleFollow,
                            onRecordShare = { reel -> viewModel.recordShare(reel.id) },
                            onOpenSound = { title -> activeSoundTitle = title },
                            onOpenCreator = { reel -> activeCreatorReel = reel },
                            onTapHashtag = { tag ->
                                overlayReelId = null
                                viewModel.jumpToHashtagInDiscover(tag)
                            },
                            onRecordAdImpression = viewModel::recordAdImpression,
                            onRecordAdClick = viewModel::recordAdClick,
                            onOpenAdReel = { reel -> overlayReelId = reel.id },
                            onOpenAdsManager = {
                                overlayReelId = null
                                viewModel.openServicesSection(ServiceSection.ADS)
                            }
                        )
                    } else if (activeStudioTool != null) {
                        CreativeStudioScreen(
                            initialTool = activeStudioTool ?: StudioToolId.PDF,
                            exports = studioExports,
                            savedArchitectureProject = savedArchitectureProject,
                            libraryClips = libraryClips,
                            studioCatalog = studioCatalog,
                            onBack = { activeStudioTool = null },
                            onNotify = { msg -> localToastMessage = msg },
                            onSaveExport = viewModel::saveStudioExport,
                            onDeleteExport = viewModel::deleteStudioExport,
                            onSaveArchitectureProject = viewModel::saveArchitectureProject,
                            onPublishVideoToReels = { videoUri ->
                                activeStudioTool = null
                                preselectedCreateSound = null
                                preselectedCreateVideoUri = videoUri
                                viewModel.openCreateSheet()
                            }
                        )
                    } else if (showActivityOverlay) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            InboxScreen(
                                reelsState = publicReelsState,
                                likedReelIds = likedReelIds,
                                savedReelIds = savedReelIds,
                                followingIds = followingIds,
                                currentUserId = currentUserId,
                                myDisplayName = userProfile?.displayName ?: initialDisplayName.orEmpty(),
                                myHandle = userProfile?.handle.orEmpty(),
                                myAccountNumber = bankAccount?.accountNumber.orEmpty(),
                                myLookupPhone = myLookupPhone,
                                people = people,
                                contacts = contacts,
                                userLookupEntries = userLookupEntries,
                                conversations = conversations,
                                notifications = notifications,
                                onSelectReel = { reel -> overlayReelId = reel.id },
                                onOpenConversation = viewModel::openConversation,
                                onStartChatWithUser = viewModel::startChatWithUser,
                                onStartChatWithContact = viewModel::startChatWithContact,
                                onStartCallWithContact = viewModel::startCallWithContact,
                                onSaveContact = viewModel::saveContact,
                                onSavePersonAsContact = viewModel::savePersonAsContact,
                                onSaveLookupResult = viewModel::saveLookupResultAsContact,
                                onStartChatWithLookupResult = viewModel::startChatWithLookupResult,
                                onStartCallWithLookupResult = viewModel::startCallWithLookupResult,
                                onVerifyLookupLive = viewModel::verifyUserLookupLive,
                                onRegisterLookupPhone = viewModel::registerMyLookupPhone,
                                onRecheckContacts = viewModel::recheckSavedContactsRegistration,
                                onToggleContactFavorite = viewModel::toggleContactFavorite,
                                onDeleteContact = viewModel::deleteContact,
                                onImportPickedContact = { uri, openChatIfMatched ->
                                    viewModel.importPickedDeviceContact(context, uri, openChatIfMatched)
                                },
                                onSyncDeviceContacts = { viewModel.syncDeviceContacts(context) },
                                onMarkNotificationRead = viewModel::markNotificationRead,
                                onMarkAllNotificationsRead = viewModel::markAllNotificationsRead,
                                onDeleteNotification = viewModel::deleteNotification,
                                onOpenConversationById = viewModel::openConversationById,
                                onOpenServices = {
                                    showActivityOverlay = false
                                    viewModel.openServicesSection(ServiceSection.BANKING)
                                },
                                initialTab = inboxInitialTab
                            )
                            IconButton(
                                onClick = { showActivityOverlay = false },
                                modifier = Modifier
                                    .statusBarsPadding()
                                    .padding(top = 6.dp, start = 6.dp)
                                    .align(Alignment.TopStart)
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianSurface)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }
                        }
                    } else if (showDiscoverOverlay) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            DiscoverScreen(
                                reelsState = publicReelsState,
                                searchQuery = searchQuery,
                                selectedHashtag = selectedHashtag,
                                trendingHashtags = trendingHashtags,
                                sounds = sounds,
                                onSearchQueryChange = viewModel::setSearchQuery,
                                onSelectHashtag = viewModel::selectHashtag,
                                onSelectReel = { reel -> overlayReelId = reel.id },
                                onSelectSound = { title -> activeSoundTitle = title }
                            )
                            IconButton(
                                onClick = viewModel::closeDiscoverOverlay,
                                modifier = Modifier
                                    .statusBarsPadding()
                                    .padding(top = 8.dp, end = 16.dp)
                                    .align(Alignment.TopEnd)
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianSurface)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }
                        }
                    } else {
                        when (selectedTab) {
                            MainTab.FEED -> FeedScreen(
                                reelsState = publicReelsState,
                                feedMode = feedMode,
                                likedReelIds = likedReelIds,
                                savedReelIds = savedReelIds,
                                followingIds = followingIds,
                                promotedReelIds = promotedReelIds,
                                adCampaigns = adCampaigns,
                                isMuted = isMuted,
                                onSelectFeedMode = viewModel::selectFeedMode,
                                onOpenDiscover = viewModel::openDiscoverOverlay,
                                onToggleMute = viewModel::toggleMute,
                                onToggleLike = viewModel::toggleLike,
                                onOpenComments = { reel -> viewModel.openComments(reel.id) },
                                onToggleBookmark = viewModel::toggleBookmark,
                                onToggleFollow = viewModel::toggleFollow,
                                onRecordShare = { reel -> viewModel.recordShare(reel.id) },
                                onOpenSound = { title -> activeSoundTitle = title },
                                onOpenCreator = { reel -> activeCreatorReel = reel },
                                onTapHashtag = viewModel::jumpToHashtagInDiscover,
                                onRecordAdImpression = viewModel::recordAdImpression,
                                onRecordAdClick = viewModel::recordAdClick,
                                onOpenAdReel = { reel -> overlayReelId = reel.id },
                                onOpenAdsManager = { viewModel.openServicesSection(ServiceSection.ADS) },
                                unreadInboxCount = totalUnreadInboxCount,
                                onOpenInbox = {
                                    inboxInitialTab = 2
                                    showActivityOverlay = true
                                },
                                unreadMessagesCount = unreadMessagesCount,
                                onOpenMessages = {
                                    inboxInitialTab = 0
                                    showActivityOverlay = true
                                }
                            )

                            MainTab.ELIJAH -> ElijahScienceAiScreen(
                                state = elijahScienceState,
                                onSelectDomain = viewModel::selectScienceDomain,
                                onSelectTool = viewModel::selectMoleculeTool,
                                onSelectElement = viewModel::selectMoleculeElement,
                                onSelectBondOrder = viewModel::selectMoleculeBondOrder,
                                onLoadPreset = viewModel::loadMoleculePreset,
                                onCanvasTapNormalized = viewModel::onMoleculeCanvasTap,
                                onAtomDragStartNormalized = viewModel::onMoleculeDragStart,
                                onAtomDragNormalized = viewModel::onMoleculeDrag,
                                onReplaceSelectedAtom = viewModel::replaceSelectedAtomElement,
                                onRemoveSelectedAtom = viewModel::removeSelectedAtom,
                                onSelectReplacePair = viewModel::setEditableReplacePair,
                                onApplyBulkReplace = viewModel::applyBulkReplaceFunction,
                                onRemoveAllElement = viewModel::applyRemoveElementFunction,
                                onApplyFunctionalGroup = viewModel::applyFunctionalGroupFunction,
                                onApplyBiochemTransform = viewModel::applyBiochemTransform,
                                onRenameMolecule = viewModel::renameCurrentMolecule,
                                onUndo = viewModel::undoMoleculeEdit,
                                onClearCanvas = viewModel::clearMoleculeCanvas,
                                onExportMol = { viewModel.exportMoleculeMolFile(context) },
                                onAiPromptChange = viewModel::updateScienceAiPrompt,
                                onRunAi = viewModel::runElijahScienceAi,
                                savedMolecules = savedMolecules,
                                techProjects = techProjects,
                                onSaveMoleculeToCloud = viewModel::saveCurrentMoleculeToCloud,
                                onLoadSavedMolecule = viewModel::loadSavedMolecule,
                                onDeleteSavedMolecule = viewModel::deleteSavedMolecule,
                                onSelectTechToolTab = viewModel::selectTechToolTab,
                                onSelectLogicGate1 = viewModel::setLogicGate1,
                                onSelectLogicGate2 = viewModel::setLogicGate2,
                                onToggleLogicInput = viewModel::toggleLogicInput,
                                onUpdateIotConfig = viewModel::setIotConfig,
                                onUpdateApiConfig = viewModel::setApiSchemaConfig,
                                onRunTechEval = viewModel::runTechDevEvaluation,
                                onSaveTechProject = viewModel::saveCurrentTechProject,
                                onDeleteTechProject = viewModel::deleteTechProject
                            )

                            MainTab.SERVICES -> ServicesScreen(
                                selectedSection = selectedServiceSection,
                                bankAccount = bankAccount,
                                people = people,
                                selectedPersonId = selectedLedgerPersonId,
                                selectedPersonTransactions = selectedPersonTransactions,
                                transactions = bankTransactions,
                                savingsVaults = savingsVaults,
                                loans = loans,
                                adCampaigns = adCampaigns,
                                availableReels = combinedReels,
                                onSelectSection = viewModel::selectServiceSection,
                                onSelectPerson = viewModel::selectLedgerPerson,
                                onOpenActivity = { showActivityOverlay = true },
                                onUpdateMyAccountId = viewModel::updateMyAccountId,
                                onRequestTreasuryDisbursement = viewModel::requestTreasuryDisbursement,
                                onTransferBetweenPeople = viewModel::transferBetweenPeople,
                                onTransferByAccountId = viewModel::transferByAccountId,
                                onCreateSavingsVault = viewModel::createSavingsVault,
                                onDepositToVault = viewModel::depositToSavingsVault,
                                onWithdrawFromVault = viewModel::withdrawFromSavingsVault,
                                onClaimVaultInterest = viewModel::claimVaultInterest,
                                onApplyForLoan = viewModel::applyForLoan,
                                onRepayLoan = viewModel::repayLoan,
                                onLaunchAdCampaign = viewModel::launchAdCampaign,
                                onToggleAdStatus = viewModel::toggleAdCampaignStatus,
                                onOpenReel = { reel -> overlayReelId = reel.id },
                                onPayServiceBill = viewModel::payServiceBill,
                                onClaimCreatorEarnings = viewModel::claimCreatorEarnings,
                                onToggleCardFrozen = viewModel::toggleCardFrozen,
                                onUpdateCardSpendLimit = viewModel::updateCardSpendLimit,
                                onOpenCreateReel = {
                                    preselectedCreateSound = null
                                    preselectedCreateVideoUri = null
                                    viewModel.openCreateSheet()
                                },
                                onOpenStudio = { tool -> activeStudioTool = tool }
                            )

                            MainTab.PROFILE -> ProfileScreen(
                                userProfile = userProfile,
                                myReels = myReels,
                                publicReelsState = publicReelsState,
                                likedReelIds = likedReelIds,
                                savedReelIds = savedReelIds,
                                followingCount = followingIds.size,
                                unreadAlertsCount = totalUnreadInboxCount,
                                onUpdateProfile = viewModel::updateProfile,
                                onDeleteReel = viewModel::deleteMyReel,
                                onSelectReel = { reel -> overlayReelId = reel.id },
                                onOpenActivity = { showActivityOverlay = true },
                                onSignOut = onSignOut,
                                isGuestMode = isGuestMode,
                                onSignInWithGoogle = {
                                    shellScope.launch {
                                        AuthManager.signInWithGoogle(context)
                                            .onSuccess { onSignedInFromGuest() }
                                            .onFailure { err ->
                                                localToastMessage = err.localizedMessage
                                                    ?: "Google sign-in cancelled or unavailable"
                                            }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showCreateSheet) {
            CreateReelScreen(
                initialSoundTitle = preselectedCreateSound,
                initialVideoUri = preselectedCreateVideoUri,
                libraryClips = libraryClips,
                sounds = sounds,
                hashtags = trendingHashtags.filter { it != "All" },
                isPublishing = isPublishing,
                onClose = {
                    preselectedCreateVideoUri = null
                    viewModel.closeCreateSheet()
                },
                onPublish = { localUri, remoteUrl, caption, sound, tags, accentHex, visibility ->
                    viewModel.publishReel(
                        context = context,
                        pickedLocalUri = localUri,
                        remoteVideoUrl = remoteUrl,
                        caption = caption,
                        soundTitle = sound,
                        hashtags = tags,
                        accentColorHex = accentHex,
                        visibility = visibility,
                        onPublished = {
                            preselectedCreateVideoUri = null
                            overlayReelId = null
                        }
                    )
                }
            )
        }

        val commentTarget = allPublicReels.firstOrNull { it.id == activeCommentReelId }
            ?: myReels.firstOrNull { it.id == activeCommentReelId }
        if (commentTarget != null) {
            CommentsBottomSheet(
                reel = commentTarget,
                currentUserId = currentUserId,
                commentsState = activeCommentsState,
                onDismiss = viewModel::closeComments,
                onPostComment = { text -> viewModel.addComment(commentTarget, text) },
                onDeleteComment = { commentId -> viewModel.deleteComment(commentTarget, commentId) }
            )
        }

        val soundTitle = activeSoundTitle
        if (soundTitle != null) {
            SoundDetailBottomSheet(
                soundTitle = soundTitle,
                allReels = allPublicReels,
                onDismiss = { activeSoundTitle = null },
                onSelectReel = { reel ->
                    activeSoundTitle = null
                    overlayReelId = reel.id
                },
                onUseThisSound = { title ->
                    activeSoundTitle = null
                    preselectedCreateSound = title
                    preselectedCreateVideoUri = null
                    viewModel.openCreateSheet()
                }
            )
        }

        val creatorTarget = activeCreatorReel
        if (creatorTarget != null) {
            val creatorReels = allPublicReels.filter {
                it.creatorHandle.equals(creatorTarget.creatorHandle, ignoreCase = true)
            }
            CreatorProfileBottomSheet(
                creatorHandle = creatorTarget.creatorHandle,
                creatorName = creatorTarget.creatorName,
                accentHex = creatorTarget.accentColorHex,
                isFollowing = followingIds.contains(creatorTarget.creatorFollowKey()),
                creatorReels = creatorReels,
                onToggleFollow = { viewModel.toggleFollow(creatorTarget) },
                onSelectReel = { reel ->
                    activeCreatorReel = null
                    overlayReelId = reel.id
                },
                onDismiss = { activeCreatorReel = null }
            )
        }

        // Global real-time incoming call banner & fullscreen active call screen
        val currentIncoming = incomingCall
        val currentCall = activeCall
        if (currentCall != null) {
            ActiveCallOverlay(
                call = currentCall,
                currentUserId = currentUserId,
                clips = activeCallClips,
                isGuestMode = isGuestMode,
                onToggleMute = viewModel::toggleActiveCallMute,
                onToggleVideo = viewModel::toggleActiveCallVideo,
                onSendVoiceBurst = viewModel::sendActiveCallVoiceBurst,
                onSendChime = viewModel::sendActiveCallChime,
                onEndCall = viewModel::endActiveCall
            )
        } else if (currentIncoming != null) {
            Box(modifier = Modifier.align(Alignment.TopCenter)) {
                IncomingCallBanner(
                    call = currentIncoming,
                    currentUserId = currentUserId,
                    onAnswer = { viewModel.answerIncomingCall(currentIncoming) },
                    onDecline = { viewModel.declineIncomingCall(currentIncoming) }
                )
            }
        }
    }
}

@Composable
private fun ElijahBottomBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onOpenCreate: () -> Unit
) {
    NavigationBar(
        containerColor = ObsidianSurface.copy(alpha = 0.96f),
        contentColor = Color.White,
        windowInsets = WindowInsets.navigationBars
    ) {
        val navItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = Color.White,
            selectedTextColor = Color.White,
            unselectedIconColor = MistGray,
            unselectedTextColor = MistGray,
            indicatorColor = PulseCoral.copy(alpha = 0.22f)
        )

        NavigationBarItem(
            selected = selectedTab == MainTab.FEED,
            onClick = { onSelectTab(MainTab.FEED) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == MainTab.FEED) Icons.Rounded.Home else Icons.Outlined.Home,
                    contentDescription = stringResource(R.string.tab_feed)
                )
            },
            label = { Text(stringResource(R.string.tab_feed)) },
            colors = navItemColors,
            modifier = Modifier.testTag("nav_feed")
        )

        NavigationBarItem(
            selected = selectedTab == MainTab.ELIJAH,
            onClick = { onSelectTab(MainTab.ELIJAH) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == MainTab.ELIJAH) Icons.Rounded.Science else Icons.Outlined.Science,
                    contentDescription = stringResource(R.string.tab_elijah)
                )
            },
            label = { Text(stringResource(R.string.tab_elijah)) },
            colors = navItemColors,
            modifier = Modifier.testTag("nav_elijah")
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            FloatingActionButton(
                onClick = onOpenCreate,
                containerColor = Color.Transparent,
                contentColor = Color.White,
                modifier = Modifier
                    .width(52.dp)
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(NeonCyan, PulseCoral)))
                    .testTag("nav_create_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.tab_create),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        NavigationBarItem(
            selected = selectedTab == MainTab.SERVICES,
            onClick = { onSelectTab(MainTab.SERVICES) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == MainTab.SERVICES) Icons.Rounded.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet,
                    contentDescription = stringResource(R.string.tab_services)
                )
            },
            label = { Text(stringResource(R.string.tab_services)) },
            colors = navItemColors,
            modifier = Modifier.testTag("nav_services")
        )

        NavigationBarItem(
            selected = selectedTab == MainTab.PROFILE,
            onClick = { onSelectTab(MainTab.PROFILE) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == MainTab.PROFILE) Icons.Rounded.Person else Icons.Outlined.Person,
                    contentDescription = stringResource(R.string.tab_profile)
                )
            },
            label = { Text(stringResource(R.string.tab_profile)) },
            colors = navItemColors,
            modifier = Modifier.testTag("nav_profile")
        )
    }
}

@Composable
private fun ElijahNavigationRail(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onOpenCreate: () -> Unit
) {
    NavigationRail(
        containerColor = ObsidianSurface,
        contentColor = Color.White,
        header = {
            FloatingActionButton(
                onClick = onOpenCreate,
                containerColor = PulseCoral,
                contentColor = Color.White,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .testTag("rail_create_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.tab_create))
            }
        }
    ) {
        val railColors = NavigationRailItemDefaults.colors(
            selectedIconColor = Color.White,
            selectedTextColor = Color.White,
            unselectedIconColor = MistGray,
            unselectedTextColor = MistGray,
            indicatorColor = PulseCoral.copy(alpha = 0.22f)
        )
        NavigationRailItem(
            selected = selectedTab == MainTab.FEED,
            onClick = { onSelectTab(MainTab.FEED) },
            icon = { Icon(Icons.Rounded.Home, contentDescription = stringResource(R.string.tab_feed)) },
            label = { Text(stringResource(R.string.tab_feed)) },
            colors = railColors
        )
        NavigationRailItem(
            selected = selectedTab == MainTab.ELIJAH,
            onClick = { onSelectTab(MainTab.ELIJAH) },
            icon = { Icon(Icons.Rounded.Science, contentDescription = stringResource(R.string.tab_elijah)) },
            label = { Text(stringResource(R.string.tab_elijah)) },
            colors = railColors
        )
        NavigationRailItem(
            selected = selectedTab == MainTab.SERVICES,
            onClick = { onSelectTab(MainTab.SERVICES) },
            icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = stringResource(R.string.tab_services)) },
            label = { Text(stringResource(R.string.tab_services)) },
            colors = railColors
        )
        NavigationRailItem(
            selected = selectedTab == MainTab.PROFILE,
            onClick = { onSelectTab(MainTab.PROFILE) },
            icon = { Icon(Icons.Rounded.Person, contentDescription = stringResource(R.string.tab_profile)) },
            label = { Text(stringResource(R.string.tab_profile)) },
            colors = railColors
        )
    }
}
