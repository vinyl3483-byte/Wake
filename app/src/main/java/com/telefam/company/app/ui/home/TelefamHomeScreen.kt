package com.telefam.company.app.ui.home

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telefam.company.app.R
import com.telefam.company.app.data.local.ContactsFilterTab
import com.telefam.company.app.data.local.OwnerProfile
import com.telefam.company.app.data.local.PrivacySettingsModel
import com.telefam.company.app.data.local.TelefamContact
import com.telefam.company.app.media.CropViewportParams
import com.telefam.company.app.ui.auth.HomeSubDestination
import com.telefam.company.app.ui.auth.HomeTab
import com.telefam.company.app.ui.contacts.TelefamContactsScreen
import com.telefam.company.app.ui.contacts.TelefamOtherProfileScreen
import com.telefam.company.app.ui.profile.TelefamOwnerAvatarCircle
import com.telefam.company.app.ui.profile.TelefamProfileScreen
import com.telefam.company.app.ui.settings.TelefamBubbleStylesScreen
import com.telefam.company.app.ui.settings.TelefamPrivacySettingsScreen
import com.telefam.company.app.ui.settings.TelefamThemePickerScreen
import com.telefam.company.app.ui.settings.TelefamThemeWallpaperCanvas
import com.telefam.company.app.ui.theme.InterFamily
import com.telefam.company.app.ui.theme.PlusJakartaSansFamily
import com.telefam.company.app.ui.theme.TelefamCrimson
import com.telefam.company.app.ui.theme.TelefamCrimsonBright
import com.telefam.company.app.ui.theme.TelefamDarkBg
import com.telefam.company.app.ui.theme.TelefamDarkBottomNav
import com.telefam.company.app.ui.theme.TelefamDarkEmptyCircle
import com.telefam.company.app.ui.theme.TelefamDarkPill
import com.telefam.company.app.ui.theme.TelefamDarkPillBorder
import com.telefam.company.app.ui.theme.TelefamDarkSurface
import com.telefam.company.app.ui.theme.TelefamDarkTextPrimary
import com.telefam.company.app.ui.theme.TelefamDarkTextSecondary
import com.telefam.company.app.ui.theme.TelefamDividerGray
import com.telefam.company.app.ui.theme.TelefamHeaderRed
import com.telefam.company.app.ui.theme.TelefamInkDark
import com.telefam.company.app.ui.theme.TelefamLightEmptyCircle
import com.telefam.company.app.ui.theme.TelefamSlateText
import com.telefam.company.app.ui.theme.TelefamWhite
import com.telefam.company.app.ui.theme.ThemeMode
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import com.telefam.company.app.chat.ChatConversationUi
import com.telefam.company.app.chat.ChatMessageUi
import com.telefam.company.app.stickers.StickerAtlasItem
import com.telefam.company.app.stickers.StickerAtlasTab
import com.telefam.company.app.stickers.StickerCategoryChip
import com.telefam.company.app.ui.chat.TelefamChatScreen
import com.telefam.company.app.ui.contacts.TelefamContactAvatarCircle
import com.telefam.company.app.ui.settings.findBubblePreset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun TelefamHomeScreen(
    activeTab: HomeTab,
    themeMode: ThemeMode,
    themePresetId: String,
    bubbleStyleId: String,
    privacySettings: PrivacySettingsModel,
    homeSubDestination: HomeSubDestination,
    ownerProfile: OwnerProfile?,
    isRefreshingProfile: Boolean,
    profileStatusMessage: String?,
    contacts: List<TelefamContact>,
    contactsTab: ContactsFilterTab,
    contactsSearchQuery: String,
    isContactsLoadingInitial: Boolean,
    isContactsLoadingMore: Boolean,
    contactsHasMore: Boolean,
    selectedContactProfile: TelefamContact?,
    contactEdgeSheetTitle: String?,
    contactEdgeUsers: List<TelefamContact>,
    isContactEdgeLoading: Boolean,
    onSelectTab: (HomeTab) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onOpenHomeSubDestination: (HomeSubDestination) -> Unit,
    onCloseHomeSubDestination: () -> Unit,
    onSelectThemePreset: (String) -> Unit,
    onSelectBubbleStyle: (String) -> Unit,
    onUpdatePrivacySettings: (PrivacySettingsModel) -> Unit,
    onRefreshProfile: () -> Unit,
    onSaveProfileEdit: (displayName: String, username: String, bio: String, countryCode: String, gender: String) -> Unit,
    onUploadAvatar: (Bitmap, CropViewportParams) -> Unit,
    onAddBackgroundUri: (Uri) -> Unit,
    onRemoveBackgroundAt: (Int) -> Unit,
    onClearProfileStatus: () -> Unit,
    onShowStatusMessage: (String) -> Unit,
    onContactsSearchChanged: (String) -> Unit,
    onSelectContactsTab: (ContactsFilterTab) -> Unit,
    onLoadMoreContacts: () -> Unit,
    onOpenContactProfile: (TelefamContact) -> Unit,
    onCloseContactProfile: () -> Unit,
    onToggleFollowContact: (TelefamContact) -> Unit,
    onSetContactNickname: (String, String) -> Unit,
    onBlockContact: (String) -> Unit,
    onSubmitContactReport: (String, String, String) -> Unit,
    onOpenContactEdgeList: (String, String, String) -> Unit,
    onCloseContactEdgeList: () -> Unit,
    onBuildProfileShareLink: (String) -> String,
    conversations: List<ChatConversationUi> = emptyList(),
    isRefreshingConversations: Boolean = false,
    activeChatPeer: TelefamContact? = null,
    chatMessages: List<ChatMessageUi> = emptyList(),
    chatInputText: String = "",
    replyTargetMessage: ChatMessageUi? = null,
    editingTargetMessage: ChatMessageUi? = null,
    forwardTargetMessage: ChatMessageUi? = null,
    greetingSticker: StickerAtlasItem? = null,
    activeChatMutedUntilEpochSec: Long = 0L,
    activeChatDisappearingSeconds: Long = 0L,
    activeChatLastSeenLabel: String = "last seen recently",
    activeChatPinnedMessageId: String? = null,
    activeChatPinnedMessagePreview: String = "",
    activeChatPeerAllowsCopy: Boolean = true,
    activeChatPeerAllowsForward: Boolean = true,
    activeChatIsArchived: Boolean = false,
    activeChatIsLocked: Boolean = false,
    activeChatRequestStatus: String = "ACCEPTED",
    reactionEmojiPool: List<String> = emptyList(),
    activeSafetyNumberFormatted: String = "",
    activeSafetyNumberVerified: Boolean = false,
    showStickerSheet: Boolean = false,
    stickerTab: StickerAtlasTab = StickerAtlasTab.STICKERS,
    stickerQuery: String = "",
    stickerCategories: List<StickerCategoryChip> = emptyList(),
    stickerItems: List<StickerAtlasItem> = emptyList(),
    isStickersLoading: Boolean = false,
    isStickersLoadingMore: Boolean = false,
    stickersHasMore: Boolean = false,
    previewStickerItem: StickerAtlasItem? = null,
    hasLockedChatsPassword: Boolean = false,
    isLockedChatsUnlocked: Boolean = false,
    lockedChatsError: String? = null,
    lockedChatsCooldownSeconds: Long = 0L,
    pendingLockPeerUserId: String? = null,
    onRefreshConversations: () -> Unit = {},
    onOpenChat: (TelefamContact) -> Unit = {},
    onOpenConversation: (ChatConversationUi) -> Unit = {},
    onOpenConversationFromFolder: (ChatConversationUi, HomeSubDestination) -> Unit = { c, _ -> onOpenConversation(c) },
    onCloseChat: () -> Unit = {},
    onChatInputChanged: (String) -> Unit = {},
    onSetReplyTarget: (ChatMessageUi?) -> Unit = {},
    onStartEditingMessage: (ChatMessageUi) -> Unit = {},
    onCancelEditingMessage: () -> Unit = {},
    onToggleMessageReaction: (ChatMessageUi, String) -> Unit = { _, _ -> },
    onTogglePinMessage: (ChatMessageUi) -> Unit = {},
    onOpenForwardPicker: (ChatMessageUi) -> Unit = {},
    onDismissForwardPicker: () -> Unit = {},
    onForwardMessageToPeers: (List<TelefamContact>, String) -> Unit = { _, _ -> },
    onDeleteMessageForMe: (ChatMessageUi) -> Unit = {},
    onDeleteMessageForEveryone: (ChatMessageUi) -> Unit = {},
    onSendChatText: () -> Unit = {},
    onSendGreeting: () -> Unit = {},
    onOpenStickerSheet: () -> Unit = {},
    onCloseStickerSheet: () -> Unit = {},
    onSelectStickerTab: (StickerAtlasTab) -> Unit = {},
    onStickerQueryChanged: (String) -> Unit = {},
    onLoadMoreStickers: () -> Unit = {},
    onPreviewSticker: (StickerAtlasItem) -> Unit = {},
    onDismissStickerPreview: () -> Unit = {},
    onSendStickerConfirmed: (StickerAtlasItem) -> Unit = {},
    onSelectChatMuteUntil: (Long) -> Unit = {},
    onSelectChatDisappearing: (Long) -> Unit = {},
    onRefreshSafetyNumber: () -> Unit = {},
    onMarkSafetyNumberVerified: () -> Unit = {},
    onBlockChatPeer: () -> Unit = {},
    onRespondMessageRequest: (String, Boolean) -> Unit = { _, _ -> },
    onSetConversationArchived: (String, Boolean) -> Unit = { _, _ -> },
    onRequestLockChat: (String) -> Unit = {},
    onUnlockSingleChat: (String) -> Unit = {},
    onCreateLockedChatsPassword: (String, String) -> Unit = { _, _ -> },
    onUnlockLockedChats: (String) -> Unit = {},
    onLockLockedChatsView: () -> Unit = {},
    onChangeLockedChatsPassword: (String, String, String, () -> Unit) -> Unit = { _, _, _, _ -> },
    onResetLockedChatsEverything: () -> Unit = {},
    onClearLockedChatsError: () -> Unit = {},
    onDismissPendingLock: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val comingSoonLabel = stringResource(R.string.coming_soon)

    val mainConversations = remember(conversations) {
        conversations.filter { !it.isArchived && !it.isLocked && it.requestStatus == "ACCEPTED" }
    }
    val archivedConversations = remember(conversations) {
        conversations.filter { it.isArchived && !it.isLocked && it.requestStatus == "ACCEPTED" }
    }
    val requestConversations = remember(conversations) {
        conversations.filter { it.requestStatus == "PENDING" }
    }
    val lockedConversations = remember(conversations) {
        conversations.filter { it.isLocked && it.requestStatus == "ACCEPTED" }
    }

    var selectedMainConvForMenu by remember { mutableStateOf<ChatConversationUi?>(null) }

    LaunchedEffect(profileStatusMessage) {
        if (!profileStatusMessage.isNullOrBlank()) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(profileStatusMessage)
            onClearProfileStatus()
        }
    }

    val triggerComingSoon: () -> Unit = {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(comingSoonLabel)
        }
    }

    val bodyBg = if (isDark) TelefamDarkBg else TelefamWhite
    val navBg = if (isDark) TelefamDarkBottomNav else TelefamWhite
    val showOtherProfile = selectedContactProfile != null
    val showSubDestination = homeSubDestination != HomeSubDestination.NONE
    val showActiveChat = activeChatPeer != null
    val hideChrome = showOtherProfile || showSubDestination || showActiveChat
    val rootBg = if (activeTab == HomeTab.PROFILE || hideChrome) bodyBg else TelefamHeaderRed
    val ownerUserId = ownerProfile?.userId.orEmpty()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(rootBg)
    ) {
        val isWatch = maxWidth < 300.dp || maxHeight < 340.dp
        val useRail = maxWidth >= 600.dp && !isWatch

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = rootBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            },
            bottomBar = {
                if (!useRail && !hideChrome) {
                    TelefamHomeBottomBar(
                        activeTab = activeTab,
                        ownerProfile = ownerProfile,
                        isDark = isDark,
                        isWatch = isWatch,
                        navBg = navBg,
                        onSelectTab = onSelectTab
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                if (!hideChrome && activeTab != HomeTab.PROFILE && activeTab != HomeTab.CONTACTS) {
                    TelefamHomeTopBar(
                        isDark = isDark,
                        isWatch = isWatch,
                        pendingRequestCount = requestConversations.size,
                        onSearchClick = triggerComingSoon,
                        onThemeToggleClick = { onToggleTheme(isDark) },
                        onNotificationsClick = triggerComingSoon,
                        onOpenPrivacy = { onOpenHomeSubDestination(HomeSubDestination.PRIVACY_SETTINGS) },
                        onOpenThemes = { onOpenHomeSubDestination(HomeSubDestination.THEME_PICKER) },
                        onOpenBubbles = { onOpenHomeSubDestination(HomeSubDestination.BUBBLE_STYLES) },
                        onOpenArchived = { onOpenHomeSubDestination(HomeSubDestination.ARCHIVED_CHATS) },
                        onOpenMessageRequests = { onOpenHomeSubDestination(HomeSubDestination.MESSAGE_REQUESTS) },
                        onOpenLockedChats = { onOpenHomeSubDestination(HomeSubDestination.LOCKED_CHATS) }
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (useRail && !hideChrome) {
                        TelefamHomeNavigationRail(
                            activeTab = activeTab,
                            ownerProfile = ownerProfile,
                            isDark = isDark,
                            navBg = navBg,
                            onSelectTab = onSelectTab
                        )
                    }

                    when (homeSubDestination) {
                        HomeSubDestination.PRIVACY_SETTINGS -> {
                            TelefamPrivacySettingsScreen(
                                settings = privacySettings,
                                isDark = isDark,
                                isWatch = isWatch,
                                onUpdateSettings = onUpdatePrivacySettings,
                                onBack = onCloseHomeSubDestination,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        HomeSubDestination.THEME_PICKER -> {
                            TelefamThemePickerScreen(
                                selectedThemeId = themePresetId,
                                selectedBubbleId = bubbleStyleId,
                                privacySettings = privacySettings,
                                isDark = isDark,
                                isWatch = isWatch,
                                onSelectTheme = onSelectThemePreset,
                                onToggleDarkLight = onToggleTheme,
                                onBack = onCloseHomeSubDestination,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        HomeSubDestination.BUBBLE_STYLES -> {
                            TelefamBubbleStylesScreen(
                                selectedBubbleId = bubbleStyleId,
                                selectedThemeId = themePresetId,
                                privacySettings = privacySettings,
                                isDark = isDark,
                                isWatch = isWatch,
                                onSelectBubble = onSelectBubbleStyle,
                                onBack = onCloseHomeSubDestination,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        HomeSubDestination.MESSAGE_REQUESTS -> {
                            TelefamMessageRequestsScreen(
                                ownerUserId = ownerUserId,
                                requests = requestConversations,
                                isDark = isDark,
                                isWatch = isWatch,
                                onOpenRequestChat = { conv ->
                                    onOpenConversationFromFolder(conv, HomeSubDestination.MESSAGE_REQUESTS)
                                },
                                onAcceptRequest = { peerId -> onRespondMessageRequest(peerId, true) },
                                onDeclineRequest = { peerId -> onRespondMessageRequest(peerId, false) },
                                onBack = onCloseHomeSubDestination,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        HomeSubDestination.ARCHIVED_CHATS -> {
                            TelefamArchivedChatsScreen(
                                ownerUserId = ownerUserId,
                                archivedConversations = archivedConversations,
                                isDark = isDark,
                                isWatch = isWatch,
                                onOpenConversation = { conv ->
                                    onOpenConversationFromFolder(conv, HomeSubDestination.ARCHIVED_CHATS)
                                },
                                onUnarchive = { peerId -> onSetConversationArchived(peerId, false) },
                                onBack = onCloseHomeSubDestination,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        HomeSubDestination.LOCKED_CHATS -> {
                            TelefamLockedChatsScreen(
                                ownerUserId = ownerUserId,
                                lockedConversations = lockedConversations,
                                hasPassword = hasLockedChatsPassword,
                                isUnlocked = isLockedChatsUnlocked,
                                errorMessage = lockedChatsError,
                                cooldownSeconds = lockedChatsCooldownSeconds,
                                isDark = isDark,
                                isWatch = isWatch,
                                onCreatePassword = onCreateLockedChatsPassword,
                                onUnlock = onUnlockLockedChats,
                                onLockView = onLockLockedChatsView,
                                onChangePassword = onChangeLockedChatsPassword,
                                onResetEverything = onResetLockedChatsEverything,
                                onOpenConversation = { conv ->
                                    onOpenConversationFromFolder(conv, HomeSubDestination.LOCKED_CHATS)
                                },
                                onUnlockChat = onUnlockSingleChat,
                                onClearError = onClearLockedChatsError,
                                onBack = onCloseHomeSubDestination,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        HomeSubDestination.NONE -> {
                            if (activeChatPeer != null) {
                                val forwardCandidates = remember(contacts, conversations) {
                                    (contacts + conversations.map { c ->
                                        TelefamContact(
                                            userId = c.peerUserId,
                                            displayName = c.displayName,
                                            nickname = c.nickname,
                                            username = c.username,
                                            avatarMediaId = c.avatarMediaId,
                                            avatarLocalFile = c.avatarLocalFile
                                        )
                                    }).distinctBy { it.userId }
                                }
                                TelefamChatScreen(
                                    ownerUserId = ownerUserId,
                                    peer = activeChatPeer,
                                    messages = chatMessages,
                                    inputText = chatInputText,
                                    replyTarget = replyTargetMessage,
                                    editingTarget = editingTargetMessage,
                                    forwardTarget = forwardTargetMessage,
                                    forwardCandidates = forwardCandidates,
                                    greetingSticker = greetingSticker,
                                    mutedUntilEpochSec = activeChatMutedUntilEpochSec,
                                    disappearingSeconds = activeChatDisappearingSeconds,
                                    lastSeenLabel = activeChatLastSeenLabel,
                                    pinnedMessageId = activeChatPinnedMessageId,
                                    pinnedMessagePreview = activeChatPinnedMessagePreview,
                                    peerAllowsCopy = activeChatPeerAllowsCopy,
                                    peerAllowsForward = activeChatPeerAllowsForward,
                                    isArchivedChat = activeChatIsArchived,
                                    isLockedChat = activeChatIsLocked,
                                    requestStatus = activeChatRequestStatus,
                                    reactionEmojiPool = reactionEmojiPool,
                                    safetyNumberFormatted = activeSafetyNumberFormatted,
                                    safetyNumberVerified = activeSafetyNumberVerified,
                                    showStickerSheet = showStickerSheet,
                                    stickerTab = stickerTab,
                                    stickerQuery = stickerQuery,
                                    stickerCategories = stickerCategories,
                                    stickerItems = stickerItems,
                                    isStickersLoading = isStickersLoading,
                                    isStickersLoadingMore = isStickersLoadingMore,
                                    stickersHasMore = stickersHasMore,
                                    previewStickerItem = previewStickerItem,
                                    themePresetId = themePresetId,
                                    bubbleStyleId = bubbleStyleId,
                                    privacySettings = privacySettings,
                                    isDark = isDark,
                                    onBack = onCloseChat,
                                    onInputChanged = onChatInputChanged,
                                    onSetReplyTarget = onSetReplyTarget,
                                    onStartEditing = onStartEditingMessage,
                                    onCancelEditing = onCancelEditingMessage,
                                    onToggleReaction = onToggleMessageReaction,
                                    onTogglePin = onTogglePinMessage,
                                    onOpenForwardPicker = onOpenForwardPicker,
                                    onDismissForwardPicker = onDismissForwardPicker,
                                    onForwardConfirmed = onForwardMessageToPeers,
                                    onDeleteForMe = onDeleteMessageForMe,
                                    onDeleteForEveryone = onDeleteMessageForEveryone,
                                    onSendText = onSendChatText,
                                    onSendGreeting = onSendGreeting,
                                    onOpenStickerSheet = onOpenStickerSheet,
                                    onCloseStickerSheet = onCloseStickerSheet,
                                    onSelectStickerTab = onSelectStickerTab,
                                    onStickerQueryChanged = onStickerQueryChanged,
                                    onLoadMoreStickers = onLoadMoreStickers,
                                    onPreviewSticker = onPreviewSticker,
                                    onDismissStickerPreview = onDismissStickerPreview,
                                    onSendStickerConfirmed = onSendStickerConfirmed,
                                    onSelectMuteUntil = onSelectChatMuteUntil,
                                    onSelectDisappearingSeconds = onSelectChatDisappearing,
                                    onRefreshSafetyNumber = onRefreshSafetyNumber,
                                    onMarkSafetyNumberVerified = onMarkSafetyNumberVerified,
                                    onToggleArchiveChat = { archived ->
                                        onSetConversationArchived(activeChatPeer.userId, archived)
                                    },
                                    onRequestLockChat = {
                                        onRequestLockChat(activeChatPeer.userId)
                                    },
                                    onUnlockChat = {
                                        onUnlockSingleChat(activeChatPeer.userId)
                                    },
                                    onAcceptMessageRequest = {
                                        onRespondMessageRequest(activeChatPeer.userId, true)
                                    },
                                    onDeclineMessageRequest = {
                                        onRespondMessageRequest(activeChatPeer.userId, false)
                                    },
                                    onBlockPeer = onBlockChatPeer,
                                    onReportPeer = { reason, details ->
                                        onSubmitContactReport(activeChatPeer.userId, reason, details)
                                    },
                                    onShowStatusMessage = onShowStatusMessage,
                                    onComingSoon = triggerComingSoon,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            } else if (selectedContactProfile != null) {
                                TelefamOtherProfileScreen(
                                    ownerUserId = ownerUserId,
                                    contact = selectedContactProfile,
                                    isDark = isDark,
                                    isWatch = isWatch,
                                    edgeSheetTitle = contactEdgeSheetTitle,
                                    edgeSheetUsers = contactEdgeUsers,
                                    isEdgeSheetLoading = isContactEdgeLoading,
                                    onBack = onCloseContactProfile,
                                    onToggleFollow = onToggleFollowContact,
                                    onSetNickname = onSetContactNickname,
                                    onBlockUser = onBlockContact,
                                    onSubmitReport = onSubmitContactReport,
                                    onOpenEdgeList = onOpenContactEdgeList,
                                    onCloseEdgeList = onCloseContactEdgeList,
                                    onSelectEdgeContact = onOpenContactProfile,
                                    onBuildProfileLink = onBuildProfileShareLink,
                                    onShowMessage = onShowStatusMessage,
                                    onOpenChat = onOpenChat,
                                    onComingSoon = triggerComingSoon,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            } else if (activeTab == HomeTab.PROFILE) {
                                TelefamProfileScreen(
                                    profile = ownerProfile,
                                    isDark = isDark,
                                    isWatch = isWatch,
                                    isRefreshing = isRefreshingProfile,
                                    onRefresh = onRefreshProfile,
                                    onSaveEdit = onSaveProfileEdit,
                                    onUploadAvatar = onUploadAvatar,
                                    onAddBackgroundUri = onAddBackgroundUri,
                                    onRemoveBackgroundAt = onRemoveBackgroundAt,
                                    onComingSoon = triggerComingSoon,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            } else if (activeTab == HomeTab.CONTACTS) {
                                TelefamContactsScreen(
                                    ownerUserId = ownerUserId,
                                    contacts = contacts,
                                    activeTab = contactsTab,
                                    searchQuery = contactsSearchQuery,
                                    isLoadingInitial = isContactsLoadingInitial,
                                    isLoadingMore = isContactsLoadingMore,
                                    hasMore = contactsHasMore,
                                    isDark = isDark,
                                    isWatch = isWatch,
                                    onSearchChanged = onContactsSearchChanged,
                                    onToggleTheme = onToggleTheme,
                                    onSelectFilterTab = onSelectContactsTab,
                                    onContactClick = onOpenContactProfile,
                                    onToggleFollow = onToggleFollowContact,
                                    onLoadMore = onLoadMoreContacts,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            } else {
                                // Rounded sheet body matching second screenshot
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    shape = RoundedCornerShape(
                                        topStart = if (isWatch) 18.dp else 26.dp,
                                        topEnd = if (isWatch) 18.dp else 26.dp
                                    ),
                                    color = bodyBg
                                ) {
                                    TelefamHomeBodyContent(
                                        activeTab = activeTab,
                                        ownerUserId = ownerUserId,
                                        bubbleStyleId = bubbleStyleId,
                                        conversations = mainConversations,
                                        isRefreshingConversations = isRefreshingConversations,
                                        privacySettings = privacySettings,
                                        isDark = isDark,
                                        isWatch = isWatch,
                                        onRefreshConversations = onRefreshConversations,
                                        onOpenConversation = onOpenConversation,
                                        onLongPressConversation = { selectedMainConvForMenu = it },
                                        onStartChatClick = { onSelectTab(HomeTab.CONTACTS) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedMainConvForMenu != null) {
            val conv = selectedMainConvForMenu!!
            val dialogText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
            AlertDialog(
                onDismissRequest = { selectedMainConvForMenu = null },
                containerColor = if (isDark) TelefamDarkSurface else TelefamWhite,
                title = {
                    Text(
                        text = conv.effectiveName,
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Bold,
                        color = dialogText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedMainConvForMenu = null
                                    onSetConversationArchived(conv.peerUserId, true)
                                }
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                                .testTag("conv_option_archive_${conv.peerUserId}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.Archive, null, tint = TelefamCrimson)
                            Text(
                                text = stringResource(R.string.archived_archive_action),
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Medium,
                                color = dialogText
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedMainConvForMenu = null
                                    onRequestLockChat(conv.peerUserId)
                                }
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                                .testTag("conv_option_lock_${conv.peerUserId}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, null, tint = TelefamCrimson)
                            Text(
                                text = stringResource(R.string.locked_lock_chat_action),
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Medium,
                                color = dialogText
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { selectedMainConvForMenu = null }) {
                        Text(stringResource(R.string.profile_cancel), color = TelefamCrimson)
                    }
                }
            )
        }

        if (pendingLockPeerUserId != null) {
            CreatePasscodeToLockDialog(
                errorMessage = lockedChatsError,
                isDark = isDark,
                onClearError = onClearLockedChatsError,
                onConfirm = onCreateLockedChatsPassword,
                onDismiss = onDismissPendingLock
            )
        }
    }
}

@Composable
private fun TelefamHomeTopBar(
    isDark: Boolean,
    isWatch: Boolean,
    pendingRequestCount: Int,
    onSearchClick: () -> Unit,
    onThemeToggleClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenBubbles: () -> Unit,
    onOpenArchived: () -> Unit,
    onOpenMessageRequests: () -> Unit,
    onOpenLockedChats: () -> Unit
) {
    var moreExpanded by remember { mutableStateOf(false) }
    val pillBg = if (isDark) TelefamDarkPill else TelefamWhite
    val pillBorder = if (isDark) TelefamDarkPillBorder else TelefamDividerGray
    val pillTextColor = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val searchPlaceholderColor = if (isDark) TelefamDarkTextSecondary else TelefamSlateText

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(TelefamHeaderRed)
            .statusBarsPadding()
            .padding(
                horizontal = if (isWatch) 8.dp else 12.dp,
                vertical = if (isWatch) 6.dp else 10.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isWatch) 4.dp else 8.dp)
    ) {
        if (isWatch) {
            IconButton(
                onClick = onSearchClick,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(pillBg)
                    .testTag("home_search_bar")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    tint = searchPlaceholderColor
                )
            }
            Spacer(modifier = Modifier.weight(1f))
        } else {
            // Search pill matching second screenshot
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(pillBg)
                    .border(1.dp, pillBorder, RoundedCornerShape(22.dp))
                    .clickable(role = Role.Button, onClick = onSearchClick)
                    .padding(horizontal = 14.dp)
                    .testTag("home_search_bar"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    tint = searchPlaceholderColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.home_search_hint),
                    style = TextStyle(
                        fontFamily = InterFamily,
                        fontSize = 14.sp,
                        color = searchPlaceholderColor
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Theme pill toggle ("Dark" / "Light")
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(pillBg)
                .border(1.dp, pillBorder, RoundedCornerShape(18.dp))
                .clickable(role = Role.Switch, onClick = onThemeToggleClick)
                .padding(horizontal = if (isWatch) 10.dp else 12.dp)
                .testTag("home_theme_toggle"),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (isDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                    contentDescription = stringResource(R.string.cd_toggle_theme),
                    tint = TelefamCrimson,
                    modifier = Modifier.size(16.dp)
                )
                if (!isWatch) {
                    Text(
                        text = stringResource(if (isDark) R.string.theme_dark else R.string.theme_light),
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = pillTextColor
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        // Notifications bell
        IconButton(
            onClick = onNotificationsClick,
            modifier = Modifier
                .size(if (isWatch) 48.dp else 44.dp)
                .testTag("home_notifications_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Notifications,
                contentDescription = stringResource(R.string.cd_notifications),
                tint = TelefamWhite,
                modifier = Modifier.size(23.dp)
            )
        }

        // 3-dots menu with red badge indicator when pending message requests exist
        Box {
            IconButton(
                onClick = { moreExpanded = true },
                modifier = Modifier
                    .size(if (isWatch) 48.dp else 40.dp)
                    .testTag("home_more_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = TelefamWhite,
                        modifier = Modifier.size(23.dp)
                    )
                    if (pendingRequestCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(Color(0xFFFF1744))
                                .border(1.5.dp, TelefamWhite, CircleShape)
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                .testTag("home_more_requests_badge"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (pendingRequestCount > 99) "99+" else pendingRequestCount.toString(),
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    color = TelefamWhite
                                )
                            )
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = moreExpanded,
                onDismissRequest = { moreExpanded = false },
                containerColor = pillBg
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_privacy_settings), color = pillTextColor) },
                    leadingIcon = { Icon(Icons.Rounded.Security, contentDescription = null, tint = TelefamCrimson) },
                    onClick = {
                        moreExpanded = false
                        onOpenPrivacy()
                    },
                    modifier = Modifier.testTag("menu_item_privacy")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_themes), color = pillTextColor) },
                    leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null, tint = TelefamCrimson) },
                    onClick = {
                        moreExpanded = false
                        onOpenThemes()
                    },
                    modifier = Modifier.testTag("menu_item_themes")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_chat_bubbles), color = pillTextColor) },
                    leadingIcon = { Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, tint = TelefamCrimson) },
                    onClick = {
                        moreExpanded = false
                        onOpenBubbles()
                    },
                    modifier = Modifier.testTag("menu_item_bubbles")
                )
                HorizontalDivider(color = pillBorder)
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_archived_chats), color = pillTextColor) },
                    leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = null, tint = TelefamCrimson) },
                    onClick = {
                        moreExpanded = false
                        onOpenArchived()
                    },
                    modifier = Modifier.testTag("menu_item_archived")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_message_requests), color = pillTextColor) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.MarkChatUnread,
                            contentDescription = null,
                            tint = Color(0xFFE50914)
                        )
                    },
                    trailingIcon = {
                        if (pendingRequestCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFFE50914))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                    .testTag("menu_requests_count_badge"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (pendingRequestCount > 99) "99+" else pendingRequestCount.toString(),
                                    style = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = TelefamWhite
                                    )
                                )
                            }
                        }
                    },
                    onClick = {
                        moreExpanded = false
                        onOpenMessageRequests()
                    },
                    modifier = Modifier.testTag("menu_item_requests")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_locked_chats), color = pillTextColor) },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = TelefamCrimson) },
                    onClick = {
                        moreExpanded = false
                        onOpenLockedChats()
                    },
                    modifier = Modifier.testTag("menu_item_locked")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun TelefamHomeBodyContent(
    activeTab: HomeTab,
    ownerUserId: String,
    bubbleStyleId: String,
    conversations: List<ChatConversationUi>,
    isRefreshingConversations: Boolean,
    privacySettings: PrivacySettingsModel,
    isDark: Boolean,
    isWatch: Boolean,
    onRefreshConversations: () -> Unit,
    onOpenConversation: (ChatConversationUi) -> Unit,
    onLongPressConversation: (ChatConversationUi) -> Unit,
    onStartChatClick: () -> Unit
) {
    val primaryTextColor = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryTextColor = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
    val circleBg = if (isDark) TelefamDarkEmptyCircle else TelefamLightEmptyCircle
    val dividerCol = if (isDark) TelefamDarkPillBorder else TelefamDividerGray.copy(alpha = 0.65f)
    val bubblePreset = remember(bubbleStyleId) { findBubblePreset(bubbleStyleId) }
    val actionAccent = bubblePreset.outgoingStart

    when (activeTab) {
        HomeTab.CHATS -> {
            // Conversation list has NO wallpaper background per user spec, with pull-to-refresh and smooth item animations
            if (conversations.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = if (isWatch) 12.dp else 28.dp, vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 340.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isWatch) 52.dp else 72.dp)
                                .clip(CircleShape)
                                .background(circleBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Forum,
                                contentDescription = null,
                                tint = TelefamHeaderRed,
                                modifier = Modifier.size(if (isWatch) 26.dp else 32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(if (isWatch) 12.dp else 20.dp))
                        Text(
                            text = stringResource(R.string.home_empty_title),
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (isWatch) 16.sp else 20.sp,
                                color = primaryTextColor
                            ),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.home_empty_subtitle),
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = if (isWatch) 12.sp else 14.sp,
                                lineHeight = if (isWatch) 16.sp else 20.sp,
                                color = secondaryTextColor
                            ),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(if (isWatch) 16.dp else 24.dp))
                        Surface(
                            onClick = onStartChatClick,
                            shape = RoundedCornerShape(24.dp),
                            color = actionAccent,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("home_start_chat_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddComment,
                                    contentDescription = null,
                                    tint = TelefamWhite,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.home_start_chat),
                                    style = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        color = TelefamWhite
                                    )
                                )
                            }
                        }
                    }
                }
            } else {
                PullToRefreshBox(
                    isRefreshing = isRefreshingConversations,
                    onRefresh = onRefreshConversations,
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            horizontal = if (isWatch) 8.dp else 14.dp,
                            vertical = 10.dp
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_conversations_list")
                    ) {
                        items(conversations, key = { it.peerUserId }) { conv ->
                            val contactStub = TelefamContact(
                                userId = conv.peerUserId,
                                displayName = conv.displayName,
                                nickname = conv.nickname,
                                username = conv.username,
                                avatarMediaId = conv.avatarMediaId,
                                avatarLocalFile = conv.avatarLocalFile
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem()
                                    .clip(RoundedCornerShape(16.dp))
                                    .combinedClickable(
                                        role = Role.Button,
                                        onClick = { onOpenConversation(conv) },
                                        onLongClick = { onLongPressConversation(conv) }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 10.dp)
                                    .testTag("conversation_row_${conv.peerUserId}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TelefamContactAvatarCircle(
                                    ownerUserId = ownerUserId,
                                    contact = contactStub,
                                    size = if (isWatch) 40.dp else 52.dp,
                                    borderWidth = 0.dp,
                                    borderColor = Color.Transparent,
                                    fontSizeSp = if (isWatch) 14f else 18f
                                )
                                Spacer(modifier = Modifier.width(if (isWatch) 8.dp else 12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = conv.effectiveName,
                                                style = TextStyle(
                                                    fontFamily = PlusJakartaSansFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = if (isWatch) 13.5.sp else 15.5.sp,
                                                    color = primaryTextColor
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (conv.isMuted) {
                                                Icon(
                                                    imageVector = Icons.Rounded.NotificationsOff,
                                                    contentDescription = null,
                                                    tint = secondaryTextColor,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = formatConversationListTime(conv.lastMessageEpochSec),
                                            style = TextStyle(
                                                fontFamily = InterFamily,
                                                fontSize = 11.5.sp,
                                                color = if (conv.unreadCount > 0) actionAccent else secondaryTextColor
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (conv.lastMessageOutgoing) {
                                            val icon = when {
                                                conv.lastMessageState == "PENDING_OFFLINE" -> Icons.Rounded.Schedule
                                                conv.lastMessageState == "READ" -> Icons.Rounded.DoneAll
                                                conv.lastMessageState == "DELIVERED" && privacySettings.deliveryStatus -> Icons.Rounded.DoneAll
                                                else -> Icons.Rounded.Done
                                            }
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = if (conv.lastMessageState == "READ") actionAccent else secondaryTextColor,
                                                modifier = Modifier
                                                    .size(15.dp)
                                                    .padding(end = 4.dp)
                                            )
                                        }
                                        Text(
                                            text = conv.lastPreview.ifBlank { conv.username },
                                            style = TextStyle(
                                                fontFamily = InterFamily,
                                                fontSize = if (isWatch) 12.sp else 13.5.sp,
                                                color = secondaryTextColor
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (conv.unreadCount > 0) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(actionAccent)
                                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (conv.unreadCount > 99) "99+" else conv.unreadCount.toString(),
                                                    style = TextStyle(
                                                        fontFamily = PlusJakartaSansFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 11.sp,
                                                        color = bubblePreset.outgoingText
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = dividerCol,
                                modifier = Modifier.padding(start = if (isWatch) 56.dp else 72.dp)
                            )
                        }
                    }
                }
            }
        }

        HomeTab.CONTACTS, HomeTab.POST, HomeTab.FEEDS, HomeTab.PROFILE -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (isWatch) 12.dp else 28.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                val (icon, titleRes) = when (activeTab) {
                    HomeTab.CONTACTS -> Icons.Outlined.Group to R.string.nav_contacts
                    HomeTab.POST -> Icons.Rounded.Add to R.string.nav_post
                    HomeTab.FEEDS -> Icons.Outlined.DynamicFeed to R.string.nav_feeds
                    else -> Icons.Outlined.Forum to R.string.nav_chats
                }
                Column(
                    modifier = Modifier.widthIn(max = 320.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isWatch) 52.dp else 72.dp)
                            .clip(CircleShape)
                            .background(circleBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = TelefamHeaderRed,
                            modifier = Modifier.size(if (isWatch) 26.dp else 32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = stringResource(titleRes),
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (isWatch) 16.sp else 20.sp,
                            color = primaryTextColor
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.coming_soon),
                        style = TextStyle(
                            fontFamily = InterFamily,
                            fontSize = 14.sp,
                            color = secondaryTextColor
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("tab_coming_soon_label")
                    )
                }
            }
        }
    }
}

private fun formatConversationListTime(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val now = System.currentTimeMillis() / 1000L
    val diff = now - epochSec
    val fmt = if (diff < 86400L) SimpleDateFormat("h:mm a", Locale.getDefault())
    else SimpleDateFormat("MMM d", Locale.getDefault())
    return fmt.format(Date(epochSec * 1000L))
}

@Composable
private fun TelefamHomeBottomBar(
    activeTab: HomeTab,
    ownerProfile: OwnerProfile?,
    isDark: Boolean,
    isWatch: Boolean,
    navBg: Color,
    onSelectTab: (HomeTab) -> Unit
) {
    val inactiveColor = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
    val topDividerColor = if (isDark) TelefamDarkPillBorder else TelefamDividerGray

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(navBg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = topDividerColor)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isWatch) 56.dp else 72.dp)
                .padding(horizontal = if (isWatch) 2.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            BottomNavTabItem(
                label = stringResource(R.string.nav_chats),
                icon = if (activeTab == HomeTab.CHATS) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                selected = activeTab == HomeTab.CHATS,
                inactiveColor = inactiveColor,
                isWatch = isWatch,
                testTag = "nav_tab_chats",
                onClick = { onSelectTab(HomeTab.CHATS) },
                modifier = Modifier.weight(1f)
            )
            BottomNavTabItem(
                label = stringResource(R.string.nav_contacts),
                icon = Icons.Outlined.Group,
                selected = activeTab == HomeTab.CONTACTS,
                inactiveColor = inactiveColor,
                isWatch = isWatch,
                testTag = "nav_tab_contacts",
                onClick = { onSelectTab(HomeTab.CONTACTS) },
                modifier = Modifier.weight(1f)
            )
            // Centered crimson circular "+" Post button matching second screenshot
            Column(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clickable(role = Role.Tab, onClick = { onSelectTab(HomeTab.POST) })
                    .padding(vertical = 4.dp)
                    .testTag("nav_tab_post"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isWatch) 36.dp else 44.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(TelefamCrimsonBright),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.nav_post),
                        tint = TelefamWhite,
                        modifier = Modifier.size(if (isWatch) 22.dp else 26.dp)
                    )
                }
                if (!isWatch) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.nav_post),
                        style = TextStyle(
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (activeTab == HomeTab.POST) TelefamCrimsonBright else inactiveColor
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            BottomNavTabItem(
                label = stringResource(R.string.nav_feeds),
                icon = Icons.Outlined.DynamicFeed,
                selected = activeTab == HomeTab.FEEDS,
                inactiveColor = inactiveColor,
                isWatch = isWatch,
                testTag = "nav_tab_feeds",
                onClick = { onSelectTab(HomeTab.FEEDS) },
                modifier = Modifier.weight(1f)
            )
            BottomNavProfileAvatarItem(
                label = stringResource(R.string.nav_profile),
                ownerProfile = ownerProfile,
                selected = activeTab == HomeTab.PROFILE,
                inactiveColor = inactiveColor,
                isWatch = isWatch,
                testTag = "nav_tab_profile",
                onClick = { onSelectTab(HomeTab.PROFILE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomNavProfileAvatarItem(
    label: String,
    ownerProfile: OwnerProfile?,
    selected: Boolean,
    inactiveColor: Color,
    isWatch: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) TelefamCrimsonBright else inactiveColor
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        TelefamOwnerAvatarCircle(
            profile = ownerProfile,
            size = if (isWatch) 22.dp else 25.dp,
            borderWidth = if (selected) 1.5.dp else 0.dp,
            borderColor = if (selected) TelefamCrimsonBright else Color.Transparent,
            fontSizeSp = if (isWatch) 10f else 11.5f
        )
        if (!isWatch) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = InterFamily,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 11.5.sp,
                    color = tint
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BottomNavTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    inactiveColor: Color,
    isWatch: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) TelefamCrimsonBright else inactiveColor
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(if (isWatch) 22.dp else 24.dp)
        )
        if (!isWatch) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = InterFamily,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 11.5.sp,
                    color = tint
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TelefamHomeNavigationRail(
    activeTab: HomeTab,
    ownerProfile: OwnerProfile?,
    isDark: Boolean,
    navBg: Color,
    onSelectTab: (HomeTab) -> Unit
) {
    val inactiveColor = if (isDark) TelefamDarkTextSecondary else TelefamSlateText

    Surface(
        modifier = Modifier
            .width(84.dp)
            .fillMaxHeight()
            .navigationBarsPadding(),
        color = navBg,
        border = BorderStroke(0.5.dp, if (isDark) TelefamDarkPillBorder else TelefamDividerGray)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(TelefamCrimsonBright)
                    .clickable(role = Role.Tab, onClick = { onSelectTab(HomeTab.POST) })
                    .testTag("rail_tab_post"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.nav_post),
                    tint = TelefamWhite,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val items = listOf(
                Triple(HomeTab.CHATS, R.string.nav_chats, if (activeTab == HomeTab.CHATS) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline),
                Triple(HomeTab.CONTACTS, R.string.nav_contacts, Icons.Outlined.Group),
                Triple(HomeTab.FEEDS, R.string.nav_feeds, Icons.Outlined.DynamicFeed)
            )

            items.forEach { (tab, labelRes, icon) ->
                val selected = activeTab == tab
                val label = stringResource(labelRes)
                BottomNavTabItem(
                    label = label,
                    icon = icon,
                    selected = selected,
                    inactiveColor = inactiveColor,
                    isWatch = false,
                    testTag = "rail_tab_${tab.name.lowercase()}",
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            BottomNavProfileAvatarItem(
                label = stringResource(R.string.nav_profile),
                ownerProfile = ownerProfile,
                selected = activeTab == HomeTab.PROFILE,
                inactiveColor = inactiveColor,
                isWatch = false,
                testTag = "rail_tab_profile",
                onClick = { onSelectTab(HomeTab.PROFILE) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
