package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdCampaign
import com.example.data.model.AppNotification
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.CallAudioClip
import com.example.data.model.CallSession
import com.example.data.model.ChatConversation
import com.example.data.model.ChatMessage
import com.example.data.model.ChatUploadState
import com.example.data.model.FeedMode
import com.example.data.model.LabServiceTier
import com.example.data.model.LibraryVideoClip
import com.example.data.model.LoanRecord
import com.example.data.model.MainTab
import com.example.data.model.PersonAccount
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.SavedContact
import com.example.data.model.SavedMoleculeRecord
import com.example.data.model.SavingsVault
import com.example.data.model.ServiceSection
import com.example.data.model.SoundTrack
import com.example.data.model.StudioCatalogConfig
import com.example.data.model.TechProjectRecord
import com.example.data.model.TechProjectType
import com.example.data.model.UiState
import com.example.data.model.UserLookupEntry
import com.example.data.model.UserLookupResult
import com.example.data.model.UserLookupStatus
import com.example.data.model.UserProfile
import com.example.data.model.VibeReelCatalog
import com.example.data.repository.AudioToneSynthesizer
import com.example.data.repository.ChatMediaHelper
import com.example.data.repository.ContactsHelper
import com.example.data.repository.PickedChatMedia
import com.example.data.repository.UserLookupHelper
import com.example.data.repository.VibeReelRepository
import com.example.auth.PhoneLoginHelper
import com.example.payments.ObPayClient
import com.example.payments.ObPayCollectResult
import com.example.payments.ObPayCollectionRecord
import com.example.payments.ObPayPurpose
import com.example.payments.ObPayUiState
import com.example.science.BiochemTools
import com.example.science.ElijahScienceClient
import com.example.science.ElijahScienceUiState
import com.example.science.LogicGateType
import com.example.science.MoleculeEditorTool
import com.example.science.MoleculeGraph
import com.example.science.ScienceDomain
import com.example.science.TechDevUiState
import com.example.studio.ArchitectureRoom
import com.example.studio.StudioExportRecord
import com.example.studio.StudioToolId
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlin.math.hypot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException

fun Reel.creatorFollowKey(): String {
    val cleanHandle = creatorHandle.removePrefix("@").replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    return "${cleanHandle}_${userId}".take(128)
}

