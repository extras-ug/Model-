package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdCampaign
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.FeedMode
import com.example.data.model.LoanRecord
import com.example.data.model.MainTab
import com.example.data.model.PersonAccount
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.SavingsVault
import com.example.data.model.ServiceSection
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.VibeReelRepository
import com.example.studio.ArchitectureRoom
import com.example.studio.StudioExportRecord
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

fun Reel.creatorFollowKey(): String {
    val cleanHandle = creatorHandle.removePrefix("@").replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    return "${cleanHandle}_${userId}".take(128)
}

@OptIn(ExperimentalCoroutinesApi::class)
class VibeReelViewModel(
    private val repository: VibeReelRepository,
    private val currentUserId: String = VibeReelRepository.LOCAL_USER_ID
) : ViewModel() {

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

    private val _selectedLedgerPersonId = MutableStateFlow<String>(VibeReelRepository.OWNER_PERSON_ID)
    val selectedLedgerPersonId: StateFlow<String> = _selectedLedgerPersonId.asStateFlow()

    private val _showCreateSheet = MutableStateFlow(false)
    val showCreateSheet: StateFlow<Boolean> = _showCreateSheet.asStateFlow()

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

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
            emit(UiState.Error(error.message ?: "Unable to load reels"))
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

    val activeCommentsState: StateFlow<UiState<List<ReelComment>>> = _activeCommentReelId
        .flatMapLatest { reelId ->
            if (reelId.isNullOrBlank()) {
                flowOf<UiState<List<ReelComment>>>(UiState.Success(emptyList()))
            } else {
                repository.observeComments(reelId)
                    .map<List<ReelComment>, UiState<List<ReelComment>>> { UiState.Success(it) }
                    .catch { error ->
                        if (error is CancellationException) throw error
                        Log.w(TAG, "Error observing comments", error)
                        emit(UiState.Error(error.message ?: "Unable to load comments"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    init {
        viewModelScope.launch {
            repository.ensureInitialData()
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun openServicesSection(section: ServiceSection) {
        _selectedServiceSection.value = section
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
        _selectedTab.value = MainTab.DISCOVER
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
        onPublished: () -> Unit
    ) {
        viewModelScope.launch {
            _isPublishing.value = true
            try {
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
                    _statusMessage.value = "Please select a video first."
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

    // --- Banking, People P2P Transfers, Savings, Loans, Ads & Services ---

    fun addPerson(name: String, handle: String, initialBalance: Double) {
        viewModelScope.launch {
            repository.addPerson(name, handle, initialBalance)
                .onSuccess { person ->
                    _selectedLedgerPersonId.value = person.id
                    _statusMessage.value = "Added ${person.name} (${person.handle})"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Could not add person" }
        }
    }

    fun depositToPerson(personId: String, amount: Double, sourceLabel: String) {
        viewModelScope.launch {
            repository.depositToPerson(personId, amount, sourceLabel)
                .onSuccess { _statusMessage.value = "Added $${"%.2f".format(amount)}" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Deposit failed" }
        }
    }

    fun transferBetweenPeople(fromPersonId: String, toPersonId: String, amount: Double, note: String) {
        viewModelScope.launch {
            repository.transferBetweenPeople(fromPersonId, toPersonId, amount, note)
                .onSuccess {
                    val fromName = people.value.firstOrNull { it.id == fromPersonId }?.name ?: "Sender"
                    val toName = people.value.firstOrNull { it.id == toPersonId }?.name ?: "Recipient"
                    _statusMessage.value = "Transferred $${"%.2f".format(amount)} from $fromName to $toName"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Transfer failed" }
        }
    }

    fun depositToBank(amount: Double, sourceLabel: String) {
        viewModelScope.launch {
            repository.depositToBank(amount, sourceLabel)
                .onSuccess { _statusMessage.value = "Added $${"%.2f".format(amount)} to Elijah Checking" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Deposit failed" }
        }
    }

    fun payServiceBill(serviceName: String, reference: String, amount: Double) {
        viewModelScope.launch {
            repository.payServiceBill(serviceName, reference, amount)
                .onSuccess { _statusMessage.value = "$serviceName payment ($${"%.2f".format(amount)}) completed" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Payment failed" }
        }
    }

    fun claimCreatorEarnings() {
        val totalLikes = (publicReelsState.value as? UiState.Success)?.data
            ?.sumOf { it.likesCount } ?: 50L
        viewModelScope.launch {
            repository.claimCreatorEarnings(totalLikes)
                .onSuccess { payout ->
                    _statusMessage.value = "Claimed $${"%.2f".format(payout)} creator payout!"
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
                .onSuccess { _statusMessage.value = "Moved $${"%.2f".format(amount)} to Elijah Checking" }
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

    private companion object {
        const val TAG = "ElijahVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
