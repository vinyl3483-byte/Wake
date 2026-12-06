package com.telefam.company.app.ui.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.telefam.company.app.R
import com.telefam.company.app.chat.ChatMessageUi
import com.telefam.company.app.stickers.TelefamStickerRepository
import com.telefam.company.app.data.local.PrivacySettingsModel
import com.telefam.company.app.data.local.TelefamContact
import com.telefam.company.app.stickers.StickerAtlasItem
import com.telefam.company.app.stickers.StickerAtlasTab
import com.telefam.company.app.stickers.StickerCategoryChip
import com.telefam.company.app.stickers.TelefamImageLoaderProvider
import com.telefam.company.app.ui.contacts.TelefamContactAvatarCircle
import com.telefam.company.app.ui.settings.BubbleDecorationType
import com.telefam.company.app.ui.settings.TelefamBubblePreset
import com.telefam.company.app.ui.settings.TelefamThemeWallpaperCanvas
import com.telefam.company.app.ui.settings.findBubblePreset
import com.telefam.company.app.ui.theme.InterFamily
import com.telefam.company.app.ui.theme.PlusJakartaSansFamily
import com.telefam.company.app.ui.theme.TelefamCrimson
import com.telefam.company.app.ui.theme.TelefamDarkPill
import com.telefam.company.app.ui.theme.TelefamDarkPillBorder
import com.telefam.company.app.ui.theme.TelefamDarkSurface
import com.telefam.company.app.ui.theme.TelefamDarkTextPrimary
import com.telefam.company.app.ui.theme.TelefamDarkTextSecondary
import com.telefam.company.app.ui.theme.TelefamDividerGray
import com.telefam.company.app.ui.theme.TelefamInkDark
import com.telefam.company.app.ui.theme.TelefamSlateText
import com.telefam.company.app.ui.theme.TelefamWhite
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val ChatReportReasons = listOf(
    "SPAM_BOT" to "Spam or bot activity",
    "HARASSMENT" to "Harassment or abuse",
    "IMPERSONATION" to "Impersonation",
    "INAPPROPRIATE_CONTENT" to "Inappropriate content",
    "SCAM_FRAUD" to "Scam or fraud",
    "OTHER" to "Other"
)