@OptIn(ExperimentalCoroutinesApi::class, kotlinx.coroutines.FlowPreview::class)
class VibeReelViewModel(
    private val repository: VibeReelRepository,
    private val currentUserId: String,
    initialDisplayName: String? = null,
    initialPhotoUrl: String? = null,
    initialEmail: String? = null,
    private val initialPhoneNumber: String? = null,
    private val initialCurrencyCode: String? = null
) : ViewModel() {

    fun guestLocalStore(): com.example.data.repository.GuestLocalStore? = repository.guestLocalStore()

    private val _selectedTab = MutableStateFlow(MainTab.FEED)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _selectedServiceSection = MutableStateFlow(ServiceSection.BANKING)
    val selectedServiceSection: StateFlow<ServiceSection> = _selectedServiceSection.asStateFlow()

    private val _feedMode = MutableStateFlow(FeedMode.FOR_YOU)
    val feedMode: StateFlow<FeedMode> = _feedMode.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedHashtag = MutableStateFlow("All")
    val selectedHashtag: StateFlow<String> = _selectedHashtag.asStateFlow()

    private val _activeCommentReelId = MutableStateFlow<String?>(null)
    val activeCommentReelId: StateFlow<String?> = _activeCommentReelId.asStateFlow()

    private val _selectedLedgerPersonId = MutableStateFlow<String>(currentUserId)
    val selectedLedgerPersonId: StateFlow<String> = _selectedLedgerPersonId.asStateFlow()

    private val _showDiscoverOverlay = MutableStateFlow(false)
    val showDiscoverOverlay: StateFlow<Boolean> = _showDiscoverOverlay.asStateFlow()

    private val _showCreateSheet = MutableStateFlow(false)
    val showCreateSheet: StateFlow<Boolean> = _showCreateSheet.asStateFlow()

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _activeConversation = MutableStateFlow<ChatConversation?>(null)
    val activeConversation: StateFlow<ChatConversation?> = _activeConversation.asStateFlow()

    private val _chatUploadState = MutableStateFlow(ChatUploadState())
    val chatUploadState: StateFlow<ChatUploadState> = _chatUploadState.asStateFlow()

    private val _resolvedChatMediaPaths = MutableStateFlow<Map<String, String>>(emptyMap())
    val resolvedChatMediaPaths: StateFlow<Map<String, String>> = _resolvedChatMediaPaths.asStateFlow()

    private val _loadingChatMediaIds = MutableStateFlow<Set<String>>(emptySet())
    val loadingChatMediaIds: StateFlow<Set<String>> = _loadingChatMediaIds.asStateFlow()

    private val _activeCallId = MutableStateFlow<String?>(null)

    private val _isAutoSyncingContacts = MutableStateFlow(false)
    val isAutoSyncingContacts: StateFlow<Boolean> = _isAutoSyncingContacts.asStateFlow()

    private val _lastAutoSyncSummary = MutableStateFlow("")
    val lastAutoSyncSummary: StateFlow<String> = _lastAutoSyncSummary.asStateFlow()

    private val syncInFlight = AtomicBoolean(false)
    private var lastAutoSyncEpochMs = 0L

    private val moleculeUndoStack = ArrayDeque<MoleculeGraph>()
    private var draggingAtomId: String? = null

    private val _elijahScienceState = MutableStateFlow(
        (ElijahScienceClient.defaultPresets.firstOrNull()
            ?: MoleculeGraph("empty", "Custom Molecule", atoms = emptyList(), bonds = emptyList())).let { initialMol ->
            ElijahScienceUiState(
                elements = ElijahScienceClient.defaultElements,
                presets = ElijahScienceClient.defaultPresets,
                molecule = initialMol,
                analysis = ElijahScienceClient.analyzeLocally(initialMol),
                techDev = ElijahScienceClient.evaluateTechDevLocally(TechDevUiState())
            )
        }
    )
    private val _obPayState = MutableStateFlow(ObPayUiState())
    val obPayState: StateFlow<ObPayUiState> = _obPayState.asStateFlow()

    val elijahScienceState: StateFlow<ElijahScienceUiState> = _elijahScienceState.asStateFlow()

    private fun unwrapFirestoreMessage(error: Throwable, fallback: String): String {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return fsError?.message ?: error.message ?: fallback
    }

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val publicReelsState: StateFlow<UiState<List<Reel>>> = repository.observePublicReels()
        .map<List<Reel>, UiState<List<Reel>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing reels", error)
            emit(UiState.Error(unwrapFirestoreMessage(error, "Unable to load reels")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val myReels: StateFlow<List<Reel>> = repository.observeMyReels(currentUserId)
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing user reels", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val likedReelIds: StateFlow<Set<String>> = repository.observeLikedReelIds()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing likes", error)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val savedReelIds: StateFlow<Set<String>> = repository.observeSavedReelIds()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing saves", error)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val followingIds: StateFlow<Set<String>> = repository.observeFollowingIds()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing following", error)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val bankAccount: StateFlow<BankAccount?> = repository.observeBankAccount()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing bank account", error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val people: StateFlow<List<PersonAccount>> = repository.observePeople()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing people", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val bankTransactions: StateFlow<List<BankTransaction>> = repository.observeTransactions()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing transactions", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val selectedPersonTransactions: StateFlow<List<BankTransaction>> = _selectedLedgerPersonId
        .flatMapLatest { personId ->
            repository.observeTransactionsForPerson(personId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Error observing person transactions", error)
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val savingsVaults: StateFlow<List<SavingsVault>> = repository.observeSavingsVaults()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing savings vaults", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val loans: StateFlow<List<LoanRecord>> = repository.observeLoans()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing loans", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val adCampaigns: StateFlow<List<AdCampaign>> = repository.observeAdCampaigns()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing ad campaigns", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val studioExports: StateFlow<List<StudioExportRecord>> = repository.observeStudioExports()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing studio exports", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val savedArchitectureProject: StateFlow<Triple<String, Float, Pair<Float, List<ArchitectureRoom>>>?> =
        repository.observeArchitectureProject()
            .catch { error ->
                if (error is CancellationException) throw error
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val savedMolecules: StateFlow<List<SavedMoleculeRecord>> = repository.observeSavedMolecules()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing saved molecules", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val techProjects: StateFlow<List<TechProjectRecord>> = repository.observeTechProjects()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing tech projects", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val activeCommentsState: StateFlow<UiState<List<ReelComment>>> = combine(
        _activeCommentReelId,
        myReels
    ) { reelId, ownReels ->
        reelId to ownReels
    }.flatMapLatest { (reelId, ownReels) ->
        if (reelId.isNullOrBlank()) {
            flowOf<UiState<List<ReelComment>>>(UiState.Success(emptyList()))
        } else {
            val isPrivateOwner = ownReels.firstOrNull { it.id == reelId }?.visibility == "private"
            repository.observeComments(reelId, isPrivateOwnerOnly = isPrivateOwner)
                .map<List<ReelComment>, UiState<List<ReelComment>>> { UiState.Success(it) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Error observing comments", error)
                    emit(UiState.Error(unwrapFirestoreMessage(error, "Unable to load comments")))
                }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val sounds: StateFlow<List<SoundTrack>> = repository.observeSounds()
        .catch { error ->
            if (error is CancellationException) throw error
            emit(VibeReelCatalog.sounds)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), VibeReelCatalog.sounds)

    val libraryClips: StateFlow<List<LibraryVideoClip>> = repository.observeLibraryClips()
        .catch { error ->
            if (error is CancellationException) throw error
            emit(VibeReelCatalog.libraryVideoClips)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), VibeReelCatalog.libraryVideoClips)

    val trendingHashtags: StateFlow<List<String>> = repository.observeTrendingHashtags()
        .catch { error ->
            if (error is CancellationException) throw error
            emit(VibeReelCatalog.trendingHashtags)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), VibeReelCatalog.trendingHashtags)

    val studioCatalog: StateFlow<StudioCatalogConfig> = repository.observeStudioPresets()
        .catch { error ->
            if (error is CancellationException) throw error
            emit(StudioCatalogConfig())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), StudioCatalogConfig())

    val notifications: StateFlow<List<AppNotification>> = repository.observeNotifications()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing notifications", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val unreadNotificationsCount: StateFlow<Int> = notifications
        .map { list -> list.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    val conversations: StateFlow<List<ChatConversation>> = repository.observeConversations()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing conversations", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val publicChannels: StateFlow<List<ChatConversation>> = repository.observePublicChannels()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing public channels", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val contacts: StateFlow<List<SavedContact>> = repository.observeContacts()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing contacts", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val userLookupEntries: StateFlow<List<UserLookupEntry>> = repository.observeUserLookup()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing user lookup table", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val myLookupPhone: StateFlow<String> = repository.observeMyLookupPhone()
        .catch { error ->
            if (error is CancellationException) throw error
            emit("")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), "")

    val unreadMessagesCount: StateFlow<Int> = conversations
        .map { list -> list.sumOf { it.unreadCountFor(currentUserId).toInt() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    val activeMessages: StateFlow<List<ChatMessage>> = _activeConversation
        .flatMapLatest { conv ->
            if (conv == null) flowOf(emptyList())
            else repository.observeMessages(conv.id)
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val ongoingCalls: StateFlow<List<CallSession>> = repository.observeActiveCalls()
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val incomingCall: StateFlow<CallSession?> = kotlinx.coroutines.flow.combine(ongoingCalls, _activeCallId) { calls, openId ->
        if (openId != null) null
        else calls.firstOrNull { it.isIncomingFor(currentUserId) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val activeCall: StateFlow<CallSession?> = kotlinx.coroutines.flow.combine(ongoingCalls, _activeCallId) { calls, openId ->
        if (openId == null) null else calls.firstOrNull { it.id == openId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val activeCallClips: StateFlow<List<CallAudioClip>> = _activeCallId
        .flatMapLatest { callId ->
            if (callId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeCallClips(callId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureInitialData(
                displayNameHint = initialDisplayName,
                avatarUrlHint = initialPhotoUrl,
                emailHint = initialEmail,
                phoneHint = initialPhoneNumber,
                currencyHint = initialCurrencyCode
            ).onSuccess { assignedId ->
                if (!initialPhoneNumber.isNullOrBlank() && assignedId.isNotBlank()) {
                    _statusMessage.value = "Welcome! Your ZR ID is $assignedId"
                }
            }.onFailure { err ->
                Log.w(TAG, "Initial seed warning", err)
            }
        }
        // Automatically upgrade red-tick saved contacts to green ticks whenever directory updates arrive
        viewModelScope.launch {
            combine(contacts, userLookupEntries, people) { cList, lookupList, peopleList ->
                Triple(cList, lookupList, peopleList)
            }
                .debounce(800L)
                .distinctUntilChanged()
                .collect { (snapshotContacts, snapshotLookup, snapshotPeople) ->
                    if (snapshotContacts.isEmpty() || (snapshotLookup.isEmpty() && snapshotPeople.isEmpty())) {
                        return@collect
                    }
                    val upgraded = snapshotContacts.mapNotNull { c ->
                        UserLookupHelper.upgradeContactIfRegistered(
                            contact = c,
                            entries = snapshotLookup,
                            people = snapshotPeople,
                            myUid = currentUserId
                        )
                    }
                    if (upgraded.isNotEmpty()) {
                        upgraded.forEach { u ->
                            repository.upsertContact(u)
                        }
                    }
                }
        }
        viewModelScope.launch {
            repository.observeScienceElements().collect { elems ->
                if (elems.isNotEmpty()) {
                    val cur = _elijahScienceState.value
                    _elijahScienceState.value = cur.copy(
                        elements = elems,
                        analysis = ElijahScienceClient.analyzeLocally(cur.molecule, elems)
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.observeSciencePresets().collect { presetList ->
                if (presetList.isNotEmpty()) {
                    val cur = _elijahScienceState.value
                    val nextMol = if (cur.molecule.id == "empty") presetList.first() else cur.molecule
                    _elijahScienceState.value = cur.copy(
                        presets = presetList,
                        molecule = nextMol,
                        analysis = ElijahScienceClient.analyzeLocally(nextMol, cur.elements)
                    )
                }
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _showDiscoverOverlay.value = false
        _selectedTab.value = tab
    }

    fun openDiscoverOverlay() {
        _showDiscoverOverlay.value = true
    }

    fun closeDiscoverOverlay() {
        _showDiscoverOverlay.value = false
    }

    fun openServicesSection(section: ServiceSection) {
        _selectedServiceSection.value = section
        _showDiscoverOverlay.value = false
        _selectedTab.value = MainTab.SERVICES
    }

    fun selectServiceSection(section: ServiceSection) {
        _selectedServiceSection.value = section
    }

    fun selectLedgerPerson(personId: String) {
        _selectedLedgerPersonId.value = personId
    }

    fun selectFeedMode(mode: FeedMode) {
        _feedMode.value = mode
    }

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectHashtag(tag: String) {
        _selectedHashtag.value = tag
    }

    fun jumpToHashtagInDiscover(tag: String) {
        _selectedHashtag.value = tag.lowercase()
        _searchQuery.value = ""
        _showDiscoverOverlay.value = true
    }

    fun openComments(reelId: String) {
        _activeCommentReelId.value = reelId
    }

    fun closeComments() {
        _activeCommentReelId.value = null
    }

    fun openCreateSheet() {
        _showCreateSheet.value = true
    }

    fun closeCreateSheet() {
        _showCreateSheet.value = false
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun toggleLike(reel: Reel, onlyIfNotLiked: Boolean = false) {
        val isLiked = likedReelIds.value.contains(reel.id)
        if (onlyIfNotLiked && isLiked) return
        viewModelScope.launch {
            repository.toggleLike(reel, isLiked).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not update like"
            }
        }
    }

    fun toggleBookmark(reel: Reel) {
        val isSaved = savedReelIds.value.contains(reel.id)
        viewModelScope.launch {
            repository.toggleBookmark(reel, isSaved).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not update bookmark"
            }
        }
    }

    fun toggleFollow(reel: Reel) {
        val key = reel.creatorFollowKey()
        val isFollowing = followingIds.value.contains(key)
        viewModelScope.launch {
            repository.toggleFollow(key, reel.creatorHandle, isFollowing).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not update follow state"
            }
        }
    }

    fun addComment(reel: Reel, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.addComment(reel, clean, userProfile.value).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not post comment"
            }
        }
    }

    fun deleteComment(reel: Reel, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(reel, commentId).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not delete comment"
            }
        }
    }

    fun recordShare(reelId: String) {
        viewModelScope.launch {
            repository.recordShare(reelId)
        }
    }

    fun updateProfile(displayName: String, handle: String, bio: String) {
        viewModelScope.launch {
            repository.updateUserProfile(currentUserId, displayName, handle, bio)
                .onSuccess {
                    _statusMessage.value = "Profile updated"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not update profile"
                }
        }
    }

    fun updateProfilePhoto(context: Context, imageUri: Uri) {
        viewModelScope.launch {
            _statusMessage.value = "Uploading profile photo..."
            val encoded = com.example.data.repository.ImageUploadHelper.encodeCompressedDataUrl(
                context = context,
                uri = imageUri,
                maxSide = com.example.data.repository.ImageUploadHelper.AVATAR_MAX_SIDE,
                maxBase64Chars = com.example.data.repository.ImageUploadHelper.AVATAR_MAX_BASE64_CHARS
            ).getOrElse { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not prepare selected photo"
                return@launch
            }
            repository.updateUserAvatar(currentUserId, encoded)
                .onSuccess {
                    _statusMessage.value = "Profile photo updated!"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not upload profile photo"
                }
        }
    }

    fun removeProfilePhoto() {
        viewModelScope.launch {
            repository.updateUserAvatar(currentUserId, "")
                .onSuccess {
                    _statusMessage.value = "Profile photo removed"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not remove profile photo"
                }
        }
    }

    fun deleteMyReel(reelId: String) {
        viewModelScope.launch {
            repository.deleteReel(reelId)
                .onSuccess { _statusMessage.value = "Reel deleted" }
                .onFailure { err -> _statusMessage.value = err.localizedMessage ?: "Could not delete reel" }
        }
    }

    fun publishReel(
        context: Context,
        pickedLocalUri: Uri?,
        remoteVideoUrl: String?,
        caption: String,
        soundTitle: String,
        hashtags: List<String>,
        accentColorHex: String,
        visibility: String,
        onPublished: () -> Unit,
        pickedImageUri: Uri? = null
    ) {
        viewModelScope.launch {
            _isPublishing.value = true
            try {
                if (pickedImageUri != null) {
                    val encodedImage = com.example.data.repository.ImageUploadHelper.encodeCompressedBase64(
                        context = context,
                        uri = pickedImageUri,
                        maxSide = com.example.data.repository.ImageUploadHelper.POST_IMAGE_MAX_SIDE,
                        maxBase64Chars = com.example.data.repository.ImageUploadHelper.POST_IMAGE_MAX_BASE64_CHARS
                    ).getOrElse { err ->
                        _statusMessage.value = err.localizedMessage ?: "Failed to prepare image"
                        return@launch
                    }
                    repository.publishReel(
                        videoUrl = "",
                        caption = caption,
                        soundTitle = soundTitle,
                        hashtags = hashtags,
                        accentColorHex = accentColorHex,
                        visibility = visibility,
                        profile = userProfile.value,
                        mediaType = "IMAGE",
                        imageDataBase64 = encodedImage
                    ).onSuccess {
                        _statusMessage.value = if (visibility == "public") "Photo published to For You!" else "Saved to your private posts"
                        _showCreateSheet.value = false
                        _selectedTab.value = if (visibility == "public") MainTab.FEED else MainTab.PROFILE
                        _feedMode.value = FeedMode.FOR_YOU
                        onPublished()
                    }.onFailure { err ->
                        _statusMessage.value = err.localizedMessage ?: "Failed to publish image"
                    }
                    return@launch
                }

                val resolvedUrl = if (pickedLocalUri != null) {
                    if (pickedLocalUri.scheme == "file") {
                        pickedLocalUri.toString()
                    } else {
                        repository.copyPickedVideoToInternalStorage(context, pickedLocalUri).getOrElse { err ->
                            _statusMessage.value = err.localizedMessage ?: "Failed to prepare video"
                            return@launch
                        }
                    }
                } else {
                    remoteVideoUrl.orEmpty()
                }
                if (resolvedUrl.isBlank()) {
                    _statusMessage.value = "Please select a video or image first."
                    return@launch
                }
                repository.publishReel(
                    videoUrl = resolvedUrl,
                    caption = caption,
                    soundTitle = soundTitle,
                    hashtags = hashtags,
                    accentColorHex = accentColorHex,
                    visibility = visibility,
                    profile = userProfile.value
                ).onSuccess {
                    _statusMessage.value = if (visibility == "public") "Reel published to For You!" else "Saved to your private reels"
                    _showCreateSheet.value = false
                    _selectedTab.value = if (visibility == "public") MainTab.FEED else MainTab.PROFILE
                    _feedMode.value = FeedMode.FOR_YOU
                    onPublished()
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to publish reel"
                }
            } finally {
                _isPublishing.value = false
            }
        }
    }

    // --- Banking, Treasury Disbursements, P2P Transfers, Savings, Loans, Ads & Services ---

    fun updateMyAccountId(newAccountId: String) {
        viewModelScope.launch {
            repository.updateMyAccountId(newAccountId)
                .onSuccess { claimed ->
                    _statusMessage.value = "Updated your Account ID to $claimed"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Could not update Account ID" }
        }
    }

    fun requestTreasuryDisbursement(targetAccountId: String, amount: Double, reason: String) {
        viewModelScope.launch {
            repository.requestTreasuryDisbursement(targetAccountId, amount, reason)
                .onSuccess { _statusMessage.value = "Credited $${"%.2f".format(amount)}" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Account credit failed" }
        }
    }

    fun collectObPayPayment(
        phone: String,
        amount: Double,
        customerName: String,
        customerEmail: String,
        reference: String = ObPayClient.generateReference(),
        purpose: ObPayPurpose = ObPayPurpose.WALLET_TOPUP,
        targetId: String = "",
        targetLabel: String = "",
        currency: String = "UGX"
    ) {
        if (_obPayState.value.isProcessing) return
        val cleanCurrency = currency.trim().uppercase().ifBlank { "UGX" }
        val registeredPhone = myLookupPhone.value.ifBlank { initialPhoneNumber.orEmpty() }.trim()
        val cleanRef = reference.trim().ifBlank { ObPayClient.generateReference() }.take(80)
        if (registeredPhone.isBlank()) {
            val msg = "Please register and verify your phone number in Profile before moving funds."
            _obPayState.update {
                it.copy(
                    lastResult = ObPayCollectResult(
                        isHttpSuccess = false,
                        isConfirmedSettled = false,
                        httpStatus = 0,
                        reference = cleanRef,
                        phone = "",
                        amount = amount,
                        currency = cleanCurrency,
                        gatewayStatus = "PHONE_REQUIRED",
                        gatewayMessage = msg,
                        userTitle = "Registered Phone Required",
                        userMessage = msg,
                        purpose = purpose,
                        targetLabel = targetLabel,
                        errorMessage = msg
                    )
                )
            }
            _statusMessage.value = msg
            return
        }
        val activeDialDigits = com.example.data.model.CountryCurrencyHelper.findByCurrency(
            bankAccount.value?.currency?.takeIf { it.isNotBlank() } ?: initialCurrencyCode
        )?.dialCode?.filter { it.isDigit() }?.ifBlank { "256" } ?: "256"
        if (phone.isNotBlank() && !PhoneLoginHelper.matchesRegisteredPhone(registeredPhone, phone)) {
            val formattedReg = ObPayClient.formatPhoneForDisplay(registeredPhone, activeDialDigits)
            val msg = "Funds can only be moved on your registered phone number ($formattedReg)."
            _obPayState.update {
                it.copy(
                    lastResult = ObPayCollectResult(
                        isHttpSuccess = false,
                        isConfirmedSettled = false,
                        httpStatus = 0,
                        reference = cleanRef,
                        phone = ObPayClient.toInternationalPhone(registeredPhone, activeDialDigits),
                        amount = amount,
                        currency = cleanCurrency,
                        gatewayStatus = "PHONE_MISMATCH",
                        gatewayMessage = msg,
                        userTitle = "Phone Number Mismatch",
                        userMessage = msg,
                        purpose = purpose,
                        targetLabel = targetLabel,
                        errorMessage = msg
                    )
                )
            }
            _statusMessage.value = msg
            return
        }
        val cleanPhone = ObPayClient.sanitizePhoneInput(registeredPhone)
        val intlPhone = ObPayClient.toInternationalPhone(cleanPhone, activeDialDigits)
        val cleanName = customerName.trim().ifBlank { "ZR AH Customer" }.take(100)
        val cleanEmail = customerEmail.trim().ifBlank { "payments@zr.app" }.take(120)

        viewModelScope.launch {
            _obPayState.update { it.copy(isProcessing = true, lastResult = null) }
            val result = ObPayClient.collectPaymentParsed(
                phone = intlPhone,
                amount = amount,
                customerName = cleanName,
                customerEmail = cleanEmail,
                reference = cleanRef,
                purpose = purpose,
                targetLabel = targetLabel,
                currency = cleanCurrency
            )
            val record = ObPayCollectionRecord(
                id = "${result.reference}_${System.currentTimeMillis()}",
                reference = result.reference,
                phone = ObPayClient.formatPhoneForDisplay(result.phone.ifBlank { intlPhone }, activeDialDigits),
                customerName = cleanName,
                customerEmail = cleanEmail,
                amount = amount,
                currency = cleanCurrency,
                gatewayStatus = result.gatewayStatus,
                userTitle = result.userTitle,
                userMessage = result.userMessage,
                purpose = purpose,
                targetLabel = targetLabel,
                isHttpSuccess = result.isHttpSuccess,
                isConfirmedSettled = result.isConfirmedSettled
            )
            _obPayState.update { state ->
                state.copy(
                    isProcessing = false,
                    lastResult = result,
                    history = (listOf(record) + state.history).take(25)
                )
            }
            if (result.isHttpSuccess) {
                repository.recordObPayCollection(
                    phone = result.phone.ifBlank { intlPhone },
                    amount = amount,
                    reference = result.reference,
                    gatewayStatus = result.gatewayStatus,
                    gatewayMessage = result.userMessage,
                    isConfirmedSettled = result.isConfirmedSettled,
                    purpose = purpose,
                    targetId = targetId,
                    targetLabel = targetLabel,
                    currency = cleanCurrency
                )
                val formattedSent = com.example.data.model.CountryCurrencyHelper.formatAmount(amount, cleanCurrency)
                val currencyTag = if (cleanCurrency == "USD") "USD (US Dollars)" else cleanCurrency
                _statusMessage.value = if (result.isConfirmedSettled) {
                    "Payment confirmed: $formattedSent in $currencyTag for ${purpose.label}"
                } else {
                    "ST payment prompt ($formattedSent • $currencyTag) sent to ${ObPayClient.formatPhoneForDisplay(intlPhone, activeDialDigits)}"
                }
            } else {
                _statusMessage.value = result.userMessage
            }
        }
    }

    fun clearObPayLastResult() {
        _obPayState.update { it.copy(lastResult = null) }
    }

    fun purchaseLabPassWithWallet(
        tier: LabServiceTier,
        walletDocId: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.purchaseLabPassWithWallet(tier, walletDocId)
                .onSuccess {
                    _statusMessage.value = "${tier.label} unlocked! All Lab tools are now active."
                    onSuccess()
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Lab purchase failed"
                }
        }
    }

    fun transferBetweenPeople(fromPersonId: String, toPersonId: String, amount: Double, note: String) {
        viewModelScope.launch {
            repository.transferBetweenPeople(fromPersonId, toPersonId, amount, note)
                .onSuccess {
                    val cur = people.value.firstOrNull { it.id == fromPersonId }?.currency
                        ?.takeIf { it.isNotBlank() }
                        ?: initialCurrencyCode?.takeIf { it.isNotBlank() }
                        ?: "UGX"
                    val formattedAmt = com.example.data.model.CountryCurrencyHelper.formatAmount(amount, cur)
                    val fromName = people.value.firstOrNull { it.id == fromPersonId }?.name ?: "Sender"
                    val toName = people.value.firstOrNull { it.id == toPersonId }?.name ?: "Recipient"
                    _statusMessage.value = "Transferred $formattedAmt from $fromName to $toName"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Transfer failed" }
        }
    }

    fun transferByAccountId(
        fromPersonId: String,
        recipientAccountId: String,
        amount: Double,
        note: String
    ) {
        viewModelScope.launch {
            repository.transferByAccountId(fromPersonId, recipientAccountId, amount, note)
                .onSuccess { recipient ->
                    val cur = people.value.firstOrNull { it.id == fromPersonId }?.currency
                        ?.takeIf { it.isNotBlank() }
                        ?: initialCurrencyCode?.takeIf { it.isNotBlank() }
                        ?: "UGX"
                    val formattedAmt = com.example.data.model.CountryCurrencyHelper.formatAmount(amount, cur)
                    val fromName = people.value.firstOrNull { it.id == fromPersonId }?.name ?: "Sender"
                    _statusMessage.value = "Transferred $formattedAmt from $fromName to ID ${recipient.accountNumber} (${recipient.name})"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Transfer failed" }
        }
    }

    fun payServiceBill(serviceName: String, reference: String, amount: Double) {
        viewModelScope.launch {
            repository.payServiceBill(serviceName, reference, amount)
                .onSuccess {
                    val cur = bankAccount.value?.currency?.takeIf { it.isNotBlank() }
                        ?: initialCurrencyCode?.takeIf { it.isNotBlank() }
                        ?: "UGX"
                    val formattedAmt = com.example.data.model.CountryCurrencyHelper.formatAmount(amount, cur)
                    _statusMessage.value = "$serviceName payment ($formattedAmt) completed"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Payment failed" }
        }
    }

    fun claimCreatorEarnings() {
        val totalLikes = (publicReelsState.value as? UiState.Success)?.data
            ?.sumOf { it.likesCount } ?: 50L
        viewModelScope.launch {
            repository.claimCreatorEarnings(totalLikes)
                .onSuccess { payout ->
                    val cur = bankAccount.value?.currency?.takeIf { it.isNotBlank() }
                        ?: initialCurrencyCode?.takeIf { it.isNotBlank() }
                        ?: "UGX"
                    val formattedAmt = com.example.data.model.CountryCurrencyHelper.formatAmount(payout, cur)
                    _statusMessage.value = "Claimed $formattedAmt creator payout!"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Could not claim payout" }
        }
    }

    fun toggleCardFrozen() {
        viewModelScope.launch {
            repository.toggleCardFrozen()
                .onSuccess { frozen ->
                    _statusMessage.value = if (frozen) "Virtual card frozen" else "Virtual card unfrozen"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Card update failed" }
        }
    }

    fun updateCardSpendLimit(limit: Double) {
        viewModelScope.launch {
            repository.updateCardSpendLimit(limit)
                .onSuccess { _statusMessage.value = "Card limit updated to $${"%.0f".format(limit)}" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to update limit" }
        }
    }

    fun createSavingsVault(
        name: String,
        targetAmount: Double,
        initialDeposit: Double,
        apyPercent: Double,
        accentColorHex: String
    ) {
        viewModelScope.launch {
            repository.createSavingsVault(name, targetAmount, initialDeposit, apyPercent, accentColorHex)
                .onSuccess { _statusMessage.value = "Created savings goal \"$name\"" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Could not create savings goal" }
        }
    }

    fun depositToSavingsVault(vault: SavingsVault, amount: Double) {
        viewModelScope.launch {
            repository.depositToSavingsVault(vault, amount)
                .onSuccess { _statusMessage.value = "Saved $${"%.2f".format(amount)} to ${vault.name}" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Deposit to vault failed" }
        }
    }

    fun withdrawFromSavingsVault(vault: SavingsVault, amount: Double) {
        viewModelScope.launch {
            repository.withdrawFromSavingsVault(vault, amount)
                .onSuccess { _statusMessage.value = "Moved $${"%.2f".format(amount)} to Checking Account" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Withdrawal failed" }
        }
    }

    fun claimVaultInterest(vault: SavingsVault) {
        viewModelScope.launch {
            repository.claimVaultInterest(vault)
                .onSuccess { earned ->
                    _statusMessage.value = "Credited $${"%.2f".format(earned)} interest to ${vault.name}"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Interest claim failed" }
        }
    }

    fun applyForLoan(purpose: String, amount: Double, termMonths: Int) {
        viewModelScope.launch {
            repository.applyForLoan(purpose, amount, termMonths)
                .onSuccess { _statusMessage.value = "Loan of $${"%.2f".format(amount)} credited to your bank!" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Loan application failed" }
        }
    }

    fun repayLoan(loan: LoanRecord, amount: Double) {
        viewModelScope.launch {
            repository.repayLoan(loan, amount)
                .onSuccess { _statusMessage.value = "Repaid $${"%.2f".format(amount)} on ${loan.purpose}" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Repayment failed" }
        }
    }

    fun launchAdCampaign(
        reelId: String,
        campaignTitle: String,
        goal: String,
        targetAudience: String,
        dailyBudget: Double,
        durationDays: Int
    ) {
        viewModelScope.launch {
            repository.launchAdCampaign(
                reelId = reelId,
                campaignTitle = campaignTitle,
                goal = goal,
                targetAudience = targetAudience,
                dailyBudget = dailyBudget,
                durationDays = durationDays
            )
                .onSuccess { _statusMessage.value = "Ad campaign \"$campaignTitle\" is now live!" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Could not launch ad" }
        }
    }

    fun toggleAdCampaignStatus(campaign: AdCampaign) {
        viewModelScope.launch {
            repository.toggleAdCampaignStatus(campaign)
                .onSuccess {
                    val verb = if (campaign.status == "ACTIVE") "paused" else "resumed"
                    _statusMessage.value = "Campaign $verb"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun recordAdImpression(campaignId: String) {
        viewModelScope.launch {
            repository.recordAdImpression(campaignId)
        }
    }

    fun recordAdClick(campaignId: String) {
        viewModelScope.launch {
            repository.recordAdClick(campaignId)
        }
    }

    // --- Studio Exports & Architecture ---

    fun saveStudioExport(record: StudioExportRecord) {
        viewModelScope.launch {
            repository.saveStudioExport(record)
        }
    }

    fun deleteStudioExport(record: StudioExportRecord) {
        viewModelScope.launch {
            repository.deleteStudioExport(record)
            _statusMessage.value = "Deleted ${record.fileName}"
        }
    }

    fun saveArchitectureProject(
        projectName: String,
        ceilingHeightMeters: Float,
        costPerSqMeterUsd: Float,
        rooms: List<ArchitectureRoom>
    ) {
        viewModelScope.launch {
            repository.saveArchitectureProject(projectName, ceilingHeightMeters, costPerSqMeterUsd, rooms)
        }
    }

    // --- AI & Chemistry Molecule Editing ---

    fun selectScienceDomain(domain: ScienceDomain) {
        _elijahScienceState.value = _elijahScienceState.value.copy(selectedDomain = domain)
    }

    fun selectMoleculeTool(tool: MoleculeEditorTool) {
        _elijahScienceState.value = _elijahScienceState.value.copy(
            activeTool = tool,
            pendingBondAtomId = null
        )
    }

    fun selectMoleculeElement(symbol: String) {
        _elijahScienceState.value = _elijahScienceState.value.copy(selectedElementSymbol = symbol)
    }

    fun selectMoleculeBondOrder(order: Int) {
        _elijahScienceState.value = _elijahScienceState.value.copy(selectedBondOrder = order.coerceIn(1, 3))
    }

    fun updateScienceAiPrompt(prompt: String) {
        _elijahScienceState.value = _elijahScienceState.value.copy(aiPrompt = prompt)
    }

    fun loadMoleculePreset(preset: MoleculeGraph) {
        pushMoleculeUndo()
        updateMoleculeAndAnalyze(
            nextMol = preset,
            selectedAtomId = null,
            pendingBondAtomId = null
        )
    }

    fun clearMoleculeCanvas() {
        pushMoleculeUndo()
        val empty = MoleculeGraph(
            id = "custom_${System.currentTimeMillis()}",
            name = "Custom Molecule",
            atoms = emptyList(),
            bonds = emptyList()
        )
        updateMoleculeAndAnalyze(empty, selectedAtomId = null, pendingBondAtomId = null)
    }

    fun undoMoleculeEdit() {
        if (moleculeUndoStack.isEmpty()) return
        val prev = moleculeUndoStack.removeLast()
        updateMoleculeAndAnalyze(prev, selectedAtomId = null, pendingBondAtomId = null)
    }

    fun onMoleculeCanvasTap(nx: Float, ny: Float) {
        val cur = _elijahScienceState.value
        val hitAtom = findNearestAtom(cur.molecule, nx, ny, threshold = 0.085f)

        when (cur.activeTool) {
            MoleculeEditorTool.ADD_ATOM -> {
                if (hitAtom != null) {
                    _elijahScienceState.value = cur.copy(selectedAtomId = hitAtom.id)
                } else {
                    pushMoleculeUndo()
                    val (nextMol, newId) = ElijahScienceClient.addAtomToGraph(
                        graph = cur.molecule,
                        elementSymbol = cur.selectedElementSymbol,
                        x = nx,
                        y = ny,
                        bondToAtomId = cur.selectedAtomId,
                        bondOrder = cur.selectedBondOrder
                    )
                    updateMoleculeAndAnalyze(nextMol, selectedAtomId = newId, pendingBondAtomId = null)
                }
            }

            MoleculeEditorTool.BOND -> {
                if (hitAtom != null) {
                    val firstId = cur.pendingBondAtomId
                    if (firstId == null) {
                        _elijahScienceState.value = cur.copy(pendingBondAtomId = hitAtom.id, selectedAtomId = hitAtom.id)
                    } else if (firstId == hitAtom.id) {
                        _elijahScienceState.value = cur.copy(pendingBondAtomId = null)
                    } else {
                        pushMoleculeUndo()
                        val nextMol = ElijahScienceClient.toggleOrCycleBond(
                            cur.molecule,
                            firstId,
                            hitAtom.id,
                            cur.selectedBondOrder
                        )
                        updateMoleculeAndAnalyze(nextMol, selectedAtomId = hitAtom.id, pendingBondAtomId = null)
                    }
                } else {
                    _elijahScienceState.value = cur.copy(pendingBondAtomId = null)
                }
            }

            MoleculeEditorTool.SELECT_MOVE -> {
                _elijahScienceState.value = cur.copy(selectedAtomId = hitAtom?.id)
            }

            MoleculeEditorTool.REPLACE_ATOM -> {
                if (hitAtom != null) {
                    pushMoleculeUndo()
                    val nextMol = ElijahScienceClient.replaceAtomElementInGraph(
                        graph = cur.molecule,
                        atomId = hitAtom.id,
                        newElementSymbol = cur.selectedElementSymbol,
                        elements = cur.elements
                    )
                    updateMoleculeAndAnalyze(nextMol, selectedAtomId = hitAtom.id, pendingBondAtomId = null)
                }
            }

            MoleculeEditorTool.REMOVE_ATOM -> {
                if (hitAtom != null) {
                    pushMoleculeUndo()
                    val nextMol = ElijahScienceClient.removeAtomFromGraph(cur.molecule, hitAtom.id)
                    updateMoleculeAndAnalyze(nextMol, selectedAtomId = null, pendingBondAtomId = null)
                } else {
                    val hitBond = findNearestBond(cur.molecule, nx, ny, threshold = 0.055f)
                    if (hitBond != null) {
                        pushMoleculeUndo()
                        val nextMol = ElijahScienceClient.removeBondFromGraph(cur.molecule, hitBond.id)
                        updateMoleculeAndAnalyze(nextMol, selectedAtomId = null, pendingBondAtomId = null)
                    }
                }
            }
        }
    }

    fun replaceSelectedAtomElement(newElementSymbol: String) {
        val cur = _elijahScienceState.value
        val targetId = cur.selectedAtomId ?: return
        pushMoleculeUndo()
        val nextMol = ElijahScienceClient.replaceAtomElementInGraph(
            graph = cur.molecule,
            atomId = targetId,
            newElementSymbol = newElementSymbol,
            elements = cur.elements
        )
        updateMoleculeAndAnalyze(nextMol, selectedAtomId = targetId, pendingBondAtomId = null)
        _elijahScienceState.value = _elijahScienceState.value.copy(
            aiLastAction = "Replaced selected atom with $newElementSymbol"
        )
    }

    fun removeSelectedAtom() {
        val cur = _elijahScienceState.value
        val targetId = cur.selectedAtomId ?: return
        val oldEl = cur.molecule.atoms.firstOrNull { it.id == targetId }?.element ?: "atom"
        pushMoleculeUndo()
        val nextMol = ElijahScienceClient.removeAtomFromGraph(cur.molecule, targetId)
        updateMoleculeAndAnalyze(nextMol, selectedAtomId = null, pendingBondAtomId = null)
        _elijahScienceState.value = _elijahScienceState.value.copy(
            aiLastAction = "Removed $oldEl atom from canvas"
        )
    }

    fun setEditableReplacePair(fromSymbol: String, toSymbol: String) {
        _elijahScienceState.value = _elijahScienceState.value.copy(
            replaceFromSymbol = fromSymbol,
            replaceToSymbol = toSymbol
        )
    }

    fun applyBulkReplaceFunction() {
        val cur = _elijahScienceState.value
        val (nextMol, count) = ElijahScienceClient.bulkReplaceElementInGraph(
            graph = cur.molecule,
            fromElementSymbol = cur.replaceFromSymbol,
            toElementSymbol = cur.replaceToSymbol,
            elements = cur.elements
        )
        if (count > 0) {
            pushMoleculeUndo()
            updateMoleculeAndAnalyze(nextMol, selectedAtomId = cur.selectedAtomId, pendingBondAtomId = null)
            _elijahScienceState.value = _elijahScienceState.value.copy(
                aiLastAction = "Replaced $count ${cur.replaceFromSymbol} atom(s) with ${cur.replaceToSymbol}"
            )
        } else {
            _statusMessage.value = "No ${cur.replaceFromSymbol} atoms found to replace"
        }
    }

    fun applyRemoveElementFunction(symbol: String) {
        val cur = _elijahScienceState.value
        val (nextMol, count) = ElijahScienceClient.removeAllElementInGraph(cur.molecule, symbol)
        if (count > 0) {
            pushMoleculeUndo()
            updateMoleculeAndAnalyze(nextMol, selectedAtomId = null, pendingBondAtomId = null)
            _elijahScienceState.value = _elijahScienceState.value.copy(
                aiLastAction = "Removed $count $symbol atom(s)"
            )
        } else {
            _statusMessage.value = "No $symbol atoms present"
        }
    }

    fun applyFunctionalGroupFunction(groupKey: String) {
        val cur = _elijahScienceState.value
        pushMoleculeUndo()
        val (nextMol, summary) = ElijahScienceClient.graftFunctionalGroupInGraph(
            graph = cur.molecule,
            anchorAtomId = cur.selectedAtomId,
            groupKey = groupKey
        )
        updateMoleculeAndAnalyze(nextMol, selectedAtomId = nextMol.atoms.lastOrNull()?.id, pendingBondAtomId = null)
        _elijahScienceState.value = _elijahScienceState.value.copy(
            aiLastAction = summary
        )
    }

    fun applyBiochemTransform(key: String) {
        val cur = _elijahScienceState.value
        pushMoleculeUndo()
        val (nextMol, summary) = BiochemTools.applyTransform(
            graph = cur.molecule,
            anchorAtomId = cur.selectedAtomId,
            key = key,
            analysis = cur.analysis
        )
        updateMoleculeAndAnalyze(
            nextMol,
            selectedAtomId = nextMol.atoms.lastOrNull()?.id ?: cur.selectedAtomId,
            pendingBondAtomId = null
        )
        _elijahScienceState.value = _elijahScienceState.value.copy(
            aiLastAction = summary
        )
    }

    fun renameCurrentMolecule(newName: String) {
        val cur = _elijahScienceState.value
        val nextMol = cur.molecule.copy(name = newName.take(60))
        _elijahScienceState.value = cur.copy(
            molecule = nextMol,
            analysis = ElijahScienceClient.analyzeLocally(nextMol, cur.elements)
        )
    }

    fun onMoleculeDragStart(nx: Float, ny: Float) {
        val cur = _elijahScienceState.value
        val hit = findNearestAtom(cur.molecule, nx, ny, threshold = 0.10f)
        draggingAtomId = hit?.id
        if (hit != null) {
            pushMoleculeUndo()
            _elijahScienceState.value = cur.copy(selectedAtomId = hit.id)
        }
    }

    fun onMoleculeDrag(nx: Float, ny: Float) {
        val atomId = draggingAtomId ?: return
        val cur = _elijahScienceState.value
        val nextMol = ElijahScienceClient.moveAtomInGraph(cur.molecule, atomId, nx, ny)
        _elijahScienceState.value = cur.copy(
            molecule = nextMol,
            analysis = ElijahScienceClient.analyzeLocally(nextMol, cur.elements)
        )
    }

    fun runElijahScienceAi(promptText: String) {
        val cur = _elijahScienceState.value
        val cleanPrompt = promptText.trim().ifBlank { "Analyze ${cur.molecule.name}" }
        _elijahScienceState.value = cur.copy(isProcessing = true, aiPrompt = cleanPrompt)
        viewModelScope.launch {
            val (nextMol, pair) = ElijahScienceClient.runAiScienceQuery(
                prompt = cleanPrompt,
                molecule = cur.molecule,
                domain = cur.selectedDomain,
                elements = cur.elements,
                presets = cur.presets
            )
            if (nextMol != cur.molecule) pushMoleculeUndo()
            _elijahScienceState.value = _elijahScienceState.value.copy(
                molecule = nextMol,
                analysis = pair.first,
                aiLastAction = pair.second.first,
                aiExplanation = pair.second.second,
                undoStackSize = moleculeUndoStack.size,
                isProcessing = false
            )
        }
    }

    fun exportMoleculeMolFile(context: Context) {
        val mol = _elijahScienceState.value.molecule
        viewModelScope.launch {
            ElijahScienceClient.exportMolV2000File(context, mol).onSuccess { file ->
                repository.saveStudioExport(
                    StudioExportRecord(
                        id = UUID.randomUUID().toString(),
                        toolId = StudioToolId.PDF,
                        fileName = file.name,
                        filePath = file.absolutePath,
                        summary = "Saved ${mol.name} (${_elijahScienceState.value.analysis.formula}) .MOL structure",
                        executedOnServer = false
                    )
                )
                _statusMessage.value = "Saved ${file.name} (${_elijahScienceState.value.analysis.formula})"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to export .MOL"
            }
        }
    }

    // --- Cloud Save/Load for Chemistry Molecules & Technology Development Tools ---

    fun saveCurrentMoleculeToCloud() {
        val cur = _elijahScienceState.value
        viewModelScope.launch {
            repository.saveMoleculeGraph(cur.molecule, cur.analysis)
                .onSuccess { saved ->
                    _statusMessage.value = "Saved ${saved.name} (${saved.formula}) to Cloud Firestore"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to save molecule"
                }
        }
    }

    fun loadSavedMolecule(record: SavedMoleculeRecord) {
        pushMoleculeUndo()
        val loaded = MoleculeGraph(
            id = record.id,
            name = record.name,
            iupac = record.iupac,
            description = record.description,
            atoms = record.atoms,
            bonds = record.bonds
        )
        updateMoleculeAndAnalyze(loaded, selectedAtomId = null, pendingBondAtomId = null)
        _statusMessage.value = "Loaded ${record.name} (${record.formula})"
    }

    fun deleteSavedMolecule(moleculeId: String) {
        viewModelScope.launch {
            repository.deleteSavedMolecule(moleculeId)
                .onSuccess { _statusMessage.value = "Deleted saved molecule" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun selectTechToolTab(tabIndex: Int) {
        val nextTech = ElijahScienceClient.evaluateTechDevLocally(
            _elijahScienceState.value.techDev.copy(activeToolTab = tabIndex.coerceIn(0, 2))
        )
        _elijahScienceState.value = _elijahScienceState.value.copy(techDev = nextTech)
    }

    fun setLogicGate1(gate: LogicGateType) {
        val nextTech = ElijahScienceClient.evaluateTechDevLocally(
            _elijahScienceState.value.techDev.copy(gate1 = gate)
        )
        _elijahScienceState.value = _elijahScienceState.value.copy(techDev = nextTech)
    }

    fun setLogicGate2(gate: LogicGateType) {
        val nextTech = ElijahScienceClient.evaluateTechDevLocally(
            _elijahScienceState.value.techDev.copy(gate2 = gate)
        )
        _elijahScienceState.value = _elijahScienceState.value.copy(techDev = nextTech)
    }

    fun toggleLogicInput(pin: Char) {
        val t = _elijahScienceState.value.techDev
        val updated = when (pin) {
            'A' -> t.copy(inA = !t.inA)
            'B' -> t.copy(inB = !t.inB)
            else -> t.copy(inC = !t.inC)
        }
        _elijahScienceState.value = _elijahScienceState.value.copy(
            techDev = ElijahScienceClient.evaluateTechDevLocally(updated)
        )
    }

    fun setIotConfig(board: String, sensor: String, pin: String, intervalMs: Int) {
        val updated = _elijahScienceState.value.techDev.copy(
            iotBoard = board,
            iotSensor = sensor,
            iotPin = pin,
            iotIntervalMs = intervalMs
        )
        _elijahScienceState.value = _elijahScienceState.value.copy(
            techDev = ElijahScienceClient.evaluateTechDevLocally(updated)
        )
    }

    fun setApiSchemaConfig(resourceName: String, method: String, endpointPath: String, fieldsCsv: String) {
        val updated = _elijahScienceState.value.techDev.copy(
            apiResourceName = resourceName,
            apiMethod = method,
            apiEndpointPath = endpointPath,
            apiFieldsCsv = fieldsCsv
        )
        _elijahScienceState.value = _elijahScienceState.value.copy(
            techDev = ElijahScienceClient.evaluateTechDevLocally(updated)
        )
    }

    fun runTechDevEvaluation() {
        val cur = _elijahScienceState.value
        val nextTech = ElijahScienceClient.evaluateTechDevLocally(cur.techDev)
        _elijahScienceState.value = cur.copy(
            techDev = nextTech,
            isProcessing = false
        )
    }

    fun saveCurrentTechProject(customTitle: String) {
        val tech = _elijahScienceState.value.techDev
        viewModelScope.launch {
            val (type, cfg, artifact) = when (tech.activeToolTab) {
                1 -> Triple(
                    TechProjectType.IOT_FIRMWARE,
                    mapOf("board" to tech.iotBoard, "sensor" to tech.iotSensor, "pin" to tech.iotPin, "intervalMs" to tech.iotIntervalMs.toString()),
                    tech.iotFirmwareCode
                )
                2 -> Triple(
                    TechProjectType.API_SCHEMA,
                    mapOf("resource" to tech.apiResourceName, "method" to tech.apiMethod, "endpoint" to tech.apiEndpointPath),
                    tech.apiSchemaJson
                )
                else -> Triple(
                    TechProjectType.LOGIC_CIRCUIT,
                    mapOf("gate1" to tech.gate1.symbol, "gate2" to tech.gate2.symbol, "inA" to tech.inA.toString(), "inB" to tech.inB.toString(), "inC" to tech.inC.toString(), "output" to tech.finalOutput.toString()),
                    tech.logicVerilogCode
                )
            }
            val title = customTitle.trim().ifBlank { "${type.label} Prototype" }
            repository.saveTechProject(title, type, tech.lastTechSummary, cfg, artifact)
                .onSuccess { saved ->
                    _statusMessage.value = "Saved ${saved.name} to Cloud Firestore"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Save failed" }
        }
    }

    fun deleteTechProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteTechProject(projectId)
                .onSuccess { _statusMessage.value = "Deleted tech prototype" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    // --- Notifications & WhatsApp-Style Messaging ---

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notifId)
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead(notifications.value)
                .onSuccess { _statusMessage.value = "All notifications marked read" }
        }
    }

    fun deleteNotification(notifId: String) {
        viewModelScope.launch {
            repository.deleteNotification(notifId)
        }
    }

    fun openConversation(conversation: ChatConversation) {
        _activeConversation.value = conversation
        viewModelScope.launch {
            repository.markConversationRead(conversation.id, activeMessages.value)
        }
    }

    fun openConversationById(conversationId: String) {
        val existing = conversations.value.firstOrNull { it.id == conversationId }
        if (existing != null) openConversation(existing)
    }

    fun closeConversation() {
        _activeConversation.value = null
    }

    fun startChatWithUser(person: PersonAccount) {
        if (person.ownerUid.isBlank() || person.ownerUid == currentUserId || person.isTreasury) {
            _statusMessage.value = "Select another registered user to start a chat"
            return
        }
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            repository.getOrCreateConversation(
                otherUid = person.ownerUid,
                otherName = person.name,
                otherHandle = person.handle,
                myName = myName,
                myHandle = myHandle
            ).onSuccess { conv ->
                _activeConversation.value = conv
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not open chat"
            }
        }
    }

    fun createGroup(title: String, description: String, members: List<PersonAccount>) {
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            repository.createGroup(
                title = title,
                description = description,
                members = members,
                myName = myName,
                myHandle = myHandle
            ).onSuccess { group ->
                _activeConversation.value = group
                _statusMessage.value = "Group \"${group.title}\" created"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not create group"
            }
        }
    }

    fun createChannel(title: String, description: String, isPublic: Boolean) {
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            repository.createChannel(
                title = title,
                description = description,
                isPublic = isPublic,
                myName = myName,
                myHandle = myHandle
            ).onSuccess { channel ->
                _activeConversation.value = channel
                _statusMessage.value = "Channel \"${channel.title}\" created"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not create channel"
            }
        }
    }

    fun joinChannel(channel: ChatConversation) {
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            repository.joinChannel(
                channel = channel,
                myName = myName,
                myHandle = myHandle
            ).onSuccess { joined ->
                _activeConversation.value = joined
                _statusMessage.value = "Joined ${joined.title}"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not join channel"
            }
        }
    }

    fun sendChatMessage(text: String, replyToText: String = "") {
        val conv = _activeConversation.value ?: return
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            repository.sendMessage(
                conversation = conv,
                text = text,
                senderName = myName,
                senderHandle = myHandle,
                replyToText = replyToText
            ).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to send message"
            }
        }
    }

    fun replyToConversation(
        conversation: ChatConversation,
        text: String,
        replyToText: String = "",
        onSent: () -> Unit = {}
    ) {
        val clean = text.trim()
        if (conversation.id.isBlank() || clean.isEmpty()) return
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            repository.sendMessage(
                conversation = conversation,
                text = clean,
                senderName = myName,
                senderHandle = myHandle,
                replyToText = replyToText
            ).onSuccess {
                repository.markConversationRead(conversation.id, emptyList())
                onSent()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to send reply"
            }
        }
    }

    fun sendStoryReplyToUser(
        otherUid: String,
        otherName: String,
        otherHandle: String,
        text: String,
        replyToText: String = ""
    ) {
        if (otherUid.isBlank() || otherUid == currentUserId || text.isBlank()) return
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            repository.getOrCreateConversation(
                otherUid = otherUid,
                otherName = otherName.ifBlank { "Creator" },
                otherHandle = otherHandle.ifBlank { "@creator" },
                myName = myName,
                myHandle = myHandle
            ).onSuccess { conv ->
                repository.sendMessage(
                    conversation = conv,
                    text = text,
                    senderName = myName,
                    senderHandle = myHandle,
                    replyToText = replyToText
                ).onSuccess {
                    _statusMessage.value = "Reply sent to ${otherName.ifBlank { "creator" }}"
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to send reply"
                }
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not open chat for reply"
            }
        }
    }

    fun sendChatMediaFromUri(
        context: Context,
        uri: Uri,
        caption: String = "",
        replyToText: String = ""
    ) {
        val conv = _activeConversation.value ?: return
        if (_chatUploadState.value.isUploading) {
            _statusMessage.value = "Please wait for the current attachment to finish sending"
            return
        }
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            _chatUploadState.value = ChatUploadState(isUploading = true, progress = 0.05f, statusLabel = "Reading file…")
            val mediaResult = withContext(Dispatchers.IO) {
                ChatMediaHelper.readUriForChat(context.applicationContext, uri)
            }
            val media = mediaResult.getOrElse { err ->
                _chatUploadState.value = ChatUploadState()
                _statusMessage.value = err.localizedMessage ?: "Could not read attachment"
                return@launch
            }
            _chatUploadState.value = ChatUploadState(
                isUploading = true,
                fileName = media.fileName,
                progress = 0.1f,
                statusLabel = "Preparing ${media.fileName}…"
            )
            repository.sendMediaMessage(
                context = context.applicationContext,
                conversation = conv,
                media = media,
                caption = caption,
                senderName = myName,
                senderHandle = myHandle,
                replyToText = replyToText,
                onProgress = { progress, label ->
                    _chatUploadState.value = ChatUploadState(
                        isUploading = true,
                        fileName = media.fileName,
                        progress = progress,
                        statusLabel = label
                    )
                }
            ).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to send attachment"
            }
            _chatUploadState.value = ChatUploadState()
        }
    }

    fun sendChatVoiceNote(
        context: Context,
        audioFile: File,
        durationMs: Long,
        replyToText: String = ""
    ) {
        val conv = _activeConversation.value ?: return
        if (_chatUploadState.value.isUploading) {
            runCatching { audioFile.delete() }
            _statusMessage.value = "Wait for current upload to finish"
            return
        }
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            _chatUploadState.value = ChatUploadState(isUploading = true, fileName = audioFile.name, progress = 0.1f, statusLabel = "Sending voice note…")
            val mediaResult = withContext(Dispatchers.IO) {
                ChatMediaHelper.readFileForChat(
                    file = audioFile,
                    mimeType = "audio/mp4",
                    messageType = "AUDIO",
                    durationMs = durationMs
                )
            }
            val media = mediaResult.getOrElse { err ->
                runCatching { audioFile.delete() }
                _chatUploadState.value = ChatUploadState()
                _statusMessage.value = err.localizedMessage ?: "Voice note could not be read"
                return@launch
            }
            repository.sendMediaMessage(
                context = context.applicationContext,
                conversation = conv,
                media = media,
                caption = "",
                senderName = myName,
                senderHandle = myHandle,
                replyToText = replyToText,
                onProgress = { progress, label ->
                    _chatUploadState.value = ChatUploadState(
                        isUploading = true,
                        fileName = media.fileName,
                        progress = progress,
                        statusLabel = label
                    )
                }
            ).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to send voice note"
            }
            runCatching { audioFile.delete() }
            _chatUploadState.value = ChatUploadState()
        }
    }

    fun sendChatVideoLink(videoUrl: String, caption: String = "", replyToText: String = "") {
        val conv = _activeConversation.value ?: return
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            repository.sendVideoLinkMessage(
                conversation = conv,
                videoUrl = videoUrl,
                caption = caption,
                senderName = myName,
                senderHandle = myHandle,
                replyToText = replyToText
            ).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to send video link"
            }
        }
    }

    fun loadChatMedia(
        context: Context,
        message: ChatMessage,
        onReady: (File) -> Unit = {}
    ) {
        val cached = _resolvedChatMediaPaths.value[message.id]
        if (!cached.isNullOrBlank() && File(cached).exists()) {
            onReady(File(cached))
            return
        }
        if (_loadingChatMediaIds.value.contains(message.id)) return
        _loadingChatMediaIds.update { it + message.id }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.resolveChatMediaFile(context.applicationContext, message)
            }
            result.onSuccess { file ->
                _resolvedChatMediaPaths.update { it + (message.id to file.absolutePath) }
                onReady(file)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not load attachment"
            }
            _loadingChatMediaIds.update { it - message.id }
        }
    }

    fun markActiveConversationRead() {
        val conv = _activeConversation.value ?: return
        viewModelScope.launch {
            repository.markConversationRead(conv.id, activeMessages.value)
        }
    }

    fun markConversationAsRead(conversationId: String) {
        if (conversationId.isBlank()) return
        viewModelScope.launch {
            repository.markConversationRead(conversationId, emptyList())
        }
    }

    fun deleteChatMessage(messageId: String) {
        val conv = _activeConversation.value ?: return
        val chunkCount = activeMessages.value.firstOrNull { it.id == messageId }?.mediaChunkCount ?: 0
        viewModelScope.launch {
            repository.deleteMessage(conv.id, messageId, chunkCount)
                .onFailure { err -> _statusMessage.value = err.localizedMessage ?: "Delete failed" }
        }
    }

    fun sendChatTone(
        context: Context,
        wavBytes: ByteArray,
        fileName: String,
        durationMs: Long,
        label: String,
        replyToText: String = ""
    ) {
        val conv = _activeConversation.value ?: return
        if (_chatUploadState.value.isUploading) {
            _statusMessage.value = "Wait for current upload to finish"
            return
        }
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            _chatUploadState.value = ChatUploadState(
                isUploading = true,
                fileName = fileName,
                progress = 0.2f,
                statusLabel = "Sending tone: $label…"
            )
            val media = PickedChatMedia(
                fileName = ChatMediaHelper.sanitizeFileName(fileName, "tone.wav"),
                mimeType = AudioToneSynthesizer.WAV_MIME_TYPE,
                messageType = "TONE",
                sizeBytes = wavBytes.size.toLong(),
                durationMs = durationMs.coerceAtLeast(150L),
                bytes = wavBytes
            )
            repository.sendMediaMessage(
                context = context.applicationContext,
                conversation = conv,
                media = media,
                caption = label,
                senderName = myName,
                senderHandle = myHandle,
                replyToText = replyToText,
                onProgress = { progress, status ->
                    _chatUploadState.value = ChatUploadState(
                        isUploading = true,
                        fileName = media.fileName,
                        progress = progress,
                        statusLabel = status
                    )
                }
            ).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to send tone message"
            }
            _chatUploadState.value = ChatUploadState()
        }
    }

    fun startAudioCall() = startCallInternal("AUDIO")
    fun startVideoCall() = startCallInternal("VIDEO")

    private fun startCallInternal(callType: String) {
        val conv = _activeConversation.value ?: return
        startCallForConversation(conv, callType)
    }

    fun startCallForConversation(conversation: ChatConversation, callType: String) {
        if (conversation.id.isBlank()) return
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            repository.startCall(
                conversation = conversation,
                callType = callType,
                myName = myName,
                myHandle = myHandle
            ).onSuccess { session ->
                _activeCallId.value = session.id
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not start call"
            }
        }
    }

    fun answerIncomingCall(call: CallSession) {
        viewModelScope.launch {
            repository.answerCall(call.id)
                .onSuccess { _activeCallId.value = call.id }
                .onFailure { err -> _statusMessage.value = err.localizedMessage ?: "Could not answer call" }
        }
    }

    fun declineIncomingCall(call: CallSession) {
        val myName = userProfile.value?.displayName?.ifBlank { "Member" } ?: "Member"
        viewModelScope.launch {
            repository.declineCall(call, myName)
            if (_activeCallId.value == call.id) _activeCallId.value = null
        }
    }

    fun endActiveCall(durationSec: Long) {
        val call = activeCall.value ?: run {
            _activeCallId.value = null
            return
        }
        val myName = userProfile.value?.displayName?.ifBlank { "Member" } ?: "Member"
        _activeCallId.value = null
        viewModelScope.launch {
            repository.endCall(call, durationSec, myName)
        }
    }

    fun toggleActiveCallMute(muted: Boolean) {
        val call = activeCall.value ?: return
        val isCaller = call.callerUid == currentUserId
        val myVideo = if (isCaller) call.callerVideoOn else call.calleeVideoOn
        viewModelScope.launch {
            repository.updateCallMediaState(call.id, isCaller, muted, myVideo)
        }
    }

    fun toggleActiveCallVideo(videoOn: Boolean) {
        val call = activeCall.value ?: return
        val isCaller = call.callerUid == currentUserId
        val myMuted = if (isCaller) call.callerMuted else call.calleeMuted
        viewModelScope.launch {
            repository.updateCallMediaState(call.id, isCaller, myMuted, videoOn)
        }
    }

    fun sendActiveCallVoiceBurst(file: File, durationMs: Long) {
        val call = activeCall.value ?: run {
            runCatching { file.delete() }
            return
        }
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { runCatching { file.readBytes() }.getOrNull() }
            runCatching { file.delete() }
            if (bytes != null && bytes.isNotEmpty()) {
                repository.sendCallAudioClip(
                    call = call,
                    audioBytes = bytes,
                    mimeType = "audio/mp4",
                    durationMs = durationMs,
                    label = "Voice burst • ${ChatMediaHelper.formatDuration(durationMs)}"
                ).onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Voice burst too large"
                }
            }
        }
    }

    fun sendActiveCallChime() {
        val call = activeCall.value ?: return
        val preset = AudioToneSynthesizer.presets.last()
        val wav = AudioToneSynthesizer.synthesizePreset(preset)
        viewModelScope.launch {
            repository.sendCallAudioClip(
                call = call,
                audioBytes = wav,
                mimeType = AudioToneSynthesizer.WAV_MIME_TYPE,
                durationMs = preset.durationMs,
                label = preset.label
            )
        }
    }

    // --- WhatsApp-Style Contacts Actions ---

    fun saveContact(contact: SavedContact) {
        viewModelScope.launch {
            repository.upsertContact(contact)
                .onSuccess { saved ->
                    _statusMessage.value = if (saved.isOnVibeReel) {
                        "Saved ${saved.displayName} (On ZR)"
                    } else {
                        "Saved ${saved.displayName} to contacts"
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not save contact"
                }
        }
    }

    fun savePersonAsContact(person: PersonAccount) {
        val contact = SavedContact(
            displayName = person.name,
            phoneNumber = person.accountNumber,
            handle = person.handle,
            accountNumber = person.accountNumber,
            linkedUid = person.ownerUid,
            about = "On ZR • ${person.handle}",
            source = "DIRECTORY"
        )
        saveContact(contact)
    }

    fun saveActiveConversationAsContact() {
        val conv = _activeConversation.value ?: return
        val otherUid = conv.otherUid(currentUserId)
        val matched = people.value.firstOrNull { it.ownerUid == otherUid }
        val contact = SavedContact(
            displayName = conv.otherName(currentUserId),
            phoneNumber = matched?.accountNumber.orEmpty(),
            handle = conv.otherHandle(currentUserId),
            accountNumber = matched?.accountNumber.orEmpty(),
            linkedUid = otherUid,
            about = "On ZR • ${conv.otherHandle(currentUserId)}",
            source = "MANUAL"
        )
        saveContact(contact)
    }

    fun toggleContactFavorite(contact: SavedContact) {
        viewModelScope.launch {
            repository.toggleContactFavorite(contact.id, !contact.isFavorite)
                .onFailure { err -> _statusMessage.value = err.localizedMessage ?: "Could not update favorite" }
        }
    }

    fun deleteContact(contactId: String) {
        viewModelScope.launch {
            repository.deleteContact(contactId)
                .onSuccess { _statusMessage.value = "Contact removed" }
                .onFailure { err -> _statusMessage.value = err.localizedMessage ?: "Could not remove contact" }
        }
    }

    /**
     * Automatically reads the device address book, cross-references the lookup
     * directory for green/red registration ticks, and writes only new or changed
     * contacts (preserving user favorites and custom edits).
     */
    fun syncDeviceContacts(context: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastAutoSyncEpochMs < 20_000L) return
        if (!syncInFlight.compareAndSet(false, true)) return
        viewModelScope.launch {
            _isAutoSyncingContacts.value = true
            try {
                val readRes = withContext(Dispatchers.IO) {
                    ContactsHelper.readDeviceContacts(context.applicationContext)
                }
                val entries = readRes.getOrElse { err ->
                    Log.w(TAG, "Auto-sync contacts skipped", err)
                    return@launch
                }
                lastAutoSyncEpochMs = System.currentTimeMillis()
                if (entries.isEmpty()) {
                    _lastAutoSyncSummary.value = "Auto-sync active • no phone numbers found"
                    return@launch
                }
                val allPeople = people.value
                val lookupSnapshot = userLookupEntries.value
                val existingById = contacts.value.associateBy { it.id }
                val existingByPhoneTail = contacts.value.mapNotNull { c ->
                    val tail = ContactsHelper.normalizePhoneDigits(c.phoneNumber).takeLast(9)
                    if (tail.length >= 6) tail to c else null
                }.toMap()

                val toUpsert = mutableListOf<SavedContact>()
                var matchedTotal = 0
                entries.forEach { entry ->
                    val resolved = ContactsHelper.resolveDeviceContact(
                        entry = entry,
                        people = allPeople,
                        currentUserId = currentUserId,
                        source = "AUTO_SYNC",
                        lookupEntries = lookupSnapshot
                    )
                    if (resolved.isOnVibeReel) matchedTotal++
                    val tail = entry.normalizedDigits.takeLast(9)
                    val existing = existingById[resolved.id] ?: if (tail.length >= 6) existingByPhoneTail[tail] else null
                    val merged = if (existing != null) {
                        resolved.copy(
                            id = existing.id,
                            isFavorite = existing.isFavorite,
                            displayName = if (existing.source == "MANUAL") existing.displayName else resolved.displayName
                        )
                    } else {
                        resolved
                    }
                    val changed = existing == null ||
                        existing.displayName != merged.displayName ||
                        existing.phoneNumber != merged.phoneNumber ||
                        existing.linkedUid != merged.linkedUid ||
                        existing.handle != merged.handle ||
                        existing.accountNumber != merged.accountNumber
                    if (changed) {
                        toUpsert.add(merged)
                    }
                }
                if (toUpsert.isNotEmpty()) {
                    repository.importContacts(toUpsert).onFailure { err ->
                        Log.w(TAG, "Auto-sync import error", err)
                    }
                }
                _lastAutoSyncSummary.value = if (matchedTotal > 0) {
                    "Auto-synced ${entries.size} contacts • $matchedTotal on ZR"
                } else {
                    "Auto-synced ${entries.size} phone contacts"
                }
            } finally {
                _isAutoSyncingContacts.value = false
                syncInFlight.set(false)
            }
        }
    }

    fun registerMyLookupPhone(phone: String) {
        viewModelScope.launch {
            repository.registerMyLookupPhone(phone)
                .onSuccess { saved ->
                    _statusMessage.value = if (saved.isBlank()) {
                        "Phone number removed from lookup directory"
                    } else {
                        "Phone number $saved is now discoverable (friends will see a green tick)"
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not update lookup phone"
                }
        }
    }

    fun recheckSavedContactsRegistration() {
        viewModelScope.launch {
            val snapshotContacts = contacts.value
            val snapshotLookup = userLookupEntries.value
            val snapshotPeople = people.value
            val upgraded = snapshotContacts.mapNotNull { c ->
                UserLookupHelper.upgradeContactIfRegistered(
                    contact = c,
                    entries = snapshotLookup,
                    people = snapshotPeople,
                    myUid = currentUserId
                )
            }
            if (upgraded.isEmpty()) {
                val registeredCount = snapshotContacts.count { it.isOnVibeReel }
                _statusMessage.value = "Lookup checked: $registeredCount of ${snapshotContacts.size} contacts registered"
                return@launch
            }
            var updatedCount = 0
            upgraded.forEach { u ->
                if (repository.upsertContact(u).isSuccess) updatedCount++
            }
            _statusMessage.value = if (updatedCount == 1) {
                "1 contact is now registered on ZR (green tick updated)"
            } else {
                "$updatedCount contacts are now registered on ZR (green ticks updated)"
            }
        }
    }

    suspend fun verifyUserLookupLive(query: String): UserLookupResult {
        val local = UserLookupHelper.lookupQuery(
            query = query,
            entries = userLookupEntries.value,
            people = people.value,
            myUid = currentUserId
        )
        if (local.isRegistered) return local
        val direct = repository.lookupUserDirect(query) ?: return local
        val status = if (currentUserId.isNotBlank() && direct.ownerUid == currentUserId) {
            UserLookupStatus.SELF
        } else {
            UserLookupStatus.REGISTERED
        }
        return UserLookupResult(
            query = query.trim(),
            status = status,
            matchedBy = direct.kind,
            entry = direct,
            matchedPerson = people.value.firstOrNull { !it.isTreasury && it.ownerUid == direct.ownerUid }
        )
    }

    fun saveLookupResultAsContact(result: UserLookupResult) {
        val entry = result.entry ?: return
        val contact = SavedContact(
            displayName = entry.displayName.ifBlank { entry.handle.ifBlank { result.query } },
            phoneNumber = if (result.matchedBy == "PHONE") result.query else entry.accountNumber,
            handle = entry.handle,
            accountNumber = entry.accountNumber,
            linkedUid = entry.ownerUid,
            about = "On ZR • ${entry.handle.ifBlank { "Verified" }}",
            source = "DIRECTORY"
        )
        saveContact(contact)
    }

    fun startChatWithLookupResult(result: UserLookupResult) {
        val entry = result.entry ?: return
        if (entry.ownerUid.isBlank() || entry.ownerUid == currentUserId) return
        val person = result.matchedPerson ?: PersonAccount(
            id = entry.ownerUid,
            ownerUid = entry.ownerUid,
            name = entry.displayName,
            handle = entry.handle.ifBlank { "@zr" },
            accountNumber = entry.accountNumber
        )
        startChatWithUser(person)
    }

    fun startCallWithLookupResult(result: UserLookupResult, callType: String) {
        val entry = result.entry ?: return
        if (entry.ownerUid.isBlank() || entry.ownerUid == currentUserId) return
        val tempContact = SavedContact(
            displayName = entry.displayName,
            handle = entry.handle,
            accountNumber = entry.accountNumber,
            linkedUid = entry.ownerUid
        )
        startCallWithContact(tempContact, callType)
    }

    fun startChatWithContact(contact: SavedContact) {
        if (!contact.isOnVibeReel) {
            _statusMessage.value = "${contact.displayName} isn't on ZR yet — send an invite!"
            return
        }
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            repository.getOrCreateConversation(
                otherUid = contact.linkedUid,
                otherName = contact.displayName,
                otherHandle = contact.handle.ifBlank { "@zr" },
                myName = myName,
                myHandle = myHandle
            ).onSuccess { conv ->
                _activeConversation.value = conv
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not open chat"
            }
        }
    }

    fun startCallWithContact(contact: SavedContact, callType: String) {
        if (!contact.isOnVibeReel) {
            _statusMessage.value = "${contact.displayName} isn't on ZR yet — send an invite!"
            return
        }
        val profile = userProfile.value
        val myName = profile?.displayName?.ifBlank { "Member" } ?: "Member"
        val myHandle = profile?.handle?.ifBlank { "@zr" } ?: "@zr"
        viewModelScope.launch {
            repository.getOrCreateConversation(
                otherUid = contact.linkedUid,
                otherName = contact.displayName,
                otherHandle = contact.handle.ifBlank { "@zr" },
                myName = myName,
                myHandle = myHandle
            ).onSuccess { conv ->
                _activeConversation.value = conv
                repository.startCall(
                    conversation = conv,
                    callType = callType,
                    myName = myName,
                    myHandle = myHandle
                ).onSuccess { session ->
                    _activeCallId.value = session.id
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not start call"
                }
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not start call"
            }
        }
    }

    private fun pushMoleculeUndo() {
        if (moleculeUndoStack.size >= 25) moleculeUndoStack.removeFirst()
        moleculeUndoStack.addLast(_elijahScienceState.value.molecule)
    }

    private fun updateMoleculeAndAnalyze(
        nextMol: MoleculeGraph,
        selectedAtomId: String?,
        pendingBondAtomId: String?
    ) {
        val cur = _elijahScienceState.value
        val localAnalysis = ElijahScienceClient.analyzeLocally(nextMol, cur.elements)
        _elijahScienceState.value = cur.copy(
            molecule = nextMol,
            analysis = localAnalysis,
            selectedAtomId = selectedAtomId,
            pendingBondAtomId = pendingBondAtomId,
            undoStackSize = moleculeUndoStack.size
        )
    }

    private fun findNearestAtom(
        graph: MoleculeGraph,
        nx: Float,
        ny: Float,
        threshold: Float
    ) = graph.atoms
        .map { it to hypot((it.x - nx).toDouble(), (it.y - ny).toDouble()).toFloat() }
        .filter { it.second <= threshold }
        .minByOrNull { it.second }
        ?.first

    private fun findNearestBond(
        graph: MoleculeGraph,
        nx: Float,
        ny: Float,
        threshold: Float
    ) = graph.bonds.firstOrNull { bond ->
        val a1 = graph.atoms.firstOrNull { it.id == bond.fromId } ?: return@firstOrNull false
        val a2 = graph.atoms.firstOrNull { it.id == bond.toId } ?: return@firstOrNull false
        pointToSegmentDistance(nx, ny, a1.x, a1.y, a2.x, a2.y) <= threshold
    }

    private fun pointToSegmentDistance(
        px: Float,
        py: Float,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float
    ): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        if (lenSq == 0f) return hypot((px - x1).toDouble(), (py - y1).toDouble()).toFloat()
        val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
        val projX = x1 + t * dx
        val projY = y1 + t * dy
        return hypot((px - projX).toDouble(), (py - projY).toDouble()).toFloat()
    }

    private companion object {
        const val TAG = "VibeReelVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
