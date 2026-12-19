package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Storefront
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthManager
import com.example.auth.CloudflareAuthClient
import com.example.auth.PhoneLoginHelper
import com.example.auth.authStateFlow
import com.example.data.model.CountryCurrencyHelper
import com.example.data.model.ChatConversation
import com.example.data.model.GiftTarget
import com.example.data.model.MainTab
import com.example.data.model.PersonAccount
import com.example.data.model.Reel
import com.example.data.model.ServiceSection
import com.example.data.model.UiState
import com.example.data.repository.GiftRepository
import com.example.data.repository.GuestLocalStore
import com.example.data.repository.LiveAndStoriesRepository
import com.example.data.repository.LiveStageAndShopRepository
import com.example.data.repository.MarketplaceRepository
import com.example.data.repository.VibeReelRepository
import com.example.notifications.ElijahNotificationHelper
import com.example.payments.ObPayClient
import com.example.payments.ObPayPurpose
import com.example.studio.StudioToolId
import com.example.ui.components.ActiveCallOverlay
import com.example.ui.components.GiftBurstOverlay
import com.example.ui.components.IncomingCallBanner
import com.example.ui.components.IncomingMessageReplyBanner
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ElijahSplashScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.CoinTopUpBottomSheet
import com.example.ui.screens.CommentsBottomSheet
import com.example.ui.screens.CreateReelScreen
import com.example.ui.screens.CreateStoryScreen
import com.example.ui.screens.CreativeStudioScreen
import com.example.ui.screens.CreatorGiftsHubSheet
import com.example.ui.screens.CreatorProfileBottomSheet
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.ElijahScienceAiScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.LiveHubAndRoomScreen
import com.example.ui.screens.MarketplaceScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ServicesScreen
import com.example.ui.screens.SoundDetailBottomSheet
import com.example.ui.screens.StoryViewerOverlay
import com.example.ui.screens.UniversalGiftBottomSheet
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.VibeReelTheme
import com.example.ui.viewmodel.GiftViewModel
import com.example.ui.viewmodel.LiveAndStoriesViewModel
import com.example.ui.viewmodel.LiveStageAndShopViewModel
import com.example.ui.viewmodel.MarketplaceViewModel
import com.example.ui.viewmodel.VibeReelViewModel
import com.example.ui.viewmodel.creatorFollowKey
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingOpenConversationId = mutableStateOf<String?>(null)
    private var verificationInProgress = false
    private val pendingVerifyE164 = mutableStateOf("")
    private val resumeVerificationTrigger = androidx.compose.runtime.mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleNotificationIntent(intent)
        if (savedInstanceState != null) {
            verificationInProgress = savedInstanceState.getBoolean(KEY_VERIFICATION_IN_PROGRESS, false)
            pendingVerifyE164.value = savedInstanceState.getString(KEY_PENDING_VERIFY_E164).orEmpty()
        } else {
            verificationInProgress = PhoneLoginHelper.isVerificationInProgress(this)
            pendingVerifyE164.value = PhoneLoginHelper.getPendingVerifyE164(this)
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            VibeReelTheme {
                AppContent(
                    openConversationIdFromNotification = pendingOpenConversationId.value,
                    onConsumeOpenConversation = { pendingOpenConversationId.value = null },
                    resumeVerificationTrigger = resumeVerificationTrigger.intValue,
                    restoredPendingE164 = pendingVerifyE164.value,
                    onVerificationInProgressChanged = { inProgress, e164Phone ->
                        verificationInProgress = inProgress
                        pendingVerifyE164.value = if (inProgress) e164Phone else ""
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Per Firebase Phone Auth lifecycle guidance: if verification was in progress before restart
        // and hasn't completed or issued a verificationId yet, resume verifyPhoneNumber.
        if (verificationInProgress && pendingVerifyE164.value.isNotBlank() && Firebase.auth.currentUser == null) {
            resumeVerificationTrigger.intValue += 1
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_VERIFICATION_IN_PROGRESS, verificationInProgress)
        outState.putString(KEY_PENDING_VERIFY_E164, pendingVerifyE164.value)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        verificationInProgress = savedInstanceState.getBoolean(KEY_VERIFICATION_IN_PROGRESS, false)
        pendingVerifyE164.value = savedInstanceState.getString(KEY_PENDING_VERIFY_E164).orEmpty()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val convId = intent?.getStringExtra(ElijahNotificationHelper.EXTRA_OPEN_CONVERSATION_ID)
            ?.takeIf { it.isNotBlank() }
        if (convId != null) {
            pendingOpenConversationId.value = convId
            intent.removeExtra(ElijahNotificationHelper.EXTRA_OPEN_CONVERSATION_ID)
        }
    }

    companion object {
        private const val KEY_VERIFICATION_IN_PROGRESS = "key_verification_in_progress"
        private const val KEY_PENDING_VERIFY_E164 = "key_pending_verify_e164"
    }
}

@Composable
fun AppContent(
    openConversationIdFromNotification: String? = null,
    onConsumeOpenConversation: () -> Unit = {},
    resumeVerificationTrigger: Int = 0,
    restoredPendingE164: String = "",
    onVerificationInProgressChanged: (inProgress: Boolean, e164Phone: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val initialCfSession = remember { CloudflareAuthClient.hydrateSession(context) }
    val cfSession by CloudflareAuthClient.sessionFlow.collectAsStateWithLifecycle(initialValue = initialCfSession)
    var useGuestMode by rememberSaveable { mutableStateOf(false) }
    var showSplash by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        CloudflareAuthClient.refreshSessionIfNeeded(context)
    }

    val user = currentUser
    val activeCfSession = cfSession
    var pendingLoginPhone by rememberSaveable { mutableStateOf("") }
    var pendingLoginCurrency by rememberSaveable {
        mutableStateOf(
            PhoneLoginHelper.getSavedCurrencyCode(context).ifBlank {
                CountryCurrencyHelper.detectDeviceCountry(context).currencyCode
            }
        )
    }
    if (showSplash) {
        ElijahSplashScreen(
            displayDurationMs = 5_000L,
            onFinished = { showSplash = false }
        )
    } else if (user != null) {
        val resolvedPhone = remember(user.uid, user.phoneNumber, activeCfSession?.user?.phone, pendingLoginPhone) {
            user.phoneNumber?.takeIf { it.isNotBlank() }
                ?: activeCfSession?.user?.phone?.takeIf { it.isNotBlank() }
                ?: pendingLoginPhone.ifBlank { PhoneLoginHelper.consumePendingPhone(context).orEmpty() }
        }
        val resolvedCurrency = remember(user.uid, resolvedPhone, pendingLoginCurrency) {
            val saved = PhoneLoginHelper.getSavedCurrencyCode(context)
            when {
                resolvedPhone.trim().startsWith("+") -> CountryCurrencyHelper.resolveFromPhone(resolvedPhone).currencyCode
                pendingLoginCurrency.isNotBlank() -> pendingLoginCurrency
                saved.isNotBlank() -> saved
                else -> CountryCurrencyHelper.detectDeviceCountry(context).currencyCode
            }
        }
        key(user.uid) {
            ElijahMainShell(
                currentUserId = user.uid,
                isGuestMode = false,
                initialDisplayName = user.displayName?.takeIf { it.isNotBlank() } ?: activeCfSession?.user?.displayName,
                initialPhotoUrl = user.photoUrl?.toString(),
                initialEmail = user.email?.takeIf { it.isNotBlank() } ?: activeCfSession?.user?.email,
                initialPhoneNumber = resolvedPhone.takeIf { it.isNotBlank() },
                initialCurrencyCode = resolvedCurrency,
                openConversationIdFromNotification = openConversationIdFromNotification,
                onConsumeOpenConversation = onConsumeOpenConversation,
                onSignOut = {
                    useGuestMode = false
                    pendingLoginPhone = ""
                    PhoneLoginHelper.clearAllSavedPhones(context)
                    scope.launch {
                        AuthManager.signOut(context)
                    }
                },
                onSignedInFromGuest = {}
            )
        }
    } else if (activeCfSession != null) {
        val cfUser = activeCfSession.user
        val resolvedPhone = cfUser.phone.ifBlank { pendingLoginPhone }
        val resolvedCurrency = cfUser.currencyCode.ifBlank {
            if (resolvedPhone.startsWith("+")) CountryCurrencyHelper.resolveFromPhone(resolvedPhone).currencyCode
            else pendingLoginCurrency
        }
        key("cf_${cfUser.uid}") {
            ElijahMainShell(
                currentUserId = cfUser.uid,
                isGuestMode = true,
                initialDisplayName = cfUser.displayName.ifBlank { "Elijah User" },
                initialPhotoUrl = null,
                initialEmail = cfUser.email.takeIf { it.isNotBlank() },
                initialPhoneNumber = resolvedPhone.takeIf { it.isNotBlank() },
                initialCurrencyCode = resolvedCurrency,
                openConversationIdFromNotification = openConversationIdFromNotification,
                onConsumeOpenConversation = onConsumeOpenConversation,
                onSignOut = {
                    useGuestMode = false
                    pendingLoginPhone = ""
                    PhoneLoginHelper.clearAllSavedPhones(context)
                    scope.launch {
                        AuthManager.signOut(context)
                    }
                },
                onSignedInFromGuest = { useGuestMode = false }
            )
        }
    } else if (useGuestMode) {
        val resolvedCurrency = remember(pendingLoginPhone, pendingLoginCurrency) {
            when {
                pendingLoginPhone.trim().startsWith("+") -> CountryCurrencyHelper.resolveFromPhone(pendingLoginPhone).currencyCode
                pendingLoginCurrency.isNotBlank() -> pendingLoginCurrency
                else -> CountryCurrencyHelper.detectDeviceCountry(context).currencyCode
            }
        }
        key(GuestLocalStore.GUEST_USER_ID) {
            ElijahMainShell(
                currentUserId = GuestLocalStore.GUEST_USER_ID,
                isGuestMode = true,
                initialDisplayName = "Guest Creator",
                initialPhotoUrl = null,
                initialEmail = null,
                initialPhoneNumber = pendingLoginPhone.takeIf { it.isNotBlank() },
                initialCurrencyCode = resolvedCurrency,
                onSignOut = {
                    useGuestMode = false
                    pendingLoginPhone = ""
                    PhoneLoginHelper.clearAllSavedPhones(context)
                },
                onSignedInFromGuest = { useGuestMode = false }
            )
        }
    } else {
        AuthScreen(
            resumeVerificationTrigger = resumeVerificationTrigger,
            restoredPendingE164 = restoredPendingE164,
            onVerificationInProgressChanged = onVerificationInProgressChanged,
            onPhoneSubmitted = { phone -> pendingLoginPhone = phone },
            onCountryCurrencySelected = { country -> pendingLoginCurrency = country.currencyCode },
            onCloudflareAuthenticated = { session ->
                useGuestMode = false
                if (session.user.phone.isNotBlank()) pendingLoginPhone = session.user.phone
                if (session.user.currencyCode.isNotBlank()) pendingLoginCurrency = session.user.currencyCode
            },
            onContinueAsGuest = { phone ->
                onVerificationInProgressChanged(false, "")
                PhoneLoginHelper.setVerificationInProgress(context, false)
                pendingLoginPhone = phone
                useGuestMode = true
            }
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
    initialPhoneNumber: String? = null,
    initialCurrencyCode: String? = null,
    openConversationIdFromNotification: String? = null,
    onConsumeOpenConversation: () -> Unit = {},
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
                    initialEmail = initialEmail,
                    initialPhoneNumber = initialPhoneNumber,
                    initialCurrencyCode = initialCurrencyCode
                )
            }
        }
    )

    val liveStoriesViewModel: LiveAndStoriesViewModel = viewModel(
        key = "live_stories_${currentUserId}_${isGuestMode}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                LiveAndStoriesViewModel(
                    repository = LiveAndStoriesRepository(
                        context = app,
                        userId = currentUserId,
                        isGuestMode = isGuestMode
                    ),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val activeLiveStreams by liveStoriesViewModel.activeLiveStreams.collectAsStateWithLifecycle()
    val storyGroups by liveStoriesViewModel.storyGroups.collectAsStateWithLifecycle()
    val activeLiveComments by liveStoriesViewModel.activeLiveComments.collectAsStateWithLifecycle()
    val hostLiveStream by liveStoriesViewModel.hostStream.collectAsStateWithLifecycle()
    val isStartingLive by liveStoriesViewModel.isStartingLive.collectAsStateWithLifecycle()
    val isPublishingStory by liveStoriesViewModel.isPublishingStory.collectAsStateWithLifecycle()
    val liveStatusMessage by liveStoriesViewModel.statusMessage.collectAsStateWithLifecycle()

    val liveStageShopViewModel: LiveStageAndShopViewModel = viewModel(
        key = "live_stage_shop_${currentUserId}_${isGuestMode}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                LiveStageAndShopViewModel(
                    repository = LiveStageAndShopRepository(
                        context = app,
                        userId = currentUserId,
                        isGuestMode = isGuestMode
                    ),
                    currentUserId = currentUserId
                )
            }
        }
    )
    val liveGuests by liveStageShopViewModel.guests.collectAsStateWithLifecycle()
    val liveShopItems by liveStageShopViewModel.shopItems.collectAsStateWithLifecycle()
    val liveShopOrders by liveStageShopViewModel.shopOrders.collectAsStateWithLifecycle()
    val isLiveShopProcessing by liveStageShopViewModel.isProcessing.collectAsStateWithLifecycle()
    val liveStageShopStatusMessage by liveStageShopViewModel.statusMessage.collectAsStateWithLifecycle()

    val giftViewModel: GiftViewModel = viewModel(
        key = "gifts_${currentUserId}_${isGuestMode}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                GiftViewModel(
                    repository = GiftRepository(
                        context = app,
                        userId = currentUserId,
                        isGuestMode = isGuestMode
                    ),
                    currentUserId = currentUserId
                )
            }
        }
    )
    val giftWallet by giftViewModel.giftWallet.collectAsStateWithLifecycle()
    val myGiftTransactions by giftViewModel.myGiftTransactions.collectAsStateWithLifecycle()
    val liveRoomLeaderboard by giftViewModel.liveRoomLeaderboard.collectAsStateWithLifecycle()
    val activeGiftBurst by giftViewModel.activeBurst.collectAsStateWithLifecycle()
    val isGiftProcessing by giftViewModel.isProcessing.collectAsStateWithLifecycle()
    val giftStatusMessage by giftViewModel.statusMessage.collectAsStateWithLifecycle()

    val marketplaceViewModel: MarketplaceViewModel = viewModel(
        key = "marketplace_${currentUserId}_${isGuestMode}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                MarketplaceViewModel(
                    repository = MarketplaceRepository(
                        context = app,
                        userId = currentUserId,
                        isGuestMode = isGuestMode,
                        guestStore = viewModel.guestLocalStore()
                    ),
                    currentUserId = currentUserId
                )
            }
        }
    )
    val marketItems by marketplaceViewModel.marketItems.collectAsStateWithLifecycle()
    val marketOrders by marketplaceViewModel.marketOrders.collectAsStateWithLifecycle()
    val isMarketProcessing by marketplaceViewModel.isProcessing.collectAsStateWithLifecycle()
    val marketStatusMessage by marketplaceViewModel.statusMessage.collectAsStateWithLifecycle()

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
    val publicChannels by viewModel.publicChannels.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val userLookupEntries by viewModel.userLookupEntries.collectAsStateWithLifecycle()
    val myLookupPhone by viewModel.myLookupPhone.collectAsStateWithLifecycle()
    val registeredPhone = myLookupPhone
        .ifBlank { initialPhoneNumber.orEmpty() }
        .ifBlank { PhoneLoginHelper.getRegisteredPhone(context) }
        .trim()
    val isAutoSyncingContacts by viewModel.isAutoSyncingContacts.collectAsStateWithLifecycle()
    val lastAutoSyncSummary by viewModel.lastAutoSyncSummary.collectAsStateWithLifecycle()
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
    val obPayState by viewModel.obPayState.collectAsStateWithLifecycle()
    val showCreateSheet by viewModel.showCreateSheet.collectAsStateWithLifecycle()
    val isPublishing by viewModel.isPublishing.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var overlayReelId by remember { mutableStateOf<String?>(null) }
    var showActivityOverlay by remember { mutableStateOf(false) }
    var showAddUserDirectory by remember { mutableStateOf(false) }
    var showLiveHub by remember { mutableStateOf(false) }
    var openGoLiveDirectly by remember { mutableStateOf(false) }
    var initialLiveStreamId by remember { mutableStateOf<String?>(null) }
    var activeStoryOwnerUid by remember { mutableStateOf<String?>(null) }
    var showCreateStory by remember { mutableStateOf(false) }
    var activeGiftTarget by remember { mutableStateOf<GiftTarget?>(null) }
    var giftSheetInitialTab by remember { mutableStateOf(0) }
    var showCoinTopUpSheet by remember { mutableStateOf(false) }
    var showGiftsHubSheet by remember { mutableStateOf(false) }
    var inboxInitialTab by remember { mutableStateOf(0) }
    var activeStudioTool by remember { mutableStateOf<StudioToolId?>(null) }
    var activeSoundTitle by remember { mutableStateOf<String?>(null) }
    var activeCreatorReel by remember { mutableStateOf<Reel?>(null) }
    var preselectedCreateSound by remember { mutableStateOf<String?>(null) }
    var preselectedCreateVideoUri by remember { mutableStateOf<Uri?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    var contactsPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val startupPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        ElijahNotificationHelper.ensureChannel(context)
        val contactsOk = results[Manifest.permission.READ_CONTACTS] == true ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
        contactsPermissionGranted = contactsOk
        if (contactsOk) {
            viewModel.syncDeviceContacts(context, force = true)
        }
    }

    LaunchedEffect(Unit) {
        ElijahNotificationHelper.ensureChannel(context)
        val toRequest = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !ElijahNotificationHelper.hasNotificationPermission(context)
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (!contactsPermissionGranted) {
                add(Manifest.permission.READ_CONTACTS)
            }
        }
        if (toRequest.isNotEmpty()) {
            startupPermissionsLauncher.launch(toRequest.toTypedArray())
        } else if (contactsPermissionGranted) {
            viewModel.syncDeviceContacts(context, force = true)
        }
    }

    // Automatically re-sync phone contacts whenever the address book changes or app resumes
    DisposableEffect(contactsPermissionGranted, lifecycleOwner) {
        if (!contactsPermissionGranted) {
            return@DisposableEffect onDispose { }
        }
        val handler = Handler(Looper.getMainLooper())
        val syncRunnable = Runnable {
            viewModel.syncDeviceContacts(context, force = true)
        }
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                handler.removeCallbacks(syncRunnable)
                handler.postDelayed(syncRunnable, 1_500L)
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                ContactsContract.Contacts.CONTENT_URI,
                true,
                observer
            )
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.syncDeviceContacts(context, force = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            handler.removeCallbacks(syncRunnable)
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    // Open exact chat thread when launched or woken from a message notification
    LaunchedEffect(openConversationIdFromNotification, conversations) {
        val convId = openConversationIdFromNotification
        if (!convId.isNullOrBlank()) {
            showActivityOverlay = true
            inboxInitialTab = 0
            viewModel.openConversationById(convId)
            onConsumeOpenConversation()
        }
    }

    // Trigger single-shot notifications & floating reply banner for genuinely new unseen items
    var seenNotificationIds by remember { mutableStateOf<Set<String>?>(null) }
    var seenMessageKeys by remember { mutableStateOf<Set<String>?>(null) }
    var incomingMessageBanner by remember { mutableStateOf<ChatConversation?>(null) }
    val lastNotifiedConvAtMs = remember { mutableMapOf<String, Long>() }

    fun dismissBannerAndSilence(targetConv: ChatConversation?) {
        if (targetConv != null) {
            val msgKey = "conv_msg_${targetConv.id}_${targetConv.lastMessageAt}"
            ElijahNotificationHelper.markSeen(context, msgKey)
            ElijahNotificationHelper.markSeen(context, "banner_$msgKey")
            ElijahNotificationHelper.cancelConversationNotification(context, targetConv.id)
        }
        incomingMessageBanner = null
    }

    LaunchedEffect(activeConversation?.id, activeConversation?.lastMessageAt) {
        val openConv = activeConversation
        if (openConv != null) {
            val msgKey = "conv_msg_${openConv.id}_${openConv.lastMessageAt}"
            ElijahNotificationHelper.markSeen(context, msgKey)
            ElijahNotificationHelper.markSeen(context, "banner_$msgKey")
            ElijahNotificationHelper.cancelConversationNotification(context, openConv.id)
            if (incomingMessageBanner?.id == openConv.id) {
                incomingMessageBanner = null
            }
        }
    }

    // Once user opens the Activity/Notifications overlay, mark current alerts seen & cancel OS notifications
    LaunchedEffect(showActivityOverlay, notifications.size) {
        if (showActivityOverlay) {
            val alertIds = notifications.map { it.id }
            ElijahNotificationHelper.markAllSeen(context, alertIds)
            notifications.forEach { n ->
                val isMessage = n.type == com.example.data.model.NotificationType.MESSAGE
                val notifKey = if (isMessage && n.targetId.isNotBlank()) "conv_msg_${n.targetId}" else n.id
                ElijahNotificationHelper.cancelNotification(context, notifKey)
            }
        }
    }

    LaunchedEffect(notifications, activeConversation, showActivityOverlay) {
        val prev = seenNotificationIds
        val currentIds = notifications.map { it.id }.toSet()
        if (prev == null) {
            // First snapshot on launch: baseline existing alerts so old items never spam on open.
            ElijahNotificationHelper.markAllSeen(context, currentIds)
        } else {
            val nowMs = System.currentTimeMillis()
            notifications
                .filter { !it.isRead && !prev.contains(it.id) && !ElijahNotificationHelper.hasBeenSeen(context, it.id) }
                .take(3)
                .forEach { n ->
                    val isMessage = n.type == com.example.data.model.NotificationType.MESSAGE
                    val convId = if (isMessage) n.targetId.takeIf { it.isNotBlank() } else null
                    val isCurrentlyOpenChat = convId != null && activeConversation?.id == convId
                    val isViewingActivity = showActivityOverlay && !isMessage
                    val recentlyNotified = convId != null &&
                        (nowMs - (lastNotifiedConvAtMs[convId] ?: 0L)) < 10_000L
                    if (isCurrentlyOpenChat || isViewingActivity) {
                        ElijahNotificationHelper.markSeen(context, n.id)
                        ElijahNotificationHelper.cancelNotification(
                            context,
                            convId?.let { "conv_msg_$it" } ?: n.id
                        )
                    } else if (!recentlyNotified) {
                        if (convId != null) {
                            lastNotifiedConvAtMs[convId] = nowMs
                        }
                        ElijahNotificationHelper.showNotification(
                            context = context,
                            title = n.title,
                            body = n.body,
                            notificationKey = convId?.let { "conv_msg_$it" } ?: n.id,
                            conversationId = convId,
                            wakeUpApp = isMessage,
                            alertKey = n.id
                        )
                    } else {
                        ElijahNotificationHelper.markSeen(context, n.id)
                    }
                }
        }
        seenNotificationIds = currentIds
    }

    // Backup single-shot alert from live conversation snapshots (persisted dedup so seen messages never re-alert)
    LaunchedEffect(conversations, activeConversation, currentUserId) {
        val prevKeys = seenMessageKeys
        val latestKeys = conversations.map { "conv_msg_${it.id}_${it.lastMessageAt}" }.toSet()
        if (prevKeys == null) {
            // Baseline existing conversation messages so they never re-disturb on restart/relogin.
            ElijahNotificationHelper.markAllSeen(context, latestKeys)
        } else {
            val nowMs = System.currentTimeMillis()
            conversations
                .filter { conv ->
                    val key = "conv_msg_${conv.id}_${conv.lastMessageAt}"
                    !prevKeys.contains(key) &&
                        !ElijahNotificationHelper.hasBeenSeen(context, key) &&
                        conv.lastMessageAt > 0L &&
                        conv.lastMessageSenderId.isNotBlank() &&
                        conv.lastMessageSenderId != currentUserId &&
                        conv.unreadCountFor(currentUserId) > 0L
                }
                .take(3)
                .forEach { conv ->
                    val key = "conv_msg_${conv.id}_${conv.lastMessageAt}"
                    val bannerKey = "banner_$key"
                    if (activeConversation?.id == conv.id) {
                        ElijahNotificationHelper.markSeen(context, key)
                        ElijahNotificationHelper.markSeen(context, bannerKey)
                        ElijahNotificationHelper.cancelConversationNotification(context, conv.id)
                    } else {
                        if (!ElijahNotificationHelper.hasBeenSeen(context, bannerKey)) {
                            ElijahNotificationHelper.markSeen(context, bannerKey)
                            incomingMessageBanner = conv
                        }
                        val recentlyNotified = (nowMs - (lastNotifiedConvAtMs[conv.id] ?: 0L)) < 10_000L
                        if (!recentlyNotified) {
                            lastNotifiedConvAtMs[conv.id] = nowMs
                            ElijahNotificationHelper.showNotification(
                                context = context,
                                title = conv.otherName(currentUserId).ifBlank { "New message" },
                                body = conv.lastMessage.ifBlank { "Sent you a message" },
                                notificationKey = "conv_msg_${conv.id}",
                                conversationId = conv.id,
                                wakeUpApp = true,
                                alertKey = key
                            )
                        } else {
                            ElijahNotificationHelper.markSeen(context, key)
                        }
                    }
                }
        }
        seenMessageKeys = latestKeys
    }

    var localToastMessage by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage, liveStatusMessage, liveStageShopStatusMessage, giftStatusMessage, marketStatusMessage, localToastMessage) {
        val msg = localToastMessage
            ?: marketStatusMessage
            ?: giftStatusMessage
            ?: liveStageShopStatusMessage
            ?: liveStatusMessage
            ?: statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            localToastMessage = null
            if (marketStatusMessage != null) marketplaceViewModel.consumeStatusMessage()
            if (giftStatusMessage != null) giftViewModel.consumeStatusMessage()
            if (liveStageShopStatusMessage != null) liveStageShopViewModel.consumeStatusMessage()
            if (liveStatusMessage != null) liveStoriesViewModel.consumeStatusMessage()
            if (statusMessage != null) viewModel.clearStatusMessage()
        }
    }

    if (showCreateStory) {
        BackHandler { showCreateStory = false }
    } else if (activeStoryOwnerUid != null) {
        BackHandler { activeStoryOwnerUid = null }
    } else if (showLiveHub && hostLiveStream == null && activeConversation == null && !showActivityOverlay) {
        BackHandler {
            showLiveHub = false
            openGoLiveDirectly = false
            initialLiveStreamId = null
        }
    } else if (activeConversation != null) {
        BackHandler { viewModel.closeConversation() }
    } else if (overlayReelId != null) {
        BackHandler { overlayReelId = null }
    } else if (activeStudioTool != null) {
        BackHandler { activeStudioTool = null }
    } else if (showDiscoverOverlay) {
        BackHandler { viewModel.closeDiscoverOverlay() }
    } else if (showActivityOverlay) {
        BackHandler {
            if (showAddUserDirectory) {
                showAddUserDirectory = false
            } else {
                showActivityOverlay = false
            }
        }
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

    val mainTabs = remember { listOf(MainTab.FEED, MainTab.MARKET, MainTab.ELIJAH, MainTab.SERVICES, MainTab.PROFILE) }
    val mainPagerState = rememberPagerState(
        initialPage = mainTabs.indexOf(selectedTab).coerceAtLeast(0),
        pageCount = { mainTabs.size }
    )
    LaunchedEffect(selectedTab) {
        val targetIndex = mainTabs.indexOf(selectedTab).coerceAtLeast(0)
        if (mainPagerState.currentPage != targetIndex && !mainPagerState.isScrollInProgress) {
            mainPagerState.animateScrollToPage(targetIndex)
        }
    }
    LaunchedEffect(mainPagerState) {
        snapshotFlow { mainPagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val tab = mainTabs.getOrNull(page) ?: return@collect
                if (tab != viewModel.selectedTab.value) {
                    viewModel.selectTab(tab)
                }
            }
    }
    val selectMainTab: (MainTab) -> Unit = { tab ->
        viewModel.selectTab(tab)
        val idx = mainTabs.indexOf(tab).coerceAtLeast(0)
        if (mainPagerState.currentPage != idx) {
            shellScope.launch {
                mainPagerState.animateScrollToPage(idx)
            }
        }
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
                        onSelectTab = selectMainTab,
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
                        onSelectTab = selectMainTab,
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
                            onOpenGift = {
                                val peerUid = openConv.otherUid(currentUserId)
                                val peerName = openConv.otherName(currentUserId).ifBlank { "Friend" }
                                val peerHandle = openConv.otherHandle(currentUserId).ifBlank { "@friend" }
                                giftSheetInitialTab = 0
                                activeGiftTarget = GiftTarget(
                                    recipientUid = peerUid,
                                    recipientName = peerName,
                                    recipientHandle = peerHandle,
                                    sourceType = "CHAT",
                                    sourceId = openConv.id,
                                    contextLabel = "Direct Chat gift"
                                )
                            },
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
                            },
                            onOpenGift = { reel ->
                                giftSheetInitialTab = 0
                                activeGiftTarget = GiftTarget(
                                    recipientUid = reel.userId.ifBlank { currentUserId },
                                    recipientName = reel.creatorName.ifBlank { reel.creatorHandle },
                                    recipientHandle = reel.creatorHandle,
                                    sourceType = "REEL",
                                    sourceId = reel.id,
                                    contextLabel = "Reel by ${reel.creatorHandle}"
                                )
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
                                publicChannels = publicChannels,
                                notifications = notifications,
                                onSelectReel = { reel -> overlayReelId = reel.id },
                                onOpenConversation = viewModel::openConversation,
                                onCreateGroup = viewModel::createGroup,
                                onCreateChannel = viewModel::createChannel,
                                onJoinChannel = viewModel::joinChannel,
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
                                onToggleContactFavorite = viewModel::toggleContactFavorite,
                                onDeleteContact = viewModel::deleteContact,
                                onSyncDeviceContacts = {
                                    contactsPermissionGranted = true
                                    viewModel.syncDeviceContacts(context, force = true)
                                },
                                isAutoSyncingContacts = isAutoSyncingContacts,
                                autoSyncSummary = lastAutoSyncSummary,
                                onMarkNotificationRead = viewModel::markNotificationRead,
                                onMarkAllNotificationsRead = viewModel::markAllNotificationsRead,
                                onDeleteNotification = viewModel::deleteNotification,
                                onOpenConversationById = viewModel::openConversationById,
                                onOpenServices = {
                                    showAddUserDirectory = false
                                    showActivityOverlay = false
                                    viewModel.openServicesSection(ServiceSection.BANKING)
                                },
                                initialTab = inboxInitialTab,
                                showAddUserDirectory = showAddUserDirectory,
                                onShowAddUserDirectoryChange = { showAddUserDirectory = it },
                                storyGroups = storyGroups,
                                activeLiveStreams = activeLiveStreams,
                                onAddStoryClick = { showCreateStory = true },
                                onOpenStoryGroup = { group -> activeStoryOwnerUid = group.userId },
                                onOpenLiveStream = { stream ->
                                    initialLiveStreamId = stream.id
                                    openGoLiveDirectly = false
                                    showLiveHub = true
                                },
                                onGoLiveClick = {
                                    initialLiveStreamId = null
                                    openGoLiveDirectly = true
                                    showLiveHub = true
                                }
                            )
                            IconButton(
                                onClick = {
                                    if (showAddUserDirectory) {
                                        showAddUserDirectory = false
                                    } else {
                                        showActivityOverlay = false
                                    }
                                },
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
                                    contentDescription = if (showAddUserDirectory) "Back to chats" else "Back",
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
                        HorizontalPager(
                            state = mainPagerState,
                            beyondViewportPageCount = 0,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("main_tabs_horizontal_pager")
                        ) { page ->
                            when (mainTabs[page]) {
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
                                unreadInboxCount = unreadMessagesCount,
                                onOpenInbox = {
                                    inboxInitialTab = 0
                                    showAddUserDirectory = false
                                    showActivityOverlay = true
                                },
                                unreadMessagesCount = unreadMessagesCount,
                                onOpenMessages = {
                                    inboxInitialTab = 0
                                    showAddUserDirectory = false
                                    showActivityOverlay = true
                                },
                                activeLiveCount = activeLiveStreams.size,
                                activeLiveStreams = activeLiveStreams,
                                hasUnviewedStories = storyGroups.any { it.hasUnviewed },
                                onOpenLive = {
                                    initialLiveStreamId = null
                                    openGoLiveDirectly = false
                                    showLiveHub = true
                                },
                                onOpenLiveStream = { stream ->
                                    initialLiveStreamId = stream.id
                                    openGoLiveDirectly = false
                                    showLiveHub = true
                                },
                                onMessageLiveHost = { stream ->
                                    if (stream.hostUid.isBlank() || stream.hostUid == currentUserId) {
                                        inboxInitialTab = 0
                                        showAddUserDirectory = false
                                        showActivityOverlay = true
                                    } else {
                                        val target = people.firstOrNull { it.ownerUid == stream.hostUid }
                                            ?: PersonAccount(
                                                id = stream.hostUid,
                                                ownerUid = stream.hostUid,
                                                name = stream.hostName.ifBlank { "Creator" },
                                                handle = stream.hostHandle.ifBlank { "@creator" }
                                            )
                                        viewModel.startChatWithUser(target)
                                    }
                                },
                                onGiftLiveHost = { stream ->
                                    giftViewModel.observeLiveStream(stream.id)
                                    giftSheetInitialTab = 0
                                    activeGiftTarget = GiftTarget(
                                        recipientUid = stream.hostUid.ifBlank { currentUserId },
                                        recipientName = stream.hostName,
                                        recipientHandle = stream.hostHandle,
                                        sourceType = "LIVE",
                                        sourceId = stream.id,
                                        contextLabel = "LIVE • ${stream.title.ifBlank { stream.category }}"
                                    )
                                },
                                onOpenStories = {
                                    val unviewed = storyGroups.firstOrNull { it.hasUnviewed } ?: storyGroups.firstOrNull()
                                    if (unviewed != null) {
                                        activeStoryOwnerUid = unviewed.userId
                                    } else {
                                        showCreateStory = true
                                    }
                                },
                                onOpenGift = { reel ->
                                    giftSheetInitialTab = 0
                                    activeGiftTarget = GiftTarget(
                                        recipientUid = reel.userId.ifBlank { currentUserId },
                                        recipientName = reel.creatorName.ifBlank { reel.creatorHandle },
                                        recipientHandle = reel.creatorHandle,
                                        sourceType = "REEL",
                                        sourceId = reel.id,
                                        contextLabel = "Reel by ${reel.creatorHandle}"
                                    )
                                }
                            )

                            MainTab.MARKET -> MarketplaceScreen(
                                items = marketItems,
                                orders = marketOrders,
                                currentUserId = currentUserId,
                                isGuestMode = isGuestMode,
                                bankAccount = bankAccount,
                                people = people,
                                defaultUserName = userProfile?.displayName.orEmpty().ifBlank { initialDisplayName ?: "Elijah User" },
                                defaultUserHandle = userProfile?.handle.orEmpty().ifBlank { "@elijah_user" },
                                defaultUserPhone = registeredPhone,
                                isProcessing = isMarketProcessing,
                                onRequireSignIn = onSignOut,
                                onCreateListing = { title, desc, cat, cond, loc, priceUgx, feeUgx, days, stock, emoji, sellerName, sellerHandle, sellerPhone, sellerWalletId, ctx, imageUri, imageUrl, originCountryIso, onDone ->
                                    marketplaceViewModel.createListing(
                                        title = title,
                                        description = desc,
                                        category = cat,
                                        condition = cond,
                                        location = loc,
                                        priceUgx = priceUgx,
                                        deliveryFeeUgx = feeUgx,
                                        estimatedDays = days,
                                        stock = stock,
                                        emoji = emoji,
                                        sellerName = sellerName,
                                        sellerHandle = sellerHandle,
                                        sellerPhone = sellerPhone,
                                        sellerWalletId = sellerWalletId,
                                        context = ctx,
                                        imageUri = imageUri,
                                        imageUrl = imageUrl,
                                        originCountryIso = originCountryIso,
                                        onSuccess = { onDone() }
                                    )
                                },
                                onEditListing = { item, title, desc, cat, cond, loc, priceUgx, feeUgx, days, stock, emoji, ctx, newUri, keepBase64, imageUrl, originCountryIso, onDone ->
                                    marketplaceViewModel.editListing(
                                        item = item,
                                        title = title,
                                        description = desc,
                                        category = cat,
                                        condition = cond,
                                        location = loc,
                                        priceUgx = priceUgx,
                                        deliveryFeeUgx = feeUgx,
                                        estimatedDays = days,
                                        stock = stock,
                                        emoji = emoji,
                                        context = ctx,
                                        newImageUri = newUri,
                                        keepExistingBase64 = keepBase64,
                                        imageUrl = imageUrl,
                                        originCountryIso = originCountryIso,
                                        onSuccess = { onDone() }
                                    )
                                },
                                onUpdateListingStockOrStatus = marketplaceViewModel::updateListingStockOrStatus,
                                onDeleteListing = marketplaceViewModel::deleteListing,
                                onMessageSeller = { item ->
                                    if (item.sellerUid.isNotBlank() && item.sellerUid != currentUserId) {
                                        val target = people.firstOrNull { it.ownerUid == item.sellerUid }
                                            ?: PersonAccount(
                                                id = item.sellerUid,
                                                ownerUid = item.sellerUid,
                                                name = item.sellerName.ifBlank { "Seller" },
                                                handle = item.sellerHandle.ifBlank { "@seller" }
                                            )
                                        viewModel.startChatWithUser(target)
                                    }
                                },
                                onPayFirstWithWallet = { item, qty, buyerName, buyerPhone, address, note, walletDocId, viewerCountryIso, onDone ->
                                    marketplaceViewModel.payFirstWithWallet(
                                        item = item,
                                        quantity = qty,
                                        buyerName = buyerName,
                                        buyerPhone = buyerPhone,
                                        deliveryAddress = address,
                                        deliveryNote = note,
                                        buyerWalletDocId = walletDocId,
                                        viewerCountryIso = viewerCountryIso,
                                        onOrderCreated = { onDone() }
                                    )
                                },
                                onPayFirstWithMobileMoney = { item, qty, buyerName, paymentPhone, address, note, viewerCountryIso, onDone ->
                                    marketplaceViewModel.payFirstWithMobileMoney(
                                        item = item,
                                        quantity = qty,
                                        buyerName = buyerName,
                                        buyerEmail = initialEmail.orEmpty(),
                                        paymentPhone = paymentPhone,
                                        deliveryAddress = address,
                                        deliveryNote = note,
                                        viewerCountryIso = viewerCountryIso,
                                        registeredPhone = registeredPhone,
                                        onOrderCreated = { _, _ -> onDone() }
                                    )
                                },
                                onCompletePendingOrderWithWallet = marketplaceViewModel::completePendingOrderWithWallet,
                                onAdvanceDelivery = marketplaceViewModel::advanceDelivery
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
                                onDeleteTechProject = viewModel::deleteTechProject,
                                userProfile = userProfile,
                                bankAccount = bankAccount,
                                people = people,
                                defaultPhone = registeredPhone,
                                defaultCustomerName = userProfile?.displayName.orEmpty().ifBlank { bankAccount?.accountHolder.orEmpty() },
                                defaultCustomerEmail = initialEmail.orEmpty(),
                                obPayState = obPayState,
                                onPurchaseLabWithWallet = viewModel::purchaseLabPassWithWallet,
                                onPurchaseLabWithElijah = { tier, phone, name, email ->
                                    viewModel.collectObPayPayment(
                                        phone = phone,
                                        amount = tier.priceUgx,
                                        customerName = name,
                                        customerEmail = email,
                                        reference = ObPayClient.generateReference(),
                                        purpose = ObPayPurpose.LAB_SERVICE,
                                        targetId = tier.name,
                                        targetLabel = tier.label
                                    )
                                },
                                onClearObPayResult = viewModel::clearObPayLastResult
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
                                onOpenActivity = {
                                    inboxInitialTab = 0
                                    showAddUserDirectory = false
                                    showActivityOverlay = true
                                },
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
                                onOpenStudio = { tool -> activeStudioTool = tool },
                                obPayState = obPayState,
                                defaultObPayPhone = registeredPhone,
                                defaultObPayName = userProfile?.displayName.orEmpty().ifBlank { bankAccount?.accountHolder.orEmpty() },
                                defaultObPayEmail = initialEmail.orEmpty(),
                                onCollectObPayPayment = viewModel::collectObPayPayment,
                                onClearObPayResult = viewModel::clearObPayLastResult
                            )

                            MainTab.PROFILE -> ProfileScreen(
                                userProfile = userProfile,
                                myReels = myReels,
                                publicReelsState = publicReelsState,
                                likedReelIds = likedReelIds,
                                savedReelIds = savedReelIds,
                                followingCount = followingIds.size,
                                unreadAlertsCount = unreadMessagesCount,
                                accountNumber = bankAccount?.accountNumber.orEmpty(),
                                phoneNumber = myLookupPhone,
                                isPhoneVerified = !isGuestMode && PhoneLoginHelper.isPhoneVerified(context, myLookupPhone),
                                giftCoins = giftWallet.coinBalance,
                                giftDiamonds = giftWallet.diamondsEarned,
                                onOpenGiftsHub = { showGiftsHubSheet = true },
                                onUpdateProfile = viewModel::updateProfile,
                                onUploadProfilePhoto = { uri -> viewModel.updateProfilePhoto(context, uri) },
                                onRemoveProfilePhoto = viewModel::removeProfilePhoto,
                                onDeleteReel = viewModel::deleteMyReel,
                                onSelectReel = { reel -> overlayReelId = reel.id },
                                onOpenActivity = {
                                    inboxInitialTab = 0
                                    showAddUserDirectory = false
                                    showActivityOverlay = true
                                },
                                onVerifyPhoneSaved = { verifiedPhone ->
                                    viewModel.registerMyLookupPhone(verifiedPhone)
                                    localToastMessage = "Phone number $verifiedPhone verified!"
                                },
                                onSignOut = onSignOut,
                                onDeleteAccount = {
                                    shellScope.launch {
                                        AuthManager.deleteAccount(
                                            context = context,
                                            accountNumber = bankAccount?.accountNumber.orEmpty(),
                                            handle = userProfile?.handle.orEmpty(),
                                            phone = registeredPhone
                                        ).onSuccess {
                                            localToastMessage = "Your account has been deleted."
                                            onSignOut()
                                        }.onFailure { err ->
                                            localToastMessage = err.localizedMessage
                                                ?: "Could not delete your account right now. Please try again."
                                        }
                                    }
                                },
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
                onPublish = { localUri, remoteUrl, caption, sound, tags, accentHex, visibility, imageUri ->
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
                        },
                        pickedImageUri = imageUri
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

        // Global TikTok-style LIVE Hub & Broadcast Room overlay
        if ((showLiveHub || hostLiveStream != null) && activeConversation == null && !showActivityOverlay) {
            LiveHubAndRoomScreen(
                streams = activeLiveStreams,
                activeComments = activeLiveComments,
                hostStream = hostLiveStream,
                currentUserId = currentUserId,
                myDisplayName = userProfile?.displayName ?: initialDisplayName.orEmpty().ifBlank { "Creator" },
                myHandle = userProfile?.handle.orEmpty().ifBlank { "@creator" },
                isStartingLive = isStartingLive,
                initialStreamId = initialLiveStreamId,
                startInGoLiveSetup = openGoLiveDirectly,
                guests = liveGuests,
                shopItems = liveShopItems,
                shopOrders = liveShopOrders,
                walletBalanceUsd = bankAccount?.balance ?: 0.0,
                people = people,
                userLookupEntries = userLookupEntries,
                isShopProcessing = isLiveShopProcessing,
                onClose = {
                    showLiveHub = false
                    openGoLiveDirectly = false
                    initialLiveStreamId = null
                },
                onJoinStream = { stream ->
                    giftViewModel.observeLiveStream(stream.id)
                    liveStageShopViewModel.observeStream(stream.id)
                    liveStoriesViewModel.joinLiveStream(
                        stream = stream,
                        viewerName = userProfile?.displayName ?: initialDisplayName.orEmpty().ifBlank { "Viewer" },
                        viewerHandle = userProfile?.handle.orEmpty().ifBlank { "@viewer" }
                    )
                },
                onLeaveStream = {
                    giftViewModel.observeLiveStream(null)
                    liveStageShopViewModel.observeStream(null)
                    liveStoriesViewModel.leaveLiveStream()
                },
                onStartLive = { title, category, accentHex, stageUrl ->
                    liveStoriesViewModel.startLiveStream(
                        title = title,
                        category = category,
                        hostName = userProfile?.displayName ?: initialDisplayName.orEmpty().ifBlank { "Creator" },
                        hostHandle = userProfile?.handle.orEmpty().ifBlank { "@creator" },
                        accentColorHex = accentHex,
                        stageVideoUrl = stageUrl,
                        onStarted = { started ->
                            giftViewModel.observeLiveStream(started.id)
                            liveStageShopViewModel.observeStream(started.id)
                        }
                    )
                },
                onEndHostLive = {
                    liveStoriesViewModel.endHostLiveStream {
                        giftViewModel.observeLiveStream(null)
                        liveStageShopViewModel.observeStream(null)
                        showLiveHub = false
                        openGoLiveDirectly = false
                    }
                },
                onToggleHostControls = { isMuted, isCamOn ->
                    liveStoriesViewModel.toggleHostControls(isMuted, isCamOn)
                },
                onSendComment = { streamId, text ->
                    liveStoriesViewModel.sendLiveComment(
                        streamId = streamId,
                        senderName = userProfile?.displayName ?: initialDisplayName.orEmpty().ifBlank { "Viewer" },
                        senderHandle = userProfile?.handle.orEmpty().ifBlank { "@viewer" },
                        text = text
                    )
                },
                onSendLikeBurst = { streamId, count ->
                    liveStoriesViewModel.sendLiveLikes(streamId, count)
                },
                onSendGift = { streamId, gift ->
                    liveStoriesViewModel.sendLiveGift(
                        streamId = streamId,
                        gift = gift,
                        senderName = userProfile?.displayName ?: initialDisplayName.orEmpty().ifBlank { "Viewer" },
                        senderHandle = userProfile?.handle.orEmpty().ifBlank { "@viewer" }
                    )
                },
                onOpenGiftSheet = { stream, initialTab ->
                    giftViewModel.observeLiveStream(stream.id)
                    giftSheetInitialTab = initialTab
                    activeGiftTarget = GiftTarget(
                        recipientUid = stream.hostUid.ifBlank { currentUserId },
                        recipientName = stream.hostName,
                        recipientHandle = stream.hostHandle,
                        sourceType = "LIVE",
                        sourceId = stream.id,
                        contextLabel = "LIVE • ${stream.title.ifBlank { stream.category }}"
                    )
                },
                onMessageHost = { stream ->
                    if (stream.hostUid.isBlank() || stream.hostUid == currentUserId) {
                        inboxInitialTab = 0
                        showAddUserDirectory = false
                        showActivityOverlay = true
                    } else {
                        val target = people.firstOrNull { it.ownerUid == stream.hostUid }
                            ?: PersonAccount(
                                id = stream.hostUid,
                                ownerUid = stream.hostUid,
                                name = stream.hostName.ifBlank { "Creator" },
                                handle = stream.hostHandle.ifBlank { "@creator" }
                            )
                        viewModel.startChatWithUser(target)
                    }
                },
                onOpenMessages = {
                    inboxInitialTab = 0
                    showAddUserDirectory = false
                    showActivityOverlay = true
                },
                onRequestJoinLive = { stream ->
                    val myName = userProfile?.displayName ?: initialDisplayName.orEmpty().ifBlank { "Viewer" }
                    val myHandle = userProfile?.handle.orEmpty().ifBlank { "@viewer" }
                    liveStageShopViewModel.requestToJoin(stream, myName, myHandle) { note ->
                        liveStoriesViewModel.sendLiveComment(stream.id, myName, myHandle, note)
                    }
                },
                onApproveOrDeclineGuest = { stream, guest, approve ->
                    val myName = userProfile?.displayName ?: initialDisplayName.orEmpty().ifBlank { "Host" }
                    val myHandle = userProfile?.handle.orEmpty().ifBlank { "@host" }
                    liveStageShopViewModel.approveOrDeclineRequest(stream.id, guest, approve) { note ->
                        liveStoriesViewModel.sendLiveComment(stream.id, myName, myHandle, note)
                    }
                },
                onInviteOrAddGuest = { stream, target, addDirectly ->
                    val myName = userProfile?.displayName ?: initialDisplayName.orEmpty().ifBlank { "Host" }
                    val myHandle = userProfile?.handle.orEmpty().ifBlank { "@host" }
                    liveStageShopViewModel.inviteOrAddUser(
                        stream = stream,
                        targetUid = target.uid,
                        displayName = target.displayName,
                        handle = target.handle,
                        addDirectly = addDirectly
                    ) { note ->
                        liveStoriesViewModel.sendLiveComment(stream.id, myName, myHandle, note)
                    }
                },
                onRespondToInvite = { stream, accept ->
                    val myName = userProfile?.displayName ?: initialDisplayName.orEmpty().ifBlank { "Viewer" }
                    val myHandle = userProfile?.handle.orEmpty().ifBlank { "@viewer" }
                    liveStageShopViewModel.respondToInvite(stream.id, accept) { note ->
                        liveStoriesViewModel.sendLiveComment(stream.id, myName, myHandle, note)
                    }
                },
                onRemoveOrLeaveGuest = { stream, guest ->
                    liveStageShopViewModel.removeOrLeaveGuest(stream.id, guest.userId, guest.displayName)
                },
                onToggleGuestMedia = { stream, guest, isMuted, isCameraOn ->
                    liveStageShopViewModel.toggleGuestMedia(stream.id, guest.userId, isMuted, isCameraOn)
                },
                onAddShopItem = { stream, title, desc, category, emoji, priceUsd, stock, pinImmediately, mediaType, imageUri, videoUri, videoUrl, onDone ->
                    val myName = userProfile?.displayName ?: initialDisplayName.orEmpty().ifBlank { "Seller" }
                    val myHandle = userProfile?.handle.orEmpty().ifBlank { "@seller" }
                    liveStageShopViewModel.addShopItem(
                        stream = stream,
                        sellerName = myName,
                        title = title,
                        description = desc,
                        category = category,
                        emoji = emoji,
                        priceUsd = priceUsd,
                        stock = stock,
                        pinImmediately = pinImmediately,
                        context = context,
                        mediaType = mediaType,
                        imageUri = imageUri,
                        videoUri = videoUri,
                        videoUrl = videoUrl,
                        onAdded = onDone,
                        onSystemNote = { note ->
                            liveStoriesViewModel.sendLiveComment(stream.id, myName, myHandle, note)
                        }
                    )
                },
                onPinShopItem = { stream, item, pin ->
                    liveStageShopViewModel.pinShopItem(stream.id, item, pin)
                },
                onRestockShopItem = { stream, item, newStock ->
                    liveStageShopViewModel.restockShopItem(stream.id, item.id, newStock)
                },
                onDeleteShopItem = { stream, item ->
                    liveStageShopViewModel.deleteShopItem(stream.id, item.id)
                },
                onBuyShopItem = { stream, item, qty ->
                    val myName = userProfile?.displayName ?: initialDisplayName.orEmpty().ifBlank { "Buyer" }
                    val myHandle = userProfile?.handle.orEmpty().ifBlank { "@buyer" }
                    liveStageShopViewModel.purchaseShopItem(
                        stream = stream,
                        item = item,
                        quantity = qty,
                        buyerName = myName,
                        onSystemNote = { note ->
                            liveStoriesViewModel.sendLiveComment(stream.id, myName, myHandle, note)
                        }
                    )
                }
            )
        }

        // Fullscreen 24-hour Status & Stories viewer overlay
        val activeStoryGroup = storyGroups.firstOrNull { it.userId == activeStoryOwnerUid }
        if (activeStoryGroup != null) {
            StoryViewerOverlay(
                group = activeStoryGroup,
                currentUserId = currentUserId,
                onClose = { activeStoryOwnerUid = null },
                onViewed = { story -> liveStoriesViewModel.markStoryViewed(story) },
                onReact = { storyId, emoji -> liveStoriesViewModel.reactToStory(storyId, emoji) },
                onDelete = { storyId -> liveStoriesViewModel.deleteStory(storyId) },
                onReplyToStory = { story, text ->
                    activeStoryOwnerUid = null
                    val target = people.firstOrNull { it.ownerUid == story.userId }
                    viewModel.sendStoryReplyToUser(
                        otherUid = story.userId,
                        otherName = target?.name ?: story.authorName,
                        otherHandle = target?.handle ?: story.authorHandle,
                        text = text,
                        replyToText = "Status: ${story.caption.ifBlank { story.mediaType }.take(60)}"
                    )
                },
                onOpenGift = { story ->
                    giftSheetInitialTab = 0
                    activeGiftTarget = GiftTarget(
                        recipientUid = story.userId,
                        recipientName = story.authorName,
                        recipientHandle = story.authorHandle,
                        sourceType = "STORY",
                        sourceId = story.id,
                        contextLabel = "24h Status gift"
                    )
                }
            )
        }

        // Fullscreen Create Status / Story composer overlay
        if (showCreateStory) {
            CreateStoryScreen(
                isPublishing = isPublishingStory,
                onClose = { showCreateStory = false },
                onPublish = { mediaType, caption, bgStart, bgEnd, privacy, imageUri, videoUrl ->
                    liveStoriesViewModel.publishStory(
                        context = context,
                        authorName = userProfile?.displayName ?: initialDisplayName.orEmpty().ifBlank { "Creator" },
                        authorHandle = userProfile?.handle.orEmpty().ifBlank { "@creator" },
                        mediaType = mediaType,
                        caption = caption,
                        backgroundHex = bgStart,
                        backgroundEndHex = bgEnd,
                        privacy = privacy,
                        imageUri = imageUri,
                        videoUrl = videoUrl,
                        onPublished = { showCreateStory = false }
                    )
                }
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

        // Global floating incoming message quick-reply banner (visible on any screen)
        val bannerConv = if (currentCall == null && currentIncoming == null) incomingMessageBanner else null
        IncomingMessageReplyBanner(
            conversation = bannerConv,
            currentUserId = currentUserId,
            onReply = { targetConv, replyText ->
                dismissBannerAndSilence(targetConv)
                val recipientName = targetConv.otherName(currentUserId).ifBlank { "friend" }
                viewModel.replyToConversation(
                    conversation = targetConv,
                    text = replyText,
                    replyToText = targetConv.lastMessage.take(60),
                    onSent = {
                        localToastMessage = "Replied to $recipientName"
                    }
                )
            },
            onAudioCall = { targetConv ->
                dismissBannerAndSilence(targetConv)
                viewModel.startCallForConversation(targetConv, "AUDIO")
            },
            onVideoCall = { targetConv ->
                dismissBannerAndSilence(targetConv)
                viewModel.startCallForConversation(targetConv, "VIDEO")
            },
            onGift = { targetConv ->
                dismissBannerAndSilence(targetConv)
                giftSheetInitialTab = 0
                activeGiftTarget = GiftTarget(
                    recipientUid = targetConv.otherUid(currentUserId),
                    recipientName = targetConv.otherName(currentUserId),
                    recipientHandle = targetConv.otherHandle(currentUserId),
                    sourceType = "CHAT",
                    sourceId = targetConv.id,
                    contextLabel = "Direct Chat gift"
                )
            },
            onOpenChat = { targetConv ->
                dismissBannerAndSilence(targetConv)
                viewModel.openConversation(targetConv)
            },
            onDismiss = {
                dismissBannerAndSilence(bannerConv)
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Universal Gifting Sheet (LIVE / Reels / Stories / Chat)
        val giftTarget = activeGiftTarget
        if (giftTarget != null) {
            UniversalGiftBottomSheet(
                target = giftTarget,
                giftWallet = giftWallet,
                walletBalanceUsd = bankAccount?.balance ?: 0.0,
                leaderboard = if (giftTarget.sourceType == "LIVE") liveRoomLeaderboard else emptyList(),
                initialTab = giftSheetInitialTab,
                isProcessing = isGiftProcessing,
                onSendGift = { gift, qty, note ->
                    val myName = userProfile?.displayName ?: initialDisplayName.orEmpty().ifBlank { "Supporter" }
                    val myHandle = userProfile?.handle.orEmpty().ifBlank { "@supporter" }
                    giftViewModel.sendGift(
                        target = giftTarget,
                        gift = gift,
                        quantity = qty,
                        note = note,
                        senderName = myName,
                        senderHandle = myHandle,
                        onSent = { tx ->
                            activeGiftTarget = null
                            if (tx.sourceType == "CHAT") {
                                val qtyText = if (tx.quantity > 1) "${tx.quantity}× " else ""
                                val noteSuffix = if (tx.note.isNotBlank()) " — \"${tx.note}\"" else ""
                                val giftMsg = "${tx.giftEmoji} Sent $qtyText${tx.giftName} (${tx.totalCoins} coins)$noteSuffix"
                                val targetConv = conversations.firstOrNull { it.id == tx.sourceId }
                                if (targetConv != null) {
                                    viewModel.replyToConversation(
                                        conversation = targetConv,
                                        text = giftMsg,
                                        replyToText = "Gift"
                                    )
                                } else {
                                    viewModel.sendChatMessage(
                                        text = giftMsg,
                                        replyToText = "Gift"
                                    )
                                }
                            }
                        }
                    )
                },
                onOpenTopUp = { showCoinTopUpSheet = true },
                onDismiss = { activeGiftTarget = null }
            )
        }

        // Creator Gifts, Coins & Diamonds Hub Sheet (opened from Profile)
        if (showGiftsHubSheet) {
            CreatorGiftsHubSheet(
                currentUserId = currentUserId,
                giftWallet = giftWallet,
                walletBalanceUsd = bankAccount?.balance ?: 0.0,
                transactions = myGiftTransactions,
                isProcessing = isGiftProcessing,
                onOpenTopUp = { showCoinTopUpSheet = true },
                onConvertDiamondsToCoins = { amt -> giftViewModel.convertDiamondsToCoins(amt) },
                onCashOutDiamonds = { amt -> giftViewModel.cashOutDiamonds(amt) },
                onDismiss = { showGiftsHubSheet = false }
            )
        }

        // Coin Top-Up Bottom Sheet (converts VibeReel Wallet USD -> Gift Coins)
        if (showCoinTopUpSheet) {
            CoinTopUpBottomSheet(
                giftWallet = giftWallet,
                walletBalanceUsd = bankAccount?.balance ?: 0.0,
                isProcessing = isGiftProcessing,
                onSelectPack = { pack ->
                    giftViewModel.topUpCoins(pack) {
                        showCoinTopUpSheet = false
                    }
                },
                onOpenWalletServices = {
                    showCoinTopUpSheet = false
                    showGiftsHubSheet = false
                    activeGiftTarget = null
                    showLiveHub = false
                    showActivityOverlay = false
                    viewModel.openServicesSection(ServiceSection.BANKING)
                },
                onDismiss = { showCoinTopUpSheet = false }
            )
        }

        // Celebratory tier-scaled gift burst overlay
        val burst = activeGiftBurst
        if (burst != null) {
            GiftBurstOverlay(
                event = burst,
                onFinished = { giftViewModel.clearBurst() }
            )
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
            label = {
                Text(
                    text = stringResource(R.string.tab_feed),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            },
            colors = navItemColors,
            modifier = Modifier.testTag("nav_feed")
        )

        NavigationBarItem(
            selected = selectedTab == MainTab.MARKET,
            onClick = { onSelectTab(MainTab.MARKET) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == MainTab.MARKET) Icons.Rounded.Storefront else Icons.Outlined.Storefront,
                    contentDescription = stringResource(R.string.tab_market)
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.tab_market),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            },
            colors = navItemColors,
            modifier = Modifier.testTag("nav_market")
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
            label = {
                Text(
                    text = stringResource(R.string.tab_elijah),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            },
            colors = navItemColors,
            modifier = Modifier.testTag("nav_elijah")
        )

        Box(
            modifier = Modifier
                .weight(0.85f)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            FloatingActionButton(
                onClick = onOpenCreate,
                containerColor = Color.Transparent,
                contentColor = Color.White,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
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
            label = {
                Text(
                    text = stringResource(R.string.tab_services),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            },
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
            label = {
                Text(
                    text = stringResource(R.string.tab_profile),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            },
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
            selected = selectedTab == MainTab.MARKET,
            onClick = { onSelectTab(MainTab.MARKET) },
            icon = { Icon(Icons.Rounded.Storefront, contentDescription = stringResource(R.string.tab_market)) },
            label = { Text(stringResource(R.string.tab_market)) },
            colors = railColors,
            modifier = Modifier.testTag("rail_market")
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