@Composable
fun TelefamChatScreen(
    ownerUserId: String,
    peer: TelefamContact,
    messages: List<ChatMessageUi>,
    inputText: String,
    replyTarget: ChatMessageUi?,
    editingTarget: ChatMessageUi? = null,
    forwardTarget: ChatMessageUi? = null,
    forwardCandidates: List<TelefamContact> = emptyList(),
    greetingSticker: StickerAtlasItem?,
    mutedUntilEpochSec: Long,
    disappearingSeconds: Long,
    lastSeenLabel: String,
    pinnedMessageId: String? = null,
    pinnedMessagePreview: String = "",
    peerAllowsCopy: Boolean = true,
    peerAllowsForward: Boolean = true,
    isArchivedChat: Boolean = false,
    isLockedChat: Boolean = false,
    requestStatus: String = "ACCEPTED",
    reactionEmojiPool: List<String> = emptyList(),
    safetyNumberFormatted: String,
    safetyNumberVerified: Boolean,
    showStickerSheet: Boolean,
    stickerTab: StickerAtlasTab,
    stickerQuery: String,
    stickerCategories: List<StickerCategoryChip>,
    stickerItems: List<StickerAtlasItem>,
    isStickersLoading: Boolean,
    isStickersLoadingMore: Boolean,
    stickersHasMore: Boolean,
    previewStickerItem: StickerAtlasItem?,
    themePresetId: String,
    bubbleStyleId: String,
    privacySettings: PrivacySettingsModel,
    isDark: Boolean,
    onBack: () -> Unit,
    onInputChanged: (String) -> Unit,
    onSetReplyTarget: (ChatMessageUi?) -> Unit,
    onStartEditing: (ChatMessageUi) -> Unit = {},
    onCancelEditing: () -> Unit = {},
    onToggleReaction: (ChatMessageUi, String) -> Unit = { _, _ -> },
    onTogglePin: (ChatMessageUi) -> Unit = {},
    onOpenForwardPicker: (ChatMessageUi) -> Unit = {},
    onDismissForwardPicker: () -> Unit = {},
    onForwardConfirmed: (List<TelefamContact>, String) -> Unit = { _, _ -> },
    onDeleteForMe: (ChatMessageUi) -> Unit = {},
    onDeleteForEveryone: (ChatMessageUi) -> Unit = {},
    onSendText: () -> Unit,
    onSendGreeting: () -> Unit,
    onOpenStickerSheet: () -> Unit,
    onCloseStickerSheet: () -> Unit,
    onSelectStickerTab: (StickerAtlasTab) -> Unit,
    onStickerQueryChanged: (String) -> Unit,
    onLoadMoreStickers: () -> Unit,
    onPreviewSticker: (StickerAtlasItem) -> Unit,
    onDismissStickerPreview: () -> Unit,
    onSendStickerConfirmed: (StickerAtlasItem) -> Unit,
    onSelectMuteUntil: (Long) -> Unit,
    onSelectDisappearingSeconds: (Long) -> Unit,
    onRefreshSafetyNumber: () -> Unit,
    onMarkSafetyNumberVerified: () -> Unit,
    onToggleArchiveChat: (Boolean) -> Unit = {},
    onRequestLockChat: () -> Unit = {},
    onUnlockChat: () -> Unit = {},
    onAcceptMessageRequest: () -> Unit = {},
    onDeclineMessageRequest: () -> Unit = {},
    onBlockPeer: () -> Unit,
    onReportPeer: (reasonCode: String, details: String) -> Unit,
    onShowStatusMessage: (String) -> Unit,
    onComingSoon: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bubblePreset = remember(bubbleStyleId) { findBubblePreset(bubbleStyleId) }
    val accentColor = bubblePreset.outgoingStart
    val listState = rememberLazyListState()
    val imageLoader = remember(context) { TelefamImageLoaderProvider.get(context) }

    var moreExpanded by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showMuteDialog by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var showVerifyDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var showReportWizard by remember { mutableStateOf(false) }
    var selectedMenuMessage by remember { mutableStateOf<ChatMessageUi?>(null) }

    val glassSurface = if (isDark) Color(0xFF1F222A).copy(alpha = 0.86f) else Color(0xFFFFFFFF).copy(alpha = 0.88f)
    val glassBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
    val glassText = if (isDark) TelefamWhite else TelefamInkDark
    val glassSubText = if (isDark) Color(0xFFD1D5DB) else TelefamSlateText
    val copiedToast = stringResource(R.string.chat_copied_message)
    val forwardedToast = stringResource(R.string.chat_forwarded_toast)

    val isMuted = mutedUntilEpochSec > (System.currentTimeMillis() / 1000L)
    val canCopy = privacySettings.copyMessages != "NOBODY" && peerAllowsCopy
    val canForward = privacySettings.forwardMessage != "NOBODY" && peerAllowsForward

    val showScrollBottomBtn by remember(messages.size) {
        derivedStateOf {
            if (messages.isEmpty()) false
            else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible < messages.lastIndex - 1
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            if (lastVisible >= messages.lastIndex - 2 || lastVisible < 0) {
                listState.animateScrollToItem(messages.lastIndex)
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWatch = maxWidth < 300.dp || maxHeight < 340.dp
        val contentMaxWidth = if (maxWidth >= 780.dp) 740.dp else maxWidth

        // Active theme wallpaper backdrop matching chat reference screenshots
        TelefamThemeWallpaperCanvas(
            presetId = themePresetId,
            isDark = isDark,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (isDark) Color.Black.copy(alpha = 0.34f)
                    else Color.White.copy(alpha = 0.12f)
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top floating glass header pills matching reference screenshot
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = contentMaxWidth)
                    .statusBarsPadding()
                    .padding(
                        horizontal = if (isWatch) 6.dp else 10.dp,
                        vertical = if (isWatch) 6.dp else 10.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Back circle pill
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = glassSurface,
                    border = BorderStroke(1.dp, glassBorder),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(if (isWatch) 42.dp else 46.dp)
                        .testTag("chat_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = glassText,
                            modifier = Modifier.size(if (isWatch) 24.dp else 28.dp)
                        )
                    }
                }

                // Center user identity & last seen pill
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = glassSurface,
                    border = BorderStroke(1.dp, glassBorder),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(if (isWatch) 44.dp else 48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelefamContactAvatarCircle(
                            ownerUserId = ownerUserId,
                            contact = peer,
                            size = if (isWatch) 30.dp else 34.dp,
                            borderWidth = 0.dp,
                            borderColor = Color.Transparent,
                            fontSizeSp = if (isWatch) 12f else 13f
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = peer.effectiveName,
                                    style = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = if (isWatch) 12.5.sp else 14.5.sp,
                                        color = glassText
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isMuted) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsOff,
                                        contentDescription = null,
                                        tint = glassSubText,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                if (disappearingSeconds > 0L) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            if (!isWatch) {
                                Text(
                                    text = lastSeenLabel,
                                    style = TextStyle(
                                        fontFamily = InterFamily,
                                        fontSize = 11.5.sp,
                                        color = glassSubText
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Right pill: Call + 3-dots
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = glassSurface,
                    border = BorderStroke(1.dp, glassBorder),
                    shadowElevation = 4.dp,
                    modifier = Modifier.height(if (isWatch) 44.dp else 46.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onComingSoon,
                            modifier = Modifier
                                .size(if (isWatch) 36.dp else 40.dp)
                                .testTag("chat_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = stringResource(R.string.cd_call),
                                tint = glassText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { moreExpanded = true },
                                modifier = Modifier
                                    .size(if (isWatch) 36.dp else 40.dp)
                                    .testTag("chat_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.cd_more_options),
                                    tint = glassText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = moreExpanded,
                                onDismissRequest = { moreExpanded = false },
                                containerColor = if (isDark) TelefamDarkSurface else TelefamWhite
                            ) {
                                val menuText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_menu_media_links_docs), color = menuText) },
                                    leadingIcon = { Icon(Icons.Rounded.PermMedia, null, tint = accentColor) },
                                    onClick = {
                                        moreExpanded = false
                                        showHistorySheet = true
                                    },
                                    modifier = Modifier.testTag("chat_menu_history")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_menu_mute), color = menuText) },
                                    leadingIcon = { Icon(Icons.Rounded.NotificationsOff, null, tint = accentColor) },
                                    onClick = {
                                        moreExpanded = false
                                        showMuteDialog = true
                                    },
                                    modifier = Modifier.testTag("chat_menu_mute")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_menu_disappearing), color = menuText) },
                                    leadingIcon = { Icon(Icons.Rounded.Timer, null, tint = accentColor) },
                                    onClick = {
                                        moreExpanded = false
                                        showDisappearingDialog = true
                                    },
                                    modifier = Modifier.testTag("chat_menu_disappearing")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.chat_menu_verify_e2ee), color = menuText) },
                                    leadingIcon = { Icon(Icons.Rounded.Lock, null, tint = accentColor) },
                                    onClick = {
                                        moreExpanded = false
                                        onRefreshSafetyNumber()
                                        showVerifyDialog = true
                                    },
                                    modifier = Modifier.testTag("chat_menu_verify_e2ee")
                                )
                                if (requestStatus != "PENDING") {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(
                                                    if (isArchivedChat) R.string.archived_unarchive
                                                    else R.string.archived_archive_action
                                                ),
                                                color = menuText
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isArchivedChat) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                                contentDescription = null,
                                                tint = accentColor
                                            )
                                        },
                                        onClick = {
                                            moreExpanded = false
                                            onToggleArchiveChat(!isArchivedChat)
                                        },
                                        modifier = Modifier.testTag("chat_menu_archive")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(
                                                    if (isLockedChat) R.string.locked_unlock_chat_action
                                                    else R.string.locked_lock_chat_action
                                                ),
                                                color = menuText
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isLockedChat) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = accentColor
                                            )
                                        },
                                        onClick = {
                                            moreExpanded = false
                                            if (isLockedChat) onUnlockChat() else onRequestLockChat()
                                        },
                                        modifier = Modifier.testTag("chat_menu_lock")
                                    )
                                }
                                HorizontalDivider(color = glassBorder)
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_block), color = TelefamCrimson) },
                                    leadingIcon = { Icon(Icons.Rounded.Block, null, tint = TelefamCrimson) },
                                    onClick = {
                                        moreExpanded = false
                                        showBlockDialog = true
                                    },
                                    modifier = Modifier.testTag("chat_menu_block")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_report), color = TelefamCrimson) },
                                    leadingIcon = { Icon(Icons.Rounded.Flag, null, tint = TelefamCrimson) },
                                    onClick = {
                                        moreExpanded = false
                                        showReportWizard = true
                                    },
                                    modifier = Modifier.testTag("chat_menu_report")
                                )
                            }
                        }
                    }
                }
            }

            // Pinned message bar when a message is pinned
            AnimatedVisibility(visible = !pinnedMessageId.isNullOrBlank() && pinnedMessagePreview.isNotBlank()) {
                val pinnedMsgObj = remember(messages, pinnedMessageId) {
                    messages.firstOrNull { it.messageId == pinnedMessageId }
                }
                Surface(
                    onClick = {
                        val targetIdx = messages.indexOfFirst { it.messageId == pinnedMessageId }
                        if (targetIdx >= 0) {
                            scope.launch { listState.animateScrollToItem(targetIdx) }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = glassSurface,
                    border = BorderStroke(1.dp, glassBorder),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = contentMaxWidth)
                        .padding(horizontal = 10.dp)
                        .padding(bottom = 6.dp)
                        .testTag("chat_pinned_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.chat_pinned_label),
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    color = accentColor
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = pinnedMessagePreview,
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 12.sp,
                                    color = glassText
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (pinnedMsgObj != null) {
                            IconButton(
                                onClick = { onTogglePin(pinnedMsgObj) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("chat_unpin_banner_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_unpin_message),
                                    tint = glassSubText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isArchivedChat && requestStatus == "ACCEPTED") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = glassSurface,
                    border = BorderStroke(1.dp, glassBorder),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = contentMaxWidth)
                        .padding(horizontal = 10.dp)
                        .padding(bottom = 6.dp)
                        .testTag("chat_archived_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Archive,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.archived_chat_banner),
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = 12.sp,
                                color = glassText
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onToggleArchiveChat(false) },
                            modifier = Modifier.testTag("chat_banner_unarchive")
                        ) {
                            Text(
                                text = stringResource(R.string.archived_unarchive),
                                color = accentColor,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }

            // Messages area or Empty greeting state
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = contentMaxWidth)
            ) {
                if (messages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = if (isWatch) 12.dp else 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = if (isDark) Color(0xFF232530).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, glassBorder),
                            shadowElevation = 6.dp,
                            modifier = Modifier.widthIn(max = 280.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(
                                    horizontal = if (isWatch) 14.dp else 24.dp,
                                    vertical = if (isWatch) 14.dp else 22.dp
                                ),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = stringResource(R.string.chat_empty_title),
                                    style = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = if (isWatch) 14.sp else 17.sp,
                                        color = glassText
                                    ),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.chat_empty_subtitle),
                                    style = TextStyle(
                                        fontFamily = InterFamily,
                                        fontSize = if (isWatch) 11.5.sp else 13.5.sp,
                                        lineHeight = if (isWatch) 15.sp else 18.sp,
                                        color = glassSubText
                                    ),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(if (isWatch) 10.dp else 18.dp))

                                // Tapable background-free greeting sticker matching reference screenshot
                                Box(
                                    modifier = Modifier
                                        .size(if (isWatch) 86.dp else 128.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable {
                                            TelefamSoundEffects.playSendPop()
                                            onSendGreeting()
                                        }
                                        .testTag("chat_greeting_sticker"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (greetingSticker != null && greetingSticker.mediaUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(greetingSticker.mediaUrl)
                                                .crossfade(true)
                                                .build(),
                                            imageLoader = imageLoader,
                                            contentDescription = greetingSticker.title,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        WavingGreetingFoxSticker(modifier = Modifier.fillMaxSize())
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            horizontal = if (isWatch) 8.dp else 12.dp,
                            vertical = 8.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = messages,
                            key = { _, msg -> msg.messageId }
                        ) { index, msg ->
                            val showDateHeader = index == 0 || !isSameCalendarDay(
                                messages[index - 1].createdAtEpochSec,
                                msg.createdAtEpochSec
                            )
                            if (showDateHeader) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isDark) Color(0xFF1F222A).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.85f),
                                        border = BorderStroke(1.dp, glassBorder)
                                    ) {
                                        Text(
                                            text = formatChatDateHeader(msg.createdAtEpochSec),
                                            style = TextStyle(
                                                fontFamily = PlusJakartaSansFamily,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 11.5.sp,
                                                color = glassText
                                            ),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            ChatMessageRow(
                                ownerUserId = ownerUserId,
                                message = msg,
                                bubblePreset = bubblePreset,
                                imageLoader = imageLoader,
                                isDark = isDark,
                                isWatch = isWatch,
                                showDeliveryStatus = privacySettings.deliveryStatus,
                                onLongPress = { selectedMenuMessage = msg },
                                onToggleReaction = { emoji -> onToggleReaction(msg, emoji) }
                            )
                        }
                    }
                }

                // Floating scroll-to-bottom circular button matching second screenshot
                androidx.compose.animation.AnimatedVisibility(
                    visible = showScrollBottomBtn,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 12.dp)
                ) {
                    Surface(
                        onClick = {
                            scope.launch {
                                if (messages.isNotEmpty()) {
                                    listState.animateScrollToItem(messages.lastIndex)
                                }
                            }
                        },
                        shape = CircleShape,
                        color = glassSurface,
                        border = BorderStroke(1.dp, glassBorder),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("chat_scroll_bottom_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.cd_scroll_bottom),
                                tint = glassText,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            // Editing banner when editing an existing text message
            AnimatedVisibility(visible = editingTarget != null) {
                if (editingTarget != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = glassSurface,
                        border = BorderStroke(1.dp, glassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = contentMaxWidth)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("chat_editing_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.chat_editing_message),
                                    style = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = accentColor
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = editingTarget.text,
                                    style = TextStyle(
                                        fontFamily = InterFamily,
                                        fontSize = 12.sp,
                                        color = glassSubText
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onCancelEditing,
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("chat_cancel_edit_button")
                            ) {
                                Icon(Icons.Rounded.Close, null, tint = glassSubText, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Reply preview banner when replying to a message
            AnimatedVisibility(visible = replyTarget != null && editingTarget == null) {
                if (replyTarget != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = glassSurface,
                        border = BorderStroke(1.dp, glassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = contentMaxWidth)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accentColor)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(
                                        R.string.chat_replying_to,
                                        if (replyTarget.isOutgoing) "You" else peer.effectiveName
                                    ),
                                    style = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = accentColor
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = replyTarget.text.ifBlank { replyTarget.mediaTitle }.ifBlank { replyTarget.messageType },
                                    style = TextStyle(
                                        fontFamily = InterFamily,
                                        fontSize = 12.sp,
                                        color = glassSubText
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onSetReplyTarget(null) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.Close, null, tint = glassSubText, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Pending message request bar above composer
            AnimatedVisibility(visible = requestStatus == "PENDING") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = glassSurface,
                    border = BorderStroke(1.dp, glassBorder),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = contentMaxWidth)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("chat_request_action_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.requests_banner_title),
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = glassText
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.requests_banner_subtitle),
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = 12.sp,
                                color = glassSubText
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDeclineMessageRequest,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, TelefamCrimson.copy(alpha = 0.5f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TelefamCrimson),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("chat_request_decline_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.requests_decline),
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                            Button(
                                onClick = onAcceptMessageRequest,
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accentColor,
                                    contentColor = bubblePreset.outgoingText
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("chat_request_accept_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.requests_accept),
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Composer Bar matching reference screenshots: [GIF] Message [Gift] [Attach]  [Mic/Send]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = contentMaxWidth)
                    .padding(
                        horizontal = if (isWatch) 6.dp else 10.dp,
                        vertical = if (isWatch) 6.dp else 10.dp
                    ),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = glassSurface,
                    border = BorderStroke(1.dp, glassBorder),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // GIF / Stickers trigger pill
                        Surface(
                            onClick = onOpenStickerSheet,
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.5.dp, glassSubText.copy(alpha = 0.85f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .padding(2.dp)
                                .testTag("chat_gif_button")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.chat_gif_label),
                                    style = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = glassSubText
                                    )
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (inputText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.chat_input_hint),
                                    style = TextStyle(
                                        fontFamily = InterFamily,
                                        fontSize = if (isWatch) 13.sp else 15.sp,
                                        color = glassSubText
                                    ),
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = inputText,
                                onValueChange = onInputChanged,
                                maxLines = 4,
                                textStyle = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = if (isWatch) 13.sp else 15.sp,
                                    color = glassText
                                ),
                                cursorBrush = SolidColor(accentColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_message_input")
                            )
                        }

                        if (!isWatch) {
                            IconButton(
                                onClick = onComingSoon,
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("chat_gift_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CardGiftcard,
                                    contentDescription = stringResource(R.string.cd_send_gift),
                                    tint = glassSubText,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onComingSoon,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("chat_attach_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = stringResource(R.string.cd_attach_file),
                                tint = glassSubText,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Dynamic bubble-colored action circle (Check when editing, Send when non-empty, Mic -> Coming soon when empty)
                val hasText = inputText.isNotBlank()
                Surface(
                    onClick = {
                        if (hasText) {
                            TelefamSoundEffects.playSendPop()
                            onSendText()
                        } else {
                            onComingSoon()
                        }
                    },
                    shape = CircleShape,
                    color = accentColor,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_primary_action_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                editingTarget != null -> Icons.Rounded.Check
                                hasText -> Icons.AutoMirrored.Rounded.Send
                                else -> Icons.Rounded.Mic
                            },
                            contentDescription = stringResource(
                                if (hasText) R.string.cd_send_message else R.string.cd_voice_note
                            ),
                            tint = bubblePreset.outgoingText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }

    selectedMenuMessage?.let { targetMsg ->
        MessageLongPressOverlayDialog(
            message = targetMsg,
            canCopy = canCopy && targetMsg.text.isNotBlank(),
            canForward = canForward,
            emojiPool = reactionEmojiPool,
            onToggleReaction = { emoji ->
                selectedMenuMessage = null
                onToggleReaction(targetMsg, emoji)
            },
            onReply = {
                selectedMenuMessage = null
                onSetReplyTarget(targetMsg)
            },
            onCopy = {
                selectedMenuMessage = null
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Telefam message", targetMsg.text))
                onShowStatusMessage(copiedToast)
            },
            onForward = {
                selectedMenuMessage = null
                onOpenForwardPicker(targetMsg)
            },
            onPin = {
                selectedMenuMessage = null
                onTogglePin(targetMsg)
            },
            onEdit = {
                selectedMenuMessage = null
                onStartEditing(targetMsg)
            },
            onDeleteForMe = {
                selectedMenuMessage = null
                onDeleteForMe(targetMsg)
            },
            onDeleteForEveryone = {
                selectedMenuMessage = null
                onDeleteForEveryone(targetMsg)
            },
            onDismiss = { selectedMenuMessage = null }
        )
    }

    if (forwardTarget != null) {
        ForwardMessageDialog(
            ownerUserId = ownerUserId,
            candidates = forwardCandidates,
            accentColor = accentColor,
            isDark = isDark,
            onForward = { chosen ->
                onForwardConfirmed(chosen, forwardedToast)
            },
            onDismiss = onDismissForwardPicker
        )
    }

    if (showStickerSheet) {
        TelefamStickerSheet(
            activeTab = stickerTab,
            query = stickerQuery,
            categories = stickerCategories,
            items = stickerItems,
            isLoading = isStickersLoading,
            isLoadingMore = isStickersLoadingMore,
            hasMore = stickersHasMore,
            previewItem = previewStickerItem,
            bubblePreset = bubblePreset,
            isDark = isDark,
            isWatch = false,
            onSelectTab = onSelectStickerTab,
            onQueryChanged = onStickerQueryChanged,
            onLoadMore = onLoadMoreStickers,
            onPreviewItem = onPreviewSticker,
            onDismissPreview = onDismissStickerPreview,
            onSendConfirmed = onSendStickerConfirmed,
            onDismiss = onCloseStickerSheet
        )
    }

    if (showHistorySheet) {
        MediaLinksDocsSheet(
            messages = messages,
            accentColor = accentColor,
            isDark = isDark,
            onDismiss = { showHistorySheet = false }
        )
    }

    if (showMuteDialog) {
        MuteDurationDialog(
            currentMutedUntilEpochSec = mutedUntilEpochSec,
            accentColor = accentColor,
            isDark = isDark,
            onSelectMuteUntil = onSelectMuteUntil,
            onDismiss = { showMuteDialog = false }
        )
    }

    if (showDisappearingDialog) {
        DisappearingMessagesDialog(
            currentSeconds = disappearingSeconds,
            accentColor = accentColor,
            isDark = isDark,
            onSelectSeconds = onSelectDisappearingSeconds,
            onDismiss = { showDisappearingDialog = false }
        )
    }

    if (showVerifyDialog) {
        VerifyE2eeDialog(
            peerName = peer.effectiveName,
            formattedSafetyNumber = safetyNumberFormatted,
            isVerified = safetyNumberVerified,
            accentColor = accentColor,
            isDark = isDark,
            onMarkVerified = onMarkSafetyNumberVerified,
            onDismiss = { showVerifyDialog = false }
        )
    }

    if (showBlockDialog) {
        val cardBg = if (isDark) TelefamDarkSurface else TelefamWhite
        val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
        val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            containerColor = cardBg,
            title = {
                Text(
                    text = stringResource(R.string.block_dialog_title),
                    style = TextStyle(fontFamily = PlusJakartaSansFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = primaryText)
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.block_dialog_message, peer.effectiveName),
                    style = TextStyle(fontFamily = InterFamily, fontSize = 14.sp, color = secondaryText)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockDialog = false
                        onBlockPeer()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson),
                    modifier = Modifier.testTag("chat_block_confirm_button")
                ) {
                    Text(stringResource(R.string.block_confirm), color = TelefamWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockDialog = false }) {
                    Text(stringResource(R.string.profile_cancel), color = secondaryText)
                }
            }
        )
    }

    if (showReportWizard) {
        ChatMultiStepReportDialog(
            targetName = peer.effectiveName,
            isDark = isDark,
            onSubmit = onReportPeer,
            onDismiss = { showReportWizard = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageRow(
    ownerUserId: String,
    message: ChatMessageUi,
    bubblePreset: TelefamBubblePreset,
    imageLoader: coil.ImageLoader,
    isDark: Boolean,
    isWatch: Boolean,
    showDeliveryStatus: Boolean,
    onLongPress: () -> Unit,
    onToggleReaction: (String) -> Unit
) {
    val context = LocalContext.current
    val isOutgoing = message.isOutgoing
    val timeLabel = remember(message.createdAtEpochSec) { formatMessageClock(message.createdAtEpochSec) }
    val isStickerOrEmoji = message.messageType == "STICKER" || message.messageType == "EMOJI"
    val isMediaOnly = isStickerOrEmoji || message.messageType == "GIF" || message.messageType == "CLIP"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_message_${message.messageId}"),
        contentAlignment = if (isOutgoing) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Column(
            horizontalAlignment = if (isOutgoing) Alignment.End else Alignment.Start
        ) {
            if (isMediaOnly && (message.mediaUrl.isNotBlank() || message.messageType == "EMOJI")) {
                // Background-free sticker/GIF/clip rendering
                Column(
                    horizontalAlignment = if (isOutgoing) Alignment.End else Alignment.Start,
                    modifier = Modifier.combinedClickable(
                        onClick = onLongPress,
                        onLongClick = onLongPress
                    )
                ) {
                    if (!message.replyPreview.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDark) Color(0xFF1F222A).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .widthIn(max = 220.dp)
                        ) {
                            Text(
                                text = "${message.replySenderName.orEmpty()}: ${message.replyPreview}",
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 11.5.sp,
                                    color = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (message.mediaUrl.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(message.mediaUrl)
                                .crossfade(true)
                                .build(),
                            imageLoader = imageLoader,
                            contentDescription = message.mediaTitle,
                            contentScale = if (isStickerOrEmoji) ContentScale.Fit else ContentScale.Crop,
                            modifier = Modifier
                                .size(if (isWatch) 118.dp else 156.dp)
                                .then(
                                    if (isStickerOrEmoji) Modifier else Modifier.clip(RoundedCornerShape(18.dp))
                                )
                        )
                    } else {
                        Text(
                            text = message.text.ifBlank { "👋" },
                            fontSize = if (isWatch) 48.sp else 64.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(3.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.45f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (message.isPinned) {
                                Icon(
                                    imageVector = Icons.Outlined.PushPin,
                                    contentDescription = null,
                                    tint = TelefamWhite,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                            Text(
                                text = timeLabel,
                                style = TextStyle(fontFamily = InterFamily, fontSize = 10.5.sp, color = TelefamWhite)
                            )
                            if (isOutgoing) {
                                DeliveryStatusTickIcon(
                                    state = message.deliveryState,
                                    showDeliveryStatus = showDeliveryStatus,
                                    defaultTint = TelefamWhite
                                )
                            }
                        }
                    }
                }
            } else {
                // Text bubble with active theme/bubble decoration & asymmetric tail corners
                val bgBrush = if (isOutgoing) {
                    Brush.linearGradient(listOf(bubblePreset.outgoingStart, bubblePreset.outgoingEnd))
                } else {
                    val bg = if (isDark) bubblePreset.incomingDarkBg else bubblePreset.incomingLightBg
                    Brush.linearGradient(listOf(bg.copy(alpha = 0.96f), bg.copy(alpha = 0.90f)))
                }
                val textColor = if (isOutgoing) {
                    bubblePreset.outgoingText
                } else {
                    if (isDark) Color(0xFFF3F4F6) else Color(0xFF1F2430)
                }
                val borderColor = if (isOutgoing) {
                    bubblePreset.borderColor.copy(alpha = 0.55f)
                } else {
                    bubblePreset.borderColor.copy(alpha = if (isDark) 0.35f else 0.42f)
                }
                val shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isOutgoing) 18.dp else 5.dp,
                    bottomEnd = if (isOutgoing) 5.dp else 18.dp
                )

                Box(
                    modifier = Modifier
                        .widthIn(min = 84.dp, max = if (isWatch) 220.dp else 296.dp)
                        .clip(shape)
                        .background(bgBrush)
                        .border(1.dp, borderColor, shape)
                        .combinedClickable(
                            onClick = onLongPress,
                            onLongClick = onLongPress
                        )
                ) {
                    BubbleDecorationCanvas(
                        bubblePreset = bubblePreset,
                        isOutgoing = isOutgoing,
                        modifier = Modifier.matchParentSize()
                    )

                    Column(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
                    ) {
                        if (!message.replyPreview.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isOutgoing) Color.Black.copy(alpha = 0.18f)
                                else if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.5.dp)
                                            .height(26.dp)
                                            .background(bubblePreset.borderColor, RoundedCornerShape(2.dp))
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Column {
                                        if (!message.replySenderName.isNullOrBlank()) {
                                            Text(
                                                text = message.replySenderName,
                                                style = TextStyle(
                                                    fontFamily = PlusJakartaSansFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 11.5.sp,
                                                    color = if (isOutgoing) bubblePreset.outgoingText else bubblePreset.outgoingStart
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = message.replyPreview,
                                            style = TextStyle(
                                                fontFamily = InterFamily,
                                                fontSize = 12.sp,
                                                color = textColor.copy(alpha = 0.82f)
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = message.text,
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = if (isWatch) 13.sp else 15.sp,
                                lineHeight = if (isWatch) 17.sp else 20.sp,
                                color = textColor
                            )
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            modifier = Modifier.align(Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (message.isPinned) {
                                Icon(
                                    imageVector = Icons.Outlined.PushPin,
                                    contentDescription = null,
                                    tint = textColor.copy(alpha = 0.76f),
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                            if (message.isEdited) {
                                Text(
                                    text = stringResource(R.string.chat_edited_badge),
                                    style = TextStyle(
                                        fontFamily = InterFamily,
                                        fontSize = 10.sp,
                                        color = textColor.copy(alpha = 0.72f)
                                    )
                                )
                            }
                            Text(
                                text = timeLabel,
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 10.5.sp,
                                    color = textColor.copy(alpha = 0.76f)
                                )
                            )
                            if (isOutgoing) {
                                DeliveryStatusTickIcon(
                                    state = message.deliveryState,
                                    showDeliveryStatus = showDeliveryStatus,
                                    defaultTint = textColor.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                }
            }

            if (message.reactions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                MessageReactionChipsRow(
                    ownerUserId = ownerUserId,
                    reactions = message.reactions,
                    accentColor = bubblePreset.outgoingStart,
                    isDark = isDark,
                    onToggleReaction = onToggleReaction
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessageReactionChipsRow(
    ownerUserId: String,
    reactions: Map<String, List<String>>,
    accentColor: Color,
    isDark: Boolean,
    onToggleReaction: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        reactions.forEach { (emoji, senders) ->
            if (senders.isNotEmpty()) {
                val reactedByMe = senders.contains(ownerUserId)
                Surface(
                    onClick = { onToggleReaction(emoji) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (reactedByMe) accentColor.copy(alpha = 0.24f)
                    else if (isDark) Color(0xFF21262D).copy(alpha = 0.90f)
                    else Color.White.copy(alpha = 0.90f),
                    border = BorderStroke(
                        1.dp,
                        if (reactedByMe) accentColor else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier.testTag("message_reaction_chip_$emoji")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(text = emoji, fontSize = 13.sp)
                        Text(
                            text = senders.size.toString(),
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                color = if (isDark || reactedByMe) TelefamWhite else TelefamInkDark
                            )
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessageLongPressOverlayDialog(
    message: ChatMessageUi,
    canCopy: Boolean,
    canForward: Boolean,
    emojiPool: List<String>,
    onToggleReaction: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onPin: () -> Unit,
    onEdit: () -> Unit,
    onDeleteForMe: () -> Unit,
    onDeleteForEveryone: () -> Unit,
    onDismiss: () -> Unit
) {
    val menuSurface = Color(0xFF21262D)
    val chevronBg = Color(0xFF343B44)
    val quickEmojis = remember { TelefamStickerRepository.DefaultQuickReactionEmojis }
    val allExtraEmojis = remember(emojiPool) {
        val base = emojiPool.ifEmpty {
            TelefamStickerRepository.DefaultQuickReactionEmojis + TelefamStickerRepository.ExpandedReactionEmojis
        }
        base.filterNot { it in quickEmojis }.distinct()
    }

    var reactionsExpanded by remember { mutableStateOf(false) }
    var visibleExtraCount by remember { mutableIntStateOf(24) }
    var showDeleteSubmenu by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .clickable(enabled = false, onClick = {})
            ) {
                // Floating dark emoji reaction capsule bar matching reference screenshot
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = menuSurface,
                    shadowElevation = 10.dp,
                    modifier = Modifier.testTag("message_reaction_bar")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickEmojis.forEach { emoji ->
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable { onToggleReaction(emoji) }
                                        .testTag("quick_reaction_$emoji"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = emoji, fontSize = 22.sp)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(chevronBg)
                                    .clickable { reactionsExpanded = !reactionsExpanded }
                                    .testTag("reaction_expand_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (reactionsExpanded) {
                                        Icons.Rounded.KeyboardArrowUp
                                    } else {
                                        Icons.Rounded.KeyboardArrowDown
                                    },
                                    contentDescription = stringResource(
                                        if (reactionsExpanded) R.string.cd_collapse_reactions else R.string.cd_expand_reactions
                                    ),
                                    tint = TelefamWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        AnimatedVisibility(visible = reactionsExpanded) {
                            Column(
                                modifier = Modifier
                                    .padding(top = 10.dp)
                                    .heightIn(max = 200.dp)
                                    .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                HorizontalDivider(
                                    color = Color.White.copy(alpha = 0.10f),
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    allExtraEmojis.take(visibleExtraCount).forEach { emoji ->
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .clickable { onToggleReaction(emoji) }
                                                .testTag("expanded_reaction_$emoji"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(text = emoji, fontSize = 21.sp)
                                        }
                                    }
                                }
                                if (visibleExtraCount < allExtraEmojis.size) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(
                                        onClick = { visibleExtraCount += 24 },
                                        modifier = Modifier.testTag("reaction_load_more_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.chat_reactions_load_more),
                                            style = TextStyle(
                                                fontFamily = PlusJakartaSansFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.5.sp,
                                                color = Color(0xFF93C5FD)
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Vertical dark rounded menu card matching reference screenshot
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = menuSurface,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .width(236.dp)
                        .testTag("message_context_menu_card")
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 6.dp)
                    ) {
                        if (!showDeleteSubmenu) {
                            ContextMenuActionRow(
                                icon = Icons.AutoMirrored.Rounded.Reply,
                                label = stringResource(R.string.chat_action_reply),
                                testTag = "msg_action_reply_${message.messageId}",
                                onClick = onReply
                            )
                            if (canCopy) {
                                ContextMenuActionRow(
                                    icon = Icons.Outlined.ContentCopy,
                                    label = stringResource(R.string.chat_action_copy),
                                    testTag = "msg_action_copy_${message.messageId}",
                                    onClick = onCopy
                                )
                            }
                            if (canForward) {
                                ContextMenuActionRow(
                                    icon = Icons.AutoMirrored.Rounded.Redo,
                                    label = stringResource(R.string.chat_action_forward),
                                    testTag = "msg_action_forward_${message.messageId}",
                                    onClick = onForward
                                )
                            }
                            ContextMenuActionRow(
                                icon = Icons.Outlined.PushPin,
                                label = stringResource(
                                    if (message.isPinned) R.string.chat_action_unpin else R.string.chat_action_pin
                                ),
                                testTag = "msg_action_pin_${message.messageId}",
                                onClick = onPin
                            )
                            if (message.isOutgoing && message.messageType == "TEXT") {
                                ContextMenuActionRow(
                                    icon = Icons.Outlined.Edit,
                                    label = stringResource(R.string.chat_action_edit),
                                    testTag = "msg_action_edit_${message.messageId}",
                                    onClick = onEdit
                                )
                            }
                            ContextMenuActionRow(
                                icon = Icons.Outlined.Delete,
                                label = stringResource(R.string.chat_action_delete),
                                testTag = "msg_action_delete_${message.messageId}",
                                onClick = { showDeleteSubmenu = true }
                            )
                        } else {
                            ContextMenuActionRow(
                                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                label = stringResource(R.string.chat_action_back),
                                testTag = "msg_action_delete_back_${message.messageId}",
                                onClick = { showDeleteSubmenu = false }
                            )
                            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                            if (message.isOutgoing) {
                                ContextMenuActionRow(
                                    icon = Icons.Outlined.DeleteSweep,
                                    label = stringResource(R.string.chat_action_delete_everyone),
                                    tint = Color(0xFFF87171),
                                    testTag = "msg_action_delete_everyone_${message.messageId}",
                                    onClick = onDeleteForEveryone
                                )
                            }
                            ContextMenuActionRow(
                                icon = Icons.Outlined.Delete,
                                label = stringResource(R.string.chat_action_delete_me),
                                tint = Color(0xFFF87171),
                                testTag = "msg_action_delete_me_${message.messageId}",
                                onClick = onDeleteForMe
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextMenuActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = TelefamWhite,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            style = TextStyle(
                fontFamily = PlusJakartaSansFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 15.5.sp,
                color = tint
            )
        )
    }
}

@Composable
private fun DeliveryStatusTickIcon(
    state: String,
    showDeliveryStatus: Boolean,
    defaultTint: Color
) {
    when {
        state == "PENDING_OFFLINE" -> Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = null,
            tint = defaultTint,
            modifier = Modifier.size(13.dp)
        )
        state == "READ" -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = null,
            tint = Color(0xFF93C5FD),
            modifier = Modifier.size(14.dp)
        )
        state == "DELIVERED" && showDeliveryStatus -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = null,
            tint = defaultTint,
            modifier = Modifier.size(14.dp)
        )
        else -> Icon(
            imageVector = Icons.Rounded.Done,
            contentDescription = null,
            tint = defaultTint,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun BubbleDecorationCanvas(
    bubblePreset: TelefamBubblePreset,
    isOutgoing: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val accent = if (isOutgoing) Color.White else bubblePreset.outgoingStart
        when (bubblePreset.decoration) {
            BubbleDecorationType.SILK_SHEEN -> {
                val sheen = Path().apply {
                    moveTo(0f, h * 0.25f)
                    lineTo(w * 0.65f, 0f)
                    lineTo(w, 0f)
                    lineTo(w * 0.25f, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(sheen, color = accent.copy(alpha = 0.10f))
            }
            BubbleDecorationType.AURORA_WAVE -> {
                val wave = Path().apply {
                    moveTo(0f, h * 0.65f)
                    cubicTo(w * 0.35f, h * 0.32f, w * 0.68f, h * 0.85f, w, h * 0.38f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(wave, color = bubblePreset.borderColor.copy(alpha = 0.16f))
            }
            BubbleDecorationType.FROSTED_GLASS -> {
                drawRect(color = accent.copy(alpha = 0.14f), topLeft = Offset.Zero, size = Size(w, h * 0.35f))
                drawCircle(color = Color.White.copy(alpha = 0.16f), radius = h * 0.42f, center = Offset(w * 0.88f, h * 0.22f))
            }
            BubbleDecorationType.CORAL_HORIZON -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFDE047).copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(w * 0.82f, h * 0.85f),
                        radius = w * 0.55f
                    ),
                    center = Offset(w * 0.82f, h * 0.85f),
                    radius = w * 0.55f
                )
            }
            BubbleDecorationType.AMETHYST_DIAMOND -> {
                val p = Path().apply {
                    moveTo(w * 0.80f, 0f)
                    lineTo(w, h * 0.48f)
                    lineTo(w * 0.72f, h)
                    lineTo(w * 0.52f, h * 0.45f)
                    close()
                }
                drawPath(p, color = accent.copy(alpha = 0.11f))
            }
            BubbleDecorationType.GOLD_FILIGREE -> {
                drawArc(
                    color = bubblePreset.borderColor.copy(alpha = 0.52f),
                    startAngle = 180f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                    size = Size(18.dp.toPx(), 18.dp.toPx()),
                    style = Stroke(width = 1.4.dp.toPx())
                )
                drawArc(
                    color = bubblePreset.borderColor.copy(alpha = 0.52f),
                    startAngle = 0f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(w - 22.dp.toPx(), h - 22.dp.toPx()),
                    size = Size(18.dp.toPx(), 18.dp.toPx()),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }
            BubbleDecorationType.SAKURA_PETALS -> {
                listOf(Offset(w * 0.16f, h * 0.28f), Offset(w * 0.86f, h * 0.34f)).forEach { pt ->
                    drawOval(
                        color = accent.copy(alpha = 0.18f),
                        topLeft = Offset(pt.x - 5.dp.toPx(), pt.y - 3.dp.toPx()),
                        size = Size(10.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
            BubbleDecorationType.CYBER_SCAN -> {
                drawLine(
                    color = bubblePreset.borderColor.copy(alpha = 0.42f),
                    start = Offset(0f, h * 0.26f),
                    end = Offset(w * 0.45f, h * 0.26f),
                    strokeWidth = 1.dp.toPx()
                )
            }
            BubbleDecorationType.DESERT_STITCH -> {
                val step = 10.dp.toPx()
                var x = 8.dp.toPx()
                while (x < w - 8.dp.toPx()) {
                    drawLine(
                        color = accent.copy(alpha = 0.22f),
                        start = Offset(x, 3.dp.toPx()),
                        end = Offset(x + 4.dp.toPx(), 3.dp.toPx()),
                        strokeWidth = 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    x += step
                }
            }
            BubbleDecorationType.ARCTIC_DOTS -> {
                listOf(Offset(w * 0.14f, h * 0.24f), Offset(w * 0.88f, h * 0.22f)).forEach { pt ->
                    drawCircle(color = accent.copy(alpha = 0.20f), radius = 2.4.dp.toPx(), center = pt)
                }
            }
        }
    }
}

@Composable
private fun WavingGreetingFoxSticker(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val badgeRadius = w * 0.38f
        val center = Offset(w * 0.48f, h * 0.56f)

        // Glowing golden backdrop ring
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFFFDE047), Color(0xFFF59E0B))),
            radius = badgeRadius,
            center = center
        )
        drawCircle(
            color = Color(0xFF92400E),
            radius = badgeRadius,
            center = center,
            style = Stroke(width = w * 0.025f)
        )
        // Fox ears
        val leftEar = Path().apply {
            moveTo(w * 0.26f, h * 0.36f)
            lineTo(w * 0.22f, h * 0.16f)
            lineTo(w * 0.40f, h * 0.26f)
            close()
        }
        val rightEar = Path().apply {
            moveTo(w * 0.70f, h * 0.36f)
            lineTo(w * 0.74f, h * 0.16f)
            lineTo(w * 0.56f, h * 0.26f)
            close()
        }
        drawPath(leftEar, color = Color(0xFFEA580C))
        drawPath(rightEar, color = Color(0xFFEA580C))
        // Fox head
        drawOval(
            color = Color(0xFFF97316),
            topLeft = Offset(w * 0.24f, h * 0.24f),
            size = Size(w * 0.48f, h * 0.40f)
        )
        // White muzzle cheeks
        drawOval(
            color = Color(0xFFFFFBEB),
            topLeft = Offset(w * 0.28f, h * 0.44f),
            size = Size(w * 0.40f, h * 0.22f)
        )
        // Smiling happy eyes
        drawArc(
            color = Color(0xFF1F2937),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(w * 0.34f, h * 0.37f),
            size = Size(w * 0.09f, h * 0.06f),
            style = Stroke(width = w * 0.024f, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color(0xFF1F2937),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(w * 0.53f, h * 0.37f),
            size = Size(w * 0.09f, h * 0.06f),
            style = Stroke(width = w * 0.024f, cap = StrokeCap.Round)
        )
        // Nose
        drawCircle(color = Color(0xFF1F2937), radius = w * 0.028f, center = Offset(w * 0.48f, h * 0.52f))
        // Waving right paw
        drawLine(
            color = Color(0xFFEA580C),
            start = Offset(w * 0.68f, h * 0.62f),
            end = Offset(w * 0.85f, h * 0.40f),
            strokeWidth = w * 0.11f,
            cap = StrokeCap.Round
        )
        drawCircle(color = Color(0xFFFFEDD5), radius = w * 0.055f, center = Offset(w * 0.86f, h * 0.39f))
    }
}

@Composable
private fun ChatMultiStepReportDialog(
    targetName: String,
    isDark: Boolean,
    onSubmit: (reasonCode: String, details: String) -> Unit,
    onDismiss: () -> Unit
) {
    val cardBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText

    var step by remember { mutableIntStateOf(1) }
    var selectedReason by remember { mutableStateOf(ChatReportReasons.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cardBg,
        title = {
            val titleText = when (step) {
                1 -> stringResource(R.string.report_step1_title)
                2 -> stringResource(R.string.report_step2_title)
                3 -> stringResource(R.string.report_step3_title)
                else -> stringResource(R.string.report_success_title)
            }
            Text(
                text = titleText,
                style = TextStyle(fontFamily = PlusJakartaSansFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = primaryText)
            )
        },
        text = {
            when (step) {
                1 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.report_step1_subtitle, targetName),
                            style = TextStyle(fontFamily = InterFamily, fontSize = 13.5.sp, color = secondaryText),
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        ChatReportReasons.forEach { reason ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedReason = reason }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedReason == reason,
                                    onClick = { selectedReason = reason },
                                    colors = RadioButtonDefaults.colors(selectedColor = TelefamCrimson)
                                )
                                Text(
                                    text = reason.second,
                                    style = TextStyle(fontFamily = InterFamily, fontSize = 14.sp, color = primaryText)
                                )
                            }
                        }
                    }
                }
                2 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.report_step2_subtitle),
                            style = TextStyle(fontFamily = InterFamily, fontSize = 13.5.sp, color = secondaryText)
                        )
                        OutlinedTextField(
                            value = details,
                            onValueChange = { details = it.take(300) },
                            placeholder = { Text(stringResource(R.string.report_details_hint)) },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                3 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.report_step3_reason_label),
                            style = TextStyle(fontFamily = InterFamily, fontSize = 12.5.sp, color = secondaryText)
                        )
                        Text(
                            text = selectedReason.second,
                            style = TextStyle(fontFamily = PlusJakartaSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = TelefamCrimson)
                        )
                        if (details.isNotBlank()) {
                            Text(text = details, style = TextStyle(fontFamily = InterFamily, fontSize = 13.5.sp, color = primaryText))
                        }
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF16A34A), modifier = Modifier.size(54.dp))
                        Text(
                            text = stringResource(R.string.report_success_subtitle),
                            style = TextStyle(fontFamily = InterFamily, fontSize = 14.sp, color = secondaryText),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (step) {
                1, 2 -> Button(onClick = { step += 1 }, colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson)) {
                    Text(stringResource(R.string.report_next), color = TelefamWhite)
                }
                3 -> Button(
                    onClick = {
                        onSubmit(selectedReason.first, details)
                        step = 4
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson)
                ) {
                    Text(stringResource(R.string.report_submit), color = TelefamWhite)
                }
                else -> Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson)) {
                    Text(stringResource(R.string.report_done), color = TelefamWhite)
                }
            }
        },
        dismissButton = {
            when (step) {
                1 -> TextButton(onClick = onDismiss) { Text(stringResource(R.string.profile_cancel), color = secondaryText) }
                2, 3 -> OutlinedButton(onClick = { step -= 1 }) { Text(stringResource(R.string.report_back), color = primaryText) }
                else -> Unit
            }
        }
    )
}

private fun formatMessageClock(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
    return fmt.format(Date(epochSec * 1000L))
}

private fun isSameCalendarDay(aSec: Long, bSec: Long): Boolean {
    val c1 = Calendar.getInstance().apply { timeInMillis = aSec * 1000L }
    val c2 = Calendar.getInstance().apply { timeInMillis = bSec * 1000L }
    return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
        c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
}

private fun formatChatDateHeader(epochSec: Long): String {
    val target = Calendar.getInstance().apply { timeInMillis = epochSec * 1000L }
    val today = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        target.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) -> "Today"
        target.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
        else -> SimpleDateFormat("MMMM d", Locale.getDefault()).format(Date(epochSec * 1000L))
    }
}
