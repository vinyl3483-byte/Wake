package com.telefam.company.app.ui.auth

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.telefam.company.app.auth.AuthSession
import com.telefam.company.app.auth.SendOtpOutcome
import com.telefam.company.app.auth.TelefamAuthRepository
import com.telefam.company.app.auth.VerificationChannel
import com.telefam.company.app.auth.VerifyOutcome
import com.telefam.company.app.chat.ChatConversationUi
import com.telefam.company.app.chat.ChatMessageUi
import com.telefam.company.app.data.local.ContactActionOutcome
import com.telefam.company.app.data.local.ContactsFilterTab
import com.telefam.company.app.data.local.OwnerProfile
import com.telefam.company.app.data.local.PrivacySettingsModel
import com.telefam.company.app.data.local.TelefamContact
import com.telefam.company.app.media.CropViewportParams
import com.telefam.company.app.stickers.StickerAtlasItem
import com.telefam.company.app.stickers.StickerAtlasTab
import com.telefam.company.app.stickers.StickerCategoryChip
import com.telefam.company.app.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CountryCodeOption(
    val flagEmoji: String,
    val name: String,
    val dialCode: String,
    val iso2: String = ""
)

val DefaultCountries = listOf(
    CountryCodeOption("\uD83C\uDDF0\uD83C\uDDEA", "Kenya", "+254", "KE"),
    CountryCodeOption("\uD83C\uDDFA\uD83C\uDDF8", "United States", "+1", "US"),
    CountryCodeOption("\uD83C\uDDEC\uD83C\uDDE7", "United Kingdom", "+44", "GB"),
    CountryCodeOption("\uD83C\uDDF9\uD83C\uDDFF", "Tanzania", "+255", "TZ"),
    CountryCodeOption("\uD83C\uDDFA\uD83C\uDDEC", "Uganda", "+256", "UG"),
    CountryCodeOption("\uD83C\uDDF7\uD83C\uDDFC", "Rwanda", "+250", "RW"),
    CountryCodeOption("\uD83C\uDDF3\uD83C\uDDEC", "Nigeria", "+234", "NG"),
    CountryCodeOption("\uD83C\uDDFF\uD83C\uDDE6", "South Africa", "+27", "ZA"),
    CountryCodeOption("\uD83C\uDDEE\uD83C\uDDF3", "India", "+91", "IN"),
    CountryCodeOption("\uD83C\uDDE6\uD83C\uDDEA", "United Arab Emirates", "+971", "AE"),
    CountryCodeOption("\uD83C\uDDE9\uD83C\uDDEA", "Germany", "+49", "DE"),
    CountryCodeOption("\uD83C\uDDEB\uD83C\uDDF7", "France", "+33", "FR")
)

fun flagEmojiForIso2(iso2: String): String {
    val clean = iso2.trim().uppercase()
    if (clean.length != 2 || !clean.all { it in 'A'..'Z' }) return "\uD83C\uDDF0\uD83C\uDDEA"
    val first = Character.codePointAt(clean, 0) - 'A'.code + 0x1F1E6
    val second = Character.codePointAt(clean, 1) - 'A'.code + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
}

enum class AuthStep {
    INPUT,
    OTP_VERIFY,
    AUTHENTICATED
}

enum class HomeTab(val index: Int) {
    CHATS(0),
    CONTACTS(1),
    POST(2),
    FEEDS(3),
    PROFILE(4);

    companion object {
        fun fromIndex(idx: Int): HomeTab = entries.firstOrNull { it.index == idx } ?: CHATS
    }
}

enum class HomeSubDestination {
    NONE,
    PRIVACY_SETTINGS,
    THEME_PICKER,
    BUBBLE_STYLES,
    ARCHIVED_CHATS,
    MESSAGE_REQUESTS,
    LOCKED_CHATS
}

data class TelefamAuthUiState(
    val isReady: Boolean = false,
    val step: AuthStep = AuthStep.INPUT,
    val channel: VerificationChannel = VerificationChannel.PHONE,
    val selectedCountry: CountryCodeOption = DefaultCountries.first(),
    val phoneInput: String = "",
    val emailInput: String = "",
    val otpDigits: String = "",
    val challengeId: String = "",
    val maskedTarget: String = "",
    val lastSentTargetFormatted: String = "",
    val cooldownRemainingSeconds: Long = 0L,
    val lastCooldownTotalSeconds: Long = 60L,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val session: AuthSession = AuthSession(isAuthenticated = false),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePresetId: String = "classic_telefam",
    val bubbleStyleId: String = "crimson_classic",
    val privacySettings: PrivacySettingsModel = PrivacySettingsModel(),
    val activeHomeTab: HomeTab = HomeTab.CHATS,
    val homeSubDestination: HomeSubDestination = HomeSubDestination.NONE,
    val chatReturnSubDestination: HomeSubDestination = HomeSubDestination.NONE,
    val ownerProfile: OwnerProfile? = null,
    val isRefreshingProfile: Boolean = false,
    val profileStatusMessage: String? = null,
    val allCachedContacts: List<TelefamContact> = emptyList(),
    val visibleContacts: List<TelefamContact> = emptyList(),
    val contactsTab: ContactsFilterTab = ContactsFilterTab.ALL,
    val contactsSearchQuery: String = "",
    val isContactsLoadingInitial: Boolean = false,
    val isContactsLoadingMore: Boolean = false,
    val contactsHasMore: Boolean = false,
    val contactsLoadedLimit: Int = 8,
    val selectedContactProfile: TelefamContact? = null,
    val contactEdgeSheetTitle: String? = null,
    val contactEdgeUsers: List<TelefamContact> = emptyList(),
    val isContactEdgeLoading: Boolean = false,
    val conversations: List<ChatConversationUi> = emptyList(),
    val isRefreshingConversations: Boolean = false,
    val activeChatPeer: TelefamContact? = null,
    val chatMessages: List<ChatMessageUi> = emptyList(),
    val chatInputText: String = "",
    val replyTargetMessage: ChatMessageUi? = null,
    val editingTargetMessage: ChatMessageUi? = null,
    val forwardTargetMessage: ChatMessageUi? = null,
    val greetingSticker: StickerAtlasItem? = null,
    val activeChatMutedUntilEpochSec: Long = 0L,
    val activeChatDisappearingSeconds: Long = 0L,
    val activeChatLastSeenLabel: String = "last seen recently",
    val activeChatPinnedMessageId: String? = null,
    val activeChatPinnedMessagePreview: String = "",
    val activeChatPeerAllowsScreenshot: Boolean = true,
    val activeChatPeerAllowsCopy: Boolean = true,
    val activeChatPeerAllowsForward: Boolean = true,
    val activeChatIsArchived: Boolean = false,
    val activeChatIsLocked: Boolean = false,
    val activeChatRequestStatus: String = "ACCEPTED",
    val reactionEmojiPool: List<String> = emptyList(),
    val activeSafetyNumberFormatted: String = "",
    val activeSafetyNumberVerified: Boolean = false,
    val showStickerSheet: Boolean = false,
    val stickerTab: StickerAtlasTab = StickerAtlasTab.STICKERS,
    val stickerQuery: String = "",
    val stickerCategories: List<StickerCategoryChip> = emptyList(),
    val stickerItems: List<StickerAtlasItem> = emptyList(),
    val isStickersLoading: Boolean = false,
    val isStickersLoadingMore: Boolean = false,
    val stickersHasMore: Boolean = false,
    val stickerPage: Int = 1,
    val previewStickerItem: StickerAtlasItem? = null,
    val hasLockedChatsPassword: Boolean = false,
    val isLockedChatsUnlocked: Boolean = false,
    val lockedChatsError: String? = null,
    val lockedChatsCooldownSeconds: Long = 0L,
    val pendingLockPeerUserId: String? = null
)

class TelefamAuthViewModel(
    private val repository: TelefamAuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TelefamAuthUiState())
    val uiState: StateFlow<TelefamAuthUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null
    private var lockedCooldownJob: Job? = null
    private var profileObserveJob: Job? = null
    private var contactsObserveJob: Job? = null
    private var selectedContactObserveJob: Job? = null
    private var privacyObserveJob: Job? = null
    private var conversationsObserveJob: Job? = null
    private var chatMessagesObserveJob: Job? = null

    init {
        viewModelScope.launch {
            // Offline-first instant load from C++ ChaCha20-Poly1305 vault
            repository.ensureInitialized()
            val saved = repository.getSavedSession()
            val savedTheme = repository.getSavedThemeMode()
            val savedPreset = repository.getSavedThemePreset()
            val savedBubble = repository.getSavedBubbleStyle()
            val savedTab = HomeTab.fromIndex(repository.getSavedLastTab())
            val hasLockedPass = repository.hasLockedChatsPassword()
            _uiState.update {
                it.copy(
                    isReady = true,
                    step = if (saved.isAuthenticated) AuthStep.AUTHENTICATED else AuthStep.INPUT,
                    session = saved,
                    themeMode = savedTheme,
                    themePresetId = savedPreset,
                    bubbleStyleId = savedBubble,
                    activeHomeTab = savedTab,
                    hasLockedChatsPassword = hasLockedPass
                )
            }
            if (saved.isAuthenticated) {
                startObservingProfile(saved)
                // Non-blocking background sync when online
                val synced = repository.syncHomeBootstrapIfOnline()
                if (synced != null) {
                    _uiState.update { state ->
                        state.copy(
                            themeMode = if (savedTheme == ThemeMode.SYSTEM) synced.first else state.themeMode,
                            themePresetId = synced.second,
                            bubbleStyleId = synced.third
                        )
                    }
                }
                repository.flushPendingProfileSync()
                repository.refreshOwnerProfile()
                repository.refreshPrivacySettings()
            }
        }
    }

    private fun startObservingProfile(session: AuthSession) {
        if (!session.isAuthenticated || session.userId.isBlank()) return
        profileObserveJob?.cancel()
        profileObserveJob = viewModelScope.launch {
            repository.ensureCachedOwnerProfile(session)
            repository.observeOwnerProfile(session.userId).collect { profile ->
                _uiState.update { it.copy(ownerProfile = profile) }
            }
        }
        privacyObserveJob?.cancel()
        privacyObserveJob = viewModelScope.launch {
            repository.observePrivacySettings(session.userId).collect { privacy ->
                repository.updateChatPrivacySnapshot(privacy)
                _uiState.update { it.copy(privacySettings = privacy) }
            }
        }
        contactsObserveJob?.cancel()
        contactsObserveJob = viewModelScope.launch {
            repository.observeActiveContacts(session.userId).collect { list ->
                _uiState.update { state ->
                    val filtered = repository.filterContactsLocal(list, state.contactsTab, state.contactsSearchQuery)
                    val paged = filtered.take(state.contactsLoadedLimit)
                    state.copy(
                        allCachedContacts = list,
                        visibleContacts = paged,
                        contactsHasMore = filtered.size > paged.size || state.contactsHasMore
                    )
                }
            }
        }
        conversationsObserveJob?.cancel()
        conversationsObserveJob = viewModelScope.launch {
            repository.observeConversations(session.userId).collect { convs ->
                val activePeerId = _uiState.value.activeChatPeer?.userId
                val activeConv = activePeerId?.let { pid -> convs.firstOrNull { it.peerUserId == pid } }
                _uiState.update { state ->
                    state.copy(
                        conversations = convs,
                        activeChatMutedUntilEpochSec = activeConv?.mutedUntilEpochSec ?: state.activeChatMutedUntilEpochSec,
                        activeChatDisappearingSeconds = activeConv?.disappearingSeconds ?: state.activeChatDisappearingSeconds,
                        activeChatLastSeenLabel = activeConv?.lastSeenLabel ?: state.activeChatLastSeenLabel,
                        activeChatPinnedMessageId = activeConv?.pinnedMessageId,
                        activeChatPinnedMessagePreview = activeConv?.pinnedMessagePreview.orEmpty(),
                        activeChatPeerAllowsScreenshot = activeConv?.peerAllowsScreenshot ?: state.activeChatPeerAllowsScreenshot,
                        activeChatPeerAllowsCopy = activeConv?.peerAllowsCopy ?: state.activeChatPeerAllowsCopy,
                        activeChatPeerAllowsForward = activeConv?.peerAllowsForward ?: state.activeChatPeerAllowsForward,
                        activeChatIsArchived = activeConv?.isArchived ?: state.activeChatIsArchived,
                        activeChatIsLocked = activeConv?.isLocked ?: state.activeChatIsLocked,
                        activeChatRequestStatus = activeConv?.requestStatus ?: state.activeChatRequestStatus
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.startChatRealtime()
            val greet = repository.fetchGreetingSticker()
            val emojiPool = repository.loadReactionEmojiPool()
            _uiState.update {
                it.copy(
                    greetingSticker = greet ?: it.greetingSticker,
                    reactionEmojiPool = emojiPool
                )
            }
        }
        loadContactsDirectory(reset = true)
    }

    fun selectCountry(country: CountryCodeOption) {
        _uiState.update { it.copy(selectedCountry = country, errorMessage = null) }
    }

    fun onPhoneChanged(value: String) {
        val cleaned = value.filter { it.isDigit() || it == ' ' || it == '-' }.take(18)
        _uiState.update { it.copy(phoneInput = cleaned, errorMessage = null) }
    }

    fun onEmailChanged(value: String) {
        _uiState.update { it.copy(emailInput = value.take(254), errorMessage = null) }
    }

    fun toggleInputChannel() {
        _uiState.update { state ->
            val nextChannel = if (state.channel == VerificationChannel.PHONE) {
                VerificationChannel.EMAIL
            } else {
                VerificationChannel.PHONE
            }
            state.copy(channel = nextChannel, errorMessage = null)
        }
    }

    fun onOtpChanged(value: String) {
        val digits = value.filter { it.isDigit() }.take(6)
        _uiState.update { it.copy(otpDigits = digits, errorMessage = null) }
    }

    fun formatCountdown(seconds: Long): String = repository.formatCountdown(seconds)

    fun toggleTheme(currentlyDark: Boolean) {
        val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        _uiState.update { it.copy(themeMode = next) }
        viewModelScope.launch {
            repository.saveThemeMode(next)
        }
    }

    fun selectHomeTab(tab: HomeTab) {
        selectedContactObserveJob?.cancel()
        _uiState.update {
            it.copy(
                activeHomeTab = tab,
                homeSubDestination = HomeSubDestination.NONE,
                chatReturnSubDestination = HomeSubDestination.NONE,
                isLockedChatsUnlocked = false,
                lockedChatsError = null,
                pendingLockPeerUserId = null,
                selectedContactProfile = null,
                contactEdgeSheetTitle = null,
                contactEdgeUsers = emptyList()
            )
        }
        viewModelScope.launch {
            repository.saveLastTab(tab.index)
        }
        if (tab == HomeTab.CONTACTS) {
            loadContactsDirectory(reset = true)
        }
    }

    fun openHomeSubDestination(destination: HomeSubDestination) {
        _uiState.update {
            it.copy(
                homeSubDestination = destination,
                lockedChatsError = null,
                isLockedChatsUnlocked = if (destination == HomeSubDestination.LOCKED_CHATS) false else it.isLockedChatsUnlocked
            )
        }
        if (destination == HomeSubDestination.PRIVACY_SETTINGS) {
            viewModelScope.launch {
                repository.refreshPrivacySettings()
            }
        } else if (destination == HomeSubDestination.LOCKED_CHATS) {
            viewModelScope.launch {
                val hasPass = repository.hasLockedChatsPassword()
                _uiState.update { it.copy(hasLockedChatsPassword = hasPass, isLockedChatsUnlocked = false) }
                repository.refreshConversations()
            }
        } else if (destination == HomeSubDestination.ARCHIVED_CHATS || destination == HomeSubDestination.MESSAGE_REQUESTS) {
            viewModelScope.launch {
                repository.refreshConversations()
            }
        }
    }

    fun closeHomeSubDestination() {
        _uiState.update {
            it.copy(
                homeSubDestination = HomeSubDestination.NONE,
                chatReturnSubDestination = HomeSubDestination.NONE,
                isLockedChatsUnlocked = false,
                lockedChatsError = null,
                pendingLockPeerUserId = null
            )
        }
    }

    fun selectThemePreset(presetId: String) {
        val current = _uiState.value
        _uiState.update { it.copy(themePresetId = presetId) }
        viewModelScope.launch {
            val (cleanPreset, cleanBubble) = repository.saveAppearanceOfflineFirst(
                mode = current.themeMode,
                themePresetId = presetId,
                bubbleStyleId = current.bubbleStyleId
            )
            _uiState.update { it.copy(themePresetId = cleanPreset, bubbleStyleId = cleanBubble) }
        }
    }

    fun selectBubbleStyle(bubbleId: String) {
        val current = _uiState.value
        _uiState.update { it.copy(bubbleStyleId = bubbleId) }
        viewModelScope.launch {
            val (cleanPreset, cleanBubble) = repository.saveAppearanceOfflineFirst(
                mode = current.themeMode,
                themePresetId = current.themePresetId,
                bubbleStyleId = bubbleId
            )
            _uiState.update { it.copy(themePresetId = cleanPreset, bubbleStyleId = cleanBubble) }
        }
    }

    fun updatePrivacySettings(updated: PrivacySettingsModel) {
        _uiState.update { it.copy(privacySettings = updated) }
        viewModelScope.launch {
            val saved = repository.updatePrivacyOfflineFirst(updated)
            _uiState.update { it.copy(privacySettings = saved) }
        }
    }

    fun sendOtp() {
        val snapshot = _uiState.value
        if (snapshot.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val rawInput = if (snapshot.channel == VerificationChannel.PHONE) {
                snapshot.phoneInput
            } else {
                snapshot.emailInput
            }
            when (val outcome = repository.sendOtp(snapshot.channel, snapshot.selectedCountry.dialCode, rawInput)) {
                is SendOtpOutcome.Sent -> {
                    val displayTarget = if (snapshot.channel == VerificationChannel.PHONE) {
                        "${snapshot.selectedCountry.dialCode} ${snapshot.phoneInput.trim()}"
                    } else {
                        outcome.normalizedIdentifier
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            step = AuthStep.OTP_VERIFY,
                            challengeId = outcome.challengeId,
                            maskedTarget = outcome.maskedIdentifier,
                            lastSentTargetFormatted = displayTarget,
                            otpDigits = "",
                            cooldownRemainingSeconds = outcome.cooldownSeconds,
                            lastCooldownTotalSeconds = outcome.cooldownSeconds,
                            errorMessage = null
                        )
                    }
                    startCountdown(outcome.cooldownSeconds)
                }
                is SendOtpOutcome.CooldownBlocked -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            cooldownRemainingSeconds = outcome.remainingSeconds,
                            lastCooldownTotalSeconds = maxOf(it.lastCooldownTotalSeconds, outcome.remainingSeconds),
                            errorMessage = outcome.message
                        )
                    }
                    startCountdown(outcome.remainingSeconds)
                }
                is SendOtpOutcome.Failure -> {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = outcome.message)
                    }
                }
            }
        }
    }

    fun resendOtp() {
        val snapshot = _uiState.value
        if (snapshot.isLoading || snapshot.cooldownRemainingSeconds > 0L) return
        sendOtp()
    }

    fun verifyOtp() {
        val snapshot = _uiState.value
        if (snapshot.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val outcome = repository.verifyOtp(snapshot.challengeId, snapshot.otpDigits)) {
                is VerifyOutcome.Verified -> {
                    countdownJob?.cancel()
                    startObservingProfile(outcome.session)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            step = AuthStep.AUTHENTICATED,
                            session = outcome.session,
                            otpDigits = "",
                            errorMessage = null
                        )
                    }
                }
                is VerifyOutcome.Failure -> {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = outcome.message)
                    }
                }
            }
        }
    }

    fun handleVerificationDeepLink(uriString: String) {
        if (uriString.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val outcome = repository.verifyEmailLinkUri(uriString)) {
                is VerifyOutcome.Verified -> {
                    countdownJob?.cancel()
                    startObservingProfile(outcome.session)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            step = AuthStep.AUTHENTICATED,
                            session = outcome.session,
                            errorMessage = null
                        )
                    }
                }
                is VerifyOutcome.Failure -> {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = outcome.message)
                    }
                }
            }
        }
    }

    fun continueWithGoogle(activityContext: Context) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val outcome = repository.signInWithGoogle(activityContext)) {
                is VerifyOutcome.Verified -> {
                    countdownJob?.cancel()
                    startObservingProfile(outcome.session)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            step = AuthStep.AUTHENTICATED,
                            session = outcome.session,
                            errorMessage = null
                        )
                    }
                }
                is VerifyOutcome.Failure -> {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = outcome.message)
                    }
                }
            }
        }
    }

    fun backToInput() {
        _uiState.update {
            it.copy(
                step = AuthStep.INPUT,
                otpDigits = "",
                errorMessage = null
            )
        }
    }

    fun refreshProfile() {
        if (_uiState.value.isRefreshingProfile) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingProfile = true) }
            repository.flushPendingProfileSync()
            repository.refreshOwnerProfile()
            _uiState.update { it.copy(isRefreshingProfile = false) }
        }
    }

    fun saveProfileEdit(
        displayName: String,
        username: String,
        bio: String,
        countryCode: String,
        gender: String
    ) {
        viewModelScope.launch {
            repository.updateProfileOfflineFirst(
                displayName = displayName,
                username = username,
                bio = bio,
                countryCode = countryCode,
                gender = gender
            )
        }
    }

    fun uploadCroppedAvatar(sourceBitmap: Bitmap, crop: CropViewportParams) {
        viewModelScope.launch {
            val updated = repository.updateAvatarOfflineFirst(sourceBitmap, crop)
            sourceBitmap.recycle()
            if (updated == null) {
                _uiState.update { it.copy(profileStatusMessage = "An error has occurred. Please choose a valid image.") }
            }
        }
    }

    fun addBackgroundPhoto(uri: Uri) {
        viewModelScope.launch {
            val updated = repository.addBackgroundOfflineFirst(uri)
            if (updated == null) {
                _uiState.update { it.copy(profileStatusMessage = "An error has occurred. Please choose a valid image.") }
            }
        }
    }

    fun removeBackgroundPhoto(index: Int) {
        viewModelScope.launch {
            repository.removeBackgroundOfflineFirst(index)
        }
    }

    fun clearProfileStatusMessage() {
        _uiState.update { it.copy(profileStatusMessage = null) }
    }

    fun showStatusMessage(msg: String) {
        _uiState.update { it.copy(profileStatusMessage = msg) }
    }

    fun loadContactsDirectory(reset: Boolean = true) {
        val snapshot = _uiState.value
        if (reset && snapshot.isContactsLoadingInitial) return
        if (!reset && (snapshot.isContactsLoadingMore || !snapshot.contactsHasMore)) return

        viewModelScope.launch {
            if (reset) {
                _uiState.update {
                    it.copy(
                        isContactsLoadingInitial = it.allCachedContacts.isEmpty(),
                        contactsLoadedLimit = 8
                    )
                }
            } else {
                _uiState.update { it.copy(isContactsLoadingMore = true) }
            }

            val current = _uiState.value
            val offset = if (reset) 0 else current.visibleContacts.size
            val limit = 8
            val (_, remoteHasMore) = repository.fetchContactsPage(
                tab = current.contactsTab,
                query = current.contactsSearchQuery,
                offset = offset,
                limit = limit
            )

            _uiState.update { s ->
                val nextLimit = if (reset) 8 else s.contactsLoadedLimit + 8
                val filtered = repository.filterContactsLocal(s.allCachedContacts, s.contactsTab, s.contactsSearchQuery)
                val sliced = filtered.take(nextLimit)
                s.copy(
                    contactsLoadedLimit = nextLimit,
                    visibleContacts = sliced,
                    contactsHasMore = remoteHasMore || filtered.size > sliced.size,
                    isContactsLoadingInitial = false,
                    isContactsLoadingMore = false
                )
            }
        }
    }

    fun selectContactsTab(tab: ContactsFilterTab) {
        _uiState.update { state ->
            val filtered = repository.filterContactsLocal(state.allCachedContacts, tab, state.contactsSearchQuery)
            val sliced = filtered.take(8)
            state.copy(
                contactsTab = tab,
                contactsLoadedLimit = 8,
                visibleContacts = sliced,
                contactsHasMore = filtered.size > sliced.size
            )
        }
        loadContactsDirectory(reset = true)
    }

    fun onContactsSearchChanged(query: String) {
        _uiState.update { state ->
            val filtered = repository.filterContactsLocal(state.allCachedContacts, state.contactsTab, query)
            val sliced = filtered.take(8)
            state.copy(
                contactsSearchQuery = query.take(64),
                contactsLoadedLimit = 8,
                visibleContacts = sliced,
                contactsHasMore = filtered.size > sliced.size
            )
        }
    }

    fun openContactProfile(contact: TelefamContact) {
        val ownerId = _uiState.value.session.userId
        _uiState.update { it.copy(selectedContactProfile = contact) }
        selectedContactObserveJob?.cancel()
        if (ownerId.isNotBlank()) {
            selectedContactObserveJob = viewModelScope.launch {
                repository.observeContact(ownerId, contact.userId).collect { live ->
                    if (live != null) {
                        _uiState.update { it.copy(selectedContactProfile = live) }
                    }
                }
            }
            viewModelScope.launch {
                repository.refreshPublicProfile(contact.userId)
            }
        }
    }

    fun closeContactProfile() {
        selectedContactObserveJob?.cancel()
        _uiState.update {
            it.copy(
                selectedContactProfile = null,
                contactEdgeSheetTitle = null,
                contactEdgeUsers = emptyList()
            )
        }
    }

    fun toggleFollowContact(contact: TelefamContact) {
        viewModelScope.launch {
            val outcome = repository.toggleFollowOfflineFirst(
                targetUserId = contact.userId,
                shouldFollow = !contact.isFollowing
            )
            if (outcome is ContactActionOutcome.Error) {
                _uiState.update { it.copy(profileStatusMessage = outcome.message) }
            }
        }
    }

    fun setContactNickname(targetUserId: String, nickname: String) {
        viewModelScope.launch {
            when (val res = repository.setContactNicknameOfflineFirst(targetUserId, nickname)) {
                is ContactActionOutcome.Error -> _uiState.update { it.copy(profileStatusMessage = res.message) }
                is ContactActionOutcome.Success -> Unit
            }
        }
    }

    fun blockContact(targetUserId: String) {
        viewModelScope.launch {
            repository.blockContactOfflineFirst(targetUserId)
            closeContactProfile()
        }
    }

    fun submitContactReport(targetUserId: String, reason: String, details: String) {
        viewModelScope.launch {
            repository.submitReportOfflineFirst(targetUserId, reason, details)
        }
    }

    fun openContactEdgeList(targetUserId: String, edgePath: String, title: String) {
        _uiState.update {
            it.copy(
                contactEdgeSheetTitle = title,
                contactEdgeUsers = emptyList(),
                isContactEdgeLoading = true
            )
        }
        viewModelScope.launch {
            val users = repository.fetchContactEdgeList(targetUserId, edgePath)
            _uiState.update {
                it.copy(
                    contactEdgeUsers = users,
                    isContactEdgeLoading = false
                )
            }
        }
    }

    fun closeContactEdgeList() {
        _uiState.update {
            it.copy(
                contactEdgeSheetTitle = null,
                contactEdgeUsers = emptyList(),
                isContactEdgeLoading = false
            )
        }
    }

    fun buildProfileShareLink(username: String): String =
        repository.buildProfileShareLink(username)

    fun refreshConversations() {
        if (_uiState.value.isRefreshingConversations) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingConversations = true) }
            repository.flushPendingProfileSync()
            repository.refreshConversations()
            _uiState.update { it.copy(isRefreshingConversations = false) }
        }
    }

    fun openChat(
        peer: TelefamContact,
        returnSubDestination: HomeSubDestination = HomeSubDestination.NONE
    ) {
        val ownerId = _uiState.value.session.userId
        if (ownerId.isBlank()) return
        val conv = _uiState.value.conversations.firstOrNull { it.peerUserId == peer.userId }
        _uiState.update {
            it.copy(
                activeChatPeer = peer,
                selectedContactProfile = null,
                chatReturnSubDestination = returnSubDestination,
                homeSubDestination = HomeSubDestination.NONE,
                chatInputText = "",
                replyTargetMessage = null,
                editingTargetMessage = null,
                forwardTargetMessage = null,
                activeChatMutedUntilEpochSec = conv?.mutedUntilEpochSec ?: 0L,
                activeChatDisappearingSeconds = conv?.disappearingSeconds ?: 0L,
                activeChatLastSeenLabel = conv?.lastSeenLabel ?: "last seen recently",
                activeChatPinnedMessageId = conv?.pinnedMessageId,
                activeChatPinnedMessagePreview = conv?.pinnedMessagePreview.orEmpty(),
                activeChatPeerAllowsScreenshot = conv?.peerAllowsScreenshot ?: true,
                activeChatPeerAllowsCopy = conv?.peerAllowsCopy ?: true,
                activeChatPeerAllowsForward = conv?.peerAllowsForward ?: true,
                activeChatIsArchived = conv?.isArchived ?: false,
                activeChatIsLocked = conv?.isLocked ?: false,
                activeChatRequestStatus = conv?.requestStatus ?: "ACCEPTED"
            )
        }
        chatMessagesObserveJob?.cancel()
        chatMessagesObserveJob = viewModelScope.launch {
            repository.observeMessages(ownerId, peer.userId).collect { msgs ->
                _uiState.update { it.copy(chatMessages = msgs) }
                if (msgs.any { !it.isOutgoing && it.deliveryState != "READ" }) {
                    repository.markChatRead(peer.userId, _uiState.value.privacySettings)
                }
            }
        }
        viewModelScope.launch {
            repository.openChatWithPeer(peer)
            repository.markChatRead(peer.userId, _uiState.value.privacySettings)
            val (formatted, verified) = repository.loadSafetyNumber(peer.userId)
            val greet = _uiState.value.greetingSticker ?: repository.fetchGreetingSticker()
            val pool = if (_uiState.value.reactionEmojiPool.isEmpty()) repository.loadReactionEmojiPool() else _uiState.value.reactionEmojiPool
            _uiState.update {
                it.copy(
                    activeSafetyNumberFormatted = formatted,
                    activeSafetyNumberVerified = verified,
                    greetingSticker = greet ?: it.greetingSticker,
                    reactionEmojiPool = pool
                )
            }
        }
    }

    fun openChatFromConversation(
        conv: ChatConversationUi,
        returnSubDestination: HomeSubDestination = HomeSubDestination.NONE
    ) {
        val cachedPeer = _uiState.value.allCachedContacts.firstOrNull { it.userId == conv.peerUserId }
            ?: TelefamContact(
                userId = conv.peerUserId,
                displayName = conv.displayName,
                nickname = conv.nickname,
                username = conv.username,
                avatarMediaId = conv.avatarMediaId,
                avatarLocalFile = conv.avatarLocalFile
            )
        openChat(cachedPeer, returnSubDestination)
    }

    fun closeChat() {
        chatMessagesObserveJob?.cancel()
        repository.closeActiveChat()
        _uiState.update {
            it.copy(
                activeChatPeer = null,
                homeSubDestination = it.chatReturnSubDestination,
                chatReturnSubDestination = HomeSubDestination.NONE,
                chatMessages = emptyList(),
                chatInputText = "",
                replyTargetMessage = null,
                editingTargetMessage = null,
                forwardTargetMessage = null,
                activeChatPinnedMessageId = null,
                activeChatPinnedMessagePreview = "",
                activeChatPeerAllowsScreenshot = true,
                activeChatPeerAllowsCopy = true,
                activeChatPeerAllowsForward = true,
                activeChatIsArchived = false,
                activeChatIsLocked = false,
                activeChatRequestStatus = "ACCEPTED",
                showStickerSheet = false,
                previewStickerItem = null
            )
        }
    }

    fun onChatInputChanged(value: String) {
        _uiState.update { it.copy(chatInputText = value.take(4096)) }
    }

    fun setReplyTarget(message: ChatMessageUi?) {
        _uiState.update { it.copy(replyTargetMessage = message, editingTargetMessage = null) }
    }

    fun startEditingMessage(message: ChatMessageUi) {
        if (!message.isOutgoing || message.messageType != "TEXT") return
        _uiState.update {
            it.copy(
                editingTargetMessage = message,
                replyTargetMessage = null,
                chatInputText = message.text
            )
        }
    }

    fun cancelEditingMessage() {
        _uiState.update { it.copy(editingTargetMessage = null, chatInputText = "") }
    }

    fun sendCurrentTextMessage() {
        val state = _uiState.value
        val peer = state.activeChatPeer ?: return
        val text = state.chatInputText
        if (text.isBlank()) return
        val editTarget = state.editingTargetMessage
        if (editTarget != null) {
            _uiState.update { it.copy(chatInputText = "", editingTargetMessage = null) }
            viewModelScope.launch {
                repository.editChatTextMessage(peer, editTarget, text)
            }
            return
        }
        val reply = state.replyTargetMessage
        val disSec = state.activeChatDisappearingSeconds
        _uiState.update { it.copy(chatInputText = "", replyTargetMessage = null) }
        viewModelScope.launch {
            repository.sendChatTextMessage(peer, text, reply, disSec)
        }
    }

    fun toggleMessageReaction(message: ChatMessageUi, emoji: String) {
        val peer = _uiState.value.activeChatPeer ?: return
        viewModelScope.launch {
            repository.toggleMessageReaction(peer, message, emoji)
        }
    }

    fun togglePinMessage(message: ChatMessageUi) {
        val peer = _uiState.value.activeChatPeer ?: return
        viewModelScope.launch {
            repository.togglePinChatMessage(peer, message)
        }
    }

    fun openForwardPicker(message: ChatMessageUi) {
        _uiState.update { it.copy(forwardTargetMessage = message) }
    }

    fun dismissForwardPicker() {
        _uiState.update { it.copy(forwardTargetMessage = null) }
    }

    fun forwardMessageToPeers(targets: List<TelefamContact>, successLabel: String) {
        val msg = _uiState.value.forwardTargetMessage ?: return
        _uiState.update { it.copy(forwardTargetMessage = null) }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            val sent = repository.forwardChatMessage(msg, targets)
            if (sent) {
                _uiState.update { it.copy(profileStatusMessage = successLabel) }
            }
        }
    }

    fun deleteMessageForMe(message: ChatMessageUi) {
        val peer = _uiState.value.activeChatPeer ?: return
        viewModelScope.launch {
            repository.deleteChatMessageForMe(peer.userId, message)
        }
    }

    fun deleteMessageForEveryone(message: ChatMessageUi) {
        val peer = _uiState.value.activeChatPeer ?: return
        viewModelScope.launch {
            repository.deleteChatMessageForEveryone(peer, message)
        }
    }

    fun sendGreetingSticker() {
        val state = _uiState.value
        val peer = state.activeChatPeer ?: return
        val sticker = state.greetingSticker ?: StickerAtlasItem(
            id = "telefam_greet_wave",
            type = "stickers",
            title = "Hello!",
            mediaUrl = "",
            previewUrl = "",
            emojiChar = "👋"
        )
        viewModelScope.launch {
            if (sticker.mediaUrl.isBlank()) {
                repository.sendChatTextMessage(peer, "👋 Hello!", null, state.activeChatDisappearingSeconds)
            } else {
                repository.sendChatStickerItem(peer, sticker, null, state.activeChatDisappearingSeconds)
            }
        }
    }

    fun sendStickerItem(item: StickerAtlasItem) {
        val state = _uiState.value
        val peer = state.activeChatPeer ?: return
        val reply = state.replyTargetMessage
        val disSec = state.activeChatDisappearingSeconds
        _uiState.update {
            it.copy(
                previewStickerItem = null,
                showStickerSheet = false,
                replyTargetMessage = null
            )
        }
        viewModelScope.launch {
            repository.sendChatStickerItem(peer, item, reply, disSec)
        }
    }

    fun openStickerSheet() {
        _uiState.update { it.copy(showStickerSheet = true) }
        val state = _uiState.value
        if (state.stickerCategories.isEmpty()) {
            viewModelScope.launch {
                val cats = repository.fetchStickerCategories()
                _uiState.update { it.copy(stickerCategories = cats) }
            }
        }
        if (state.stickerItems.isEmpty()) {
            loadStickers(reset = true)
        }
    }

    fun closeStickerSheet() {
        _uiState.update { it.copy(showStickerSheet = false, previewStickerItem = null) }
    }

    fun selectStickerTab(tab: StickerAtlasTab) {
        _uiState.update { it.copy(stickerTab = tab, stickerItems = emptyList(), stickerPage = 1) }
        loadStickers(reset = true)
    }

    fun onStickerQueryChanged(query: String) {
        _uiState.update { it.copy(stickerQuery = query.take(64)) }
        loadStickers(reset = true)
    }

    fun loadMoreStickers() {
        val s = _uiState.value
        if (s.isStickersLoading || s.isStickersLoadingMore || !s.stickersHasMore) return
        loadStickers(reset = false)
    }

    fun openStickerPreview(item: StickerAtlasItem) {
        _uiState.update { it.copy(previewStickerItem = item) }
    }

    fun dismissStickerPreview() {
        _uiState.update { it.copy(previewStickerItem = null) }
    }

    private fun loadStickers(reset: Boolean) {
        val snapshot = _uiState.value
        val nextPage = if (reset) 1 else snapshot.stickerPage + 1
        viewModelScope.launch {
            _uiState.update {
                if (reset) it.copy(isStickersLoading = true) else it.copy(isStickersLoadingMore = true)
            }
            val (items, hasMore) = repository.searchStickers(
                tab = snapshot.stickerTab,
                query = snapshot.stickerQuery,
                page = nextPage
            )
            _uiState.update { current ->
                val merged = if (reset) items else (current.stickerItems + items).distinctBy { "${it.type}|${it.id}" }
                current.copy(
                    stickerItems = merged,
                    stickerPage = nextPage,
                    stickersHasMore = hasMore,
                    isStickersLoading = false,
                    isStickersLoadingMore = false
                )
            }
        }
    }

    fun updateActiveChatMute(mutedUntilEpochSec: Long) {
        val peer = _uiState.value.activeChatPeer ?: return
        val dis = _uiState.value.activeChatDisappearingSeconds
        _uiState.update { it.copy(activeChatMutedUntilEpochSec = mutedUntilEpochSec) }
        viewModelScope.launch {
            repository.updateChatSettingsOfflineFirst(peer.userId, mutedUntilEpochSec, dis)
        }
    }

    fun updateActiveChatDisappearing(seconds: Long) {
        val peer = _uiState.value.activeChatPeer ?: return
        val mute = _uiState.value.activeChatMutedUntilEpochSec
        _uiState.update { it.copy(activeChatDisappearingSeconds = seconds) }
        viewModelScope.launch {
            repository.updateChatSettingsOfflineFirst(peer.userId, mute, seconds)
        }
    }

    fun refreshActiveSafetyNumber() {
        val peer = _uiState.value.activeChatPeer ?: return
        viewModelScope.launch {
            val (formatted, verified) = repository.loadSafetyNumber(peer.userId)
            _uiState.update {
                it.copy(
                    activeSafetyNumberFormatted = formatted,
                    activeSafetyNumberVerified = verified
                )
            }
        }
    }

    fun markActiveSafetyNumberVerified() {
        val peer = _uiState.value.activeChatPeer ?: return
        _uiState.update { it.copy(activeSafetyNumberVerified = true) }
        viewModelScope.launch {
            repository.markSafetyNumberVerified(peer.userId)
        }
    }

    fun blockActiveChatPeer() {
        val peer = _uiState.value.activeChatPeer ?: return
        viewModelScope.launch {
            repository.blockContactOfflineFirst(peer.userId)
            closeChat()
        }
    }

    fun respondToMessageRequest(peerUserId: String, accept: Boolean, statusToast: String? = null) {
        viewModelScope.launch {
            repository.respondToMessageRequest(peerUserId, accept)
            _uiState.update { state ->
                val closing = !accept && state.activeChatPeer?.userId == peerUserId
                state.copy(
                    activeChatPeer = if (closing) null else state.activeChatPeer,
                    homeSubDestination = if (closing) state.chatReturnSubDestination else state.homeSubDestination,
                    chatReturnSubDestination = if (closing) HomeSubDestination.NONE else state.chatReturnSubDestination,
                    activeChatRequestStatus = if (accept && state.activeChatPeer?.userId == peerUserId) "ACCEPTED" else state.activeChatRequestStatus,
                    profileStatusMessage = statusToast ?: state.profileStatusMessage
                )
            }
        }
    }

    fun setConversationArchived(peerUserId: String, archived: Boolean, statusToast: String? = null) {
        viewModelScope.launch {
            repository.setConversationArchived(peerUserId, archived)
            _uiState.update { state ->
                state.copy(
                    activeChatIsArchived = if (state.activeChatPeer?.userId == peerUserId) archived else state.activeChatIsArchived,
                    profileStatusMessage = statusToast ?: state.profileStatusMessage
                )
            }
        }
    }

    fun requestLockChat(peerUserId: String, lockedToast: String? = null) {
        viewModelScope.launch {
            val hasPass = repository.hasLockedChatsPassword()
            _uiState.update { it.copy(hasLockedChatsPassword = hasPass, lockedChatsError = null) }
            if (hasPass) {
                repository.setConversationLocked(peerUserId, true)
                _uiState.update { state ->
                    state.copy(
                        activeChatIsLocked = if (state.activeChatPeer?.userId == peerUserId) true else state.activeChatIsLocked,
                        activeChatIsArchived = if (state.activeChatPeer?.userId == peerUserId) false else state.activeChatIsArchived,
                        profileStatusMessage = lockedToast ?: state.profileStatusMessage
                    )
                }
            } else {
                _uiState.update { it.copy(pendingLockPeerUserId = peerUserId, lockedChatsError = null) }
            }
        }
    }

    fun dismissPendingLock() {
        _uiState.update { it.copy(pendingLockPeerUserId = null, lockedChatsError = null) }
    }

    fun unlockSingleChat(peerUserId: String, unlockedToast: String? = null) {
        viewModelScope.launch {
            repository.setConversationLocked(peerUserId, false)
            _uiState.update { state ->
                state.copy(
                    activeChatIsLocked = if (state.activeChatPeer?.userId == peerUserId) false else state.activeChatIsLocked,
                    profileStatusMessage = unlockedToast ?: state.profileStatusMessage
                )
            }
        }
    }

    fun createLockedChatsPassword(
        passcode: String,
        confirmPasscode: String,
        lockedToast: String? = null
    ) {
        viewModelScope.launch {
            val (ok, msg) = repository.createLockedChatsPassword(passcode, confirmPasscode)
            if (ok) {
                val pendingPeer = _uiState.value.pendingLockPeerUserId
                if (!pendingPeer.isNullOrBlank()) {
                    repository.setConversationLocked(pendingPeer, true)
                    _uiState.update { state ->
                        state.copy(
                            hasLockedChatsPassword = true,
                            lockedChatsError = null,
                            pendingLockPeerUserId = null,
                            activeChatIsLocked = if (state.activeChatPeer?.userId == pendingPeer) true else state.activeChatIsLocked,
                            activeChatIsArchived = if (state.activeChatPeer?.userId == pendingPeer) false else state.activeChatIsArchived,
                            profileStatusMessage = lockedToast ?: state.profileStatusMessage
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            hasLockedChatsPassword = true,
                            isLockedChatsUnlocked = true,
                            lockedChatsError = null
                        )
                    }
                }
            } else {
                _uiState.update { it.copy(lockedChatsError = msg.ifBlank { "An error has occurred. Please try again." }) }
            }
        }
    }

    fun unlockLockedChats(passcode: String) {
        viewModelScope.launch {
            val (ok, msg, cooldown) = repository.verifyLockedChatsPassword(passcode)
            if (ok) {
                lockedCooldownJob?.cancel()
                _uiState.update {
                    it.copy(
                        isLockedChatsUnlocked = true,
                        lockedChatsError = null,
                        lockedChatsCooldownSeconds = 0L
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        lockedChatsError = msg.ifBlank { "Incorrect passcode." },
                        lockedChatsCooldownSeconds = cooldown
                    )
                }
                if (cooldown > 0L) {
                    startLockedCooldown(cooldown)
                }
            }
        }
    }

    fun lockLockedChatsView() {
        _uiState.update { it.copy(isLockedChatsUnlocked = false, lockedChatsError = null) }
    }

    fun changeLockedChatsPassword(
        currentPasscode: String,
        newPasscode: String,
        confirmPasscode: String,
        successToast: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val (ok, msg, cooldown) = repository.changeLockedChatsPassword(
                currentPasscode,
                newPasscode,
                confirmPasscode
            )
            if (ok) {
                lockedCooldownJob?.cancel()
                _uiState.update {
                    it.copy(
                        lockedChatsError = null,
                        lockedChatsCooldownSeconds = 0L,
                        profileStatusMessage = successToast ?: it.profileStatusMessage
                    )
                }
                onSuccess()
            } else {
                _uiState.update {
                    it.copy(
                        lockedChatsError = msg.ifBlank { "An error has occurred. Please try again." },
                        lockedChatsCooldownSeconds = cooldown
                    )
                }
                if (cooldown > 0L) {
                    startLockedCooldown(cooldown)
                }
            }
        }
    }

    fun resetLockedChatsEverything(doneToast: String? = null) {
        viewModelScope.launch {
            lockedCooldownJob?.cancel()
            repository.resetLockedChatsEverything()
            val activeLocked = _uiState.value.activeChatIsLocked
            if (activeLocked) {
                chatMessagesObserveJob?.cancel()
                repository.closeActiveChat()
            }
            _uiState.update { state ->
                state.copy(
                    hasLockedChatsPassword = false,
                    isLockedChatsUnlocked = false,
                    lockedChatsError = null,
                    lockedChatsCooldownSeconds = 0L,
                    pendingLockPeerUserId = null,
                    activeChatPeer = if (activeLocked) null else state.activeChatPeer,
                    chatMessages = if (activeLocked) emptyList() else state.chatMessages,
                    activeChatIsLocked = false,
                    profileStatusMessage = doneToast ?: state.profileStatusMessage
                )
            }
        }
    }

    fun clearLockedChatsError() {
        _uiState.update { it.copy(lockedChatsError = null) }
    }

    private fun startLockedCooldown(initialSeconds: Long) {
        lockedCooldownJob?.cancel()
        if (initialSeconds <= 0L) return
        lockedCooldownJob = viewModelScope.launch {
            var remaining = initialSeconds
            while (remaining > 0L) {
                delay(1_000L)
                remaining -= 1L
                _uiState.update { it.copy(lockedChatsCooldownSeconds = remaining) }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            profileObserveJob?.cancel()
            privacyObserveJob?.cancel()
            contactsObserveJob?.cancel()
            selectedContactObserveJob?.cancel()
            conversationsObserveJob?.cancel()
            chatMessagesObserveJob?.cancel()
            lockedCooldownJob?.cancel()
            repository.signOut()
            countdownJob?.cancel()
            _uiState.update {
                TelefamAuthUiState(
                    isReady = true,
                    step = AuthStep.INPUT,
                    channel = it.channel,
                    selectedCountry = it.selectedCountry,
                    themeMode = it.themeMode,
                    themePresetId = it.themePresetId,
                    bubbleStyleId = it.bubbleStyleId
                )
            }
        }
    }

    private fun startCountdown(initialSeconds: Long) {
        countdownJob?.cancel()
        if (initialSeconds <= 0L) return
        countdownJob = viewModelScope.launch {
            var remaining = initialSeconds
            while (remaining > 0L) {
                delay(1_000L)
                remaining -= 1L
                _uiState.update { it.copy(cooldownRemainingSeconds = remaining) }
            }
        }
    }

    class Factory(private val repository: TelefamAuthRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TelefamAuthViewModel(repository) as T
        }
    }
}
