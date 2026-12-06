package com.telefam.company.app.ui.auth

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.telefam.company.app.R
import com.telefam.company.app.auth.VerificationChannel
import com.telefam.company.app.ui.home.TelefamHomeScreen
import com.telefam.company.app.ui.theme.InterFamily
import com.telefam.company.app.ui.theme.PlusJakartaSansFamily
import com.telefam.company.app.ui.theme.TelefamCrimson
import com.telefam.company.app.ui.theme.TelefamEmeraldMid
import com.telefam.company.app.ui.theme.TelefamHintGray
import com.telefam.company.app.ui.theme.TelefamInputBorderGreen
import com.telefam.company.app.ui.theme.TelefamTheme

@Composable
fun TelefamRootScreen(
    viewModel: TelefamAuthViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hostContext = LocalContext.current
    val enforceNoScreenshot = state.step == AuthStep.AUTHENTICATED &&
        (state.privacySettings.whoCanScreenshot == "NOBODY" ||
            (state.activeChatPeer != null && !state.activeChatPeerAllowsScreenshot))

    SideEffect {
        val window = (hostContext as? Activity)?.window
        if (window != null) {
            if (enforceNoScreenshot) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    TelefamTheme(themeMode = state.themeMode) {
        if (!state.isReady) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            )
            return@TelefamTheme
        }

        if (state.step == AuthStep.AUTHENTICATED) {
            TelefamHomeScreen(
                activeTab = state.activeHomeTab,
                themeMode = state.themeMode,
                themePresetId = state.themePresetId,
                bubbleStyleId = state.bubbleStyleId,
                privacySettings = state.privacySettings,
                homeSubDestination = state.homeSubDestination,
                ownerProfile = state.ownerProfile,
                isRefreshingProfile = state.isRefreshingProfile,
                profileStatusMessage = state.profileStatusMessage,
                contacts = state.visibleContacts,
                contactsTab = state.contactsTab,
                contactsSearchQuery = state.contactsSearchQuery,
                isContactsLoadingInitial = state.isContactsLoadingInitial,
                isContactsLoadingMore = state.isContactsLoadingMore,
                contactsHasMore = state.contactsHasMore,
                selectedContactProfile = state.selectedContactProfile,
                contactEdgeSheetTitle = state.contactEdgeSheetTitle,
                contactEdgeUsers = state.contactEdgeUsers,
                isContactEdgeLoading = state.isContactEdgeLoading,
                onSelectTab = viewModel::selectHomeTab,
                onToggleTheme = viewModel::toggleTheme,
                onOpenHomeSubDestination = viewModel::openHomeSubDestination,
                onCloseHomeSubDestination = viewModel::closeHomeSubDestination,
                onSelectThemePreset = viewModel::selectThemePreset,
                onSelectBubbleStyle = viewModel::selectBubbleStyle,
                onUpdatePrivacySettings = viewModel::updatePrivacySettings,
                onRefreshProfile = viewModel::refreshProfile,
                onSaveProfileEdit = viewModel::saveProfileEdit,
                onUploadAvatar = viewModel::uploadCroppedAvatar,
                onAddBackgroundUri = viewModel::addBackgroundPhoto,
                onRemoveBackgroundAt = viewModel::removeBackgroundPhoto,
                onClearProfileStatus = viewModel::clearProfileStatusMessage,
                onShowStatusMessage = viewModel::showStatusMessage,
                onContactsSearchChanged = viewModel::onContactsSearchChanged,
                onSelectContactsTab = viewModel::selectContactsTab,
                onLoadMoreContacts = { viewModel.loadContactsDirectory(reset = false) },
                onOpenContactProfile = viewModel::openContactProfile,
                onCloseContactProfile = viewModel::closeContactProfile,
                onToggleFollowContact = viewModel::toggleFollowContact,
                onSetContactNickname = viewModel::setContactNickname,
                onBlockContact = viewModel::blockContact,
                onSubmitContactReport = viewModel::submitContactReport,
                onOpenContactEdgeList = viewModel::openContactEdgeList,
                onCloseContactEdgeList = viewModel::closeContactEdgeList,
                onBuildProfileShareLink = viewModel::buildProfileShareLink,
                conversations = state.conversations,
                isRefreshingConversations = state.isRefreshingConversations,
                activeChatPeer = state.activeChatPeer,
                chatMessages = state.chatMessages,
                chatInputText = state.chatInputText,
                replyTargetMessage = state.replyTargetMessage,
                editingTargetMessage = state.editingTargetMessage,
                forwardTargetMessage = state.forwardTargetMessage,
                greetingSticker = state.greetingSticker,
                activeChatMutedUntilEpochSec = state.activeChatMutedUntilEpochSec,
                activeChatDisappearingSeconds = state.activeChatDisappearingSeconds,
                activeChatLastSeenLabel = state.activeChatLastSeenLabel,
                activeChatPinnedMessageId = state.activeChatPinnedMessageId,
                activeChatPinnedMessagePreview = state.activeChatPinnedMessagePreview,
                activeChatPeerAllowsCopy = state.activeChatPeerAllowsCopy,
                activeChatPeerAllowsForward = state.activeChatPeerAllowsForward,
                activeChatIsArchived = state.activeChatIsArchived,
                activeChatIsLocked = state.activeChatIsLocked,
                activeChatRequestStatus = state.activeChatRequestStatus,
                reactionEmojiPool = state.reactionEmojiPool,
                activeSafetyNumberFormatted = state.activeSafetyNumberFormatted,
                activeSafetyNumberVerified = state.activeSafetyNumberVerified,
                showStickerSheet = state.showStickerSheet,
                stickerTab = state.stickerTab,
                stickerQuery = state.stickerQuery,
                stickerCategories = state.stickerCategories,
                stickerItems = state.stickerItems,
                isStickersLoading = state.isStickersLoading,
                isStickersLoadingMore = state.isStickersLoadingMore,
                stickersHasMore = state.stickersHasMore,
                previewStickerItem = state.previewStickerItem,
                hasLockedChatsPassword = state.hasLockedChatsPassword,
                isLockedChatsUnlocked = state.isLockedChatsUnlocked,
                lockedChatsError = state.lockedChatsError,
                lockedChatsCooldownSeconds = state.lockedChatsCooldownSeconds,
                pendingLockPeerUserId = state.pendingLockPeerUserId,
                onRefreshConversations = viewModel::refreshConversations,
                onOpenChat = viewModel::openChat,
                onOpenConversation = viewModel::openChatFromConversation,
                onOpenConversationFromFolder = viewModel::openChatFromConversation,
                onCloseChat = viewModel::closeChat,
                onChatInputChanged = viewModel::onChatInputChanged,
                onSetReplyTarget = viewModel::setReplyTarget,
                onStartEditingMessage = viewModel::startEditingMessage,
                onCancelEditingMessage = viewModel::cancelEditingMessage,
                onToggleMessageReaction = viewModel::toggleMessageReaction,
                onTogglePinMessage = viewModel::togglePinMessage,
                onOpenForwardPicker = viewModel::openForwardPicker,
                onDismissForwardPicker = viewModel::dismissForwardPicker,
                onForwardMessageToPeers = viewModel::forwardMessageToPeers,
                onDeleteMessageForMe = viewModel::deleteMessageForMe,
                onDeleteMessageForEveryone = viewModel::deleteMessageForEveryone,
                onSendChatText = viewModel::sendCurrentTextMessage,
                onSendGreeting = viewModel::sendGreetingSticker,
                onOpenStickerSheet = viewModel::openStickerSheet,
                onCloseStickerSheet = viewModel::closeStickerSheet,
                onSelectStickerTab = viewModel::selectStickerTab,
                onStickerQueryChanged = viewModel::onStickerQueryChanged,
                onLoadMoreStickers = viewModel::loadMoreStickers,
                onPreviewSticker = viewModel::openStickerPreview,
                onDismissStickerPreview = viewModel::dismissStickerPreview,
                onSendStickerConfirmed = viewModel::sendStickerItem,
                onSelectChatMuteUntil = viewModel::updateActiveChatMute,
                onSelectChatDisappearing = viewModel::updateActiveChatDisappearing,
                onRefreshSafetyNumber = viewModel::refreshActiveSafetyNumber,
                onMarkSafetyNumberVerified = viewModel::markActiveSafetyNumberVerified,
                onBlockChatPeer = viewModel::blockActiveChatPeer,
                onRespondMessageRequest = { peerId, accept ->
                    val toast = hostContext.getString(
                        if (accept) R.string.requests_accepted_toast else R.string.requests_declined_toast
                    )
                    viewModel.respondToMessageRequest(peerId, accept, toast)
                },
                onSetConversationArchived = { peerId, archived ->
                    val toast = hostContext.getString(
                        if (archived) R.string.archived_moved_toast else R.string.archived_restored_toast
                    )
                    viewModel.setConversationArchived(peerId, archived, toast)
                },
                onRequestLockChat = { peerId ->
                    val toast = hostContext.getString(R.string.locked_moved_toast)
                    viewModel.requestLockChat(peerId, toast)
                },
                onUnlockSingleChat = { peerId ->
                    val toast = hostContext.getString(R.string.locked_unlocked_toast)
                    viewModel.unlockSingleChat(peerId, toast)
                },
                onCreateLockedChatsPassword = { pass, confirm ->
                    val toast = hostContext.getString(R.string.locked_moved_toast)
                    viewModel.createLockedChatsPassword(pass, confirm, toast)
                },
                onUnlockLockedChats = viewModel::unlockLockedChats,
                onLockLockedChatsView = viewModel::lockLockedChatsView,
                onChangeLockedChatsPassword = { curr, newP, confP, onDone ->
                    val toast = hostContext.getString(R.string.locked_password_changed_toast)
                    viewModel.changeLockedChatsPassword(curr, newP, confP, toast, onDone)
                },
                onResetLockedChatsEverything = {
                    val toast = hostContext.getString(R.string.locked_reset_done_toast)
                    viewModel.resetLockedChatsEverything(toast)
                },
                onClearLockedChatsError = viewModel::clearLockedChatsError,
                onDismissPendingLock = viewModel::dismissPendingLock,
                modifier = modifier
            )
        } else {
            TelefamAuthScreen(
                state = state,
                viewModel = viewModel,
                modifier = modifier
            )
        }
    }
}

@Composable
fun TelefamAuthScreen(
    state: TelefamAuthUiState,
    viewModel: TelefamAuthViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCountryDialog by remember { mutableStateOf(false) }

    if (state.step == AuthStep.OTP_VERIFY) {
        BackHandler { viewModel.backToInput() }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWatch = maxWidth < 300.dp || maxHeight < 340.dp
            val isExpandedLandscape = maxWidth >= 840.dp && maxWidth > maxHeight
            val cardMaxWidth = when {
                isWatch -> maxWidth - 16.dp
                maxWidth >= 600.dp -> 440.dp
                else -> 390.dp
            }

            TelefamWaveBackground(modifier = Modifier.fillMaxSize())

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (isWatch) 8.dp else 20.dp, vertical = if (isWatch) 8.dp else 16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isExpandedLandscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 960.dp),
                        horizontalArrangement = Arrangement.spacedBy(48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TelefamBrandHeader(
                            logoSize = 100.dp,
                            compact = false,
                            modifier = Modifier.weight(1f)
                        )
                        TelefamCardSwitcher(
                            state = state,
                            viewModel = viewModel,
                            onOpenCountryPicker = { showCountryDialog = true },
                            onGoogleClick = { viewModel.continueWithGoogle(context) },
                            modifier = Modifier
                                .weight(1.1f)
                                .widthIn(max = cardMaxWidth)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = cardMaxWidth),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.height(if (isWatch) 4.dp else 10.dp))
                        TelefamBrandHeader(
                            logoSize = if (isWatch) 56.dp else 84.dp,
                            compact = isWatch
                        )
                        Spacer(modifier = Modifier.height(if (isWatch) 6.dp else 12.dp))
                        TelefamCardSwitcher(
                            state = state,
                            viewModel = viewModel,
                            onOpenCountryPicker = { showCountryDialog = true },
                            onGoogleClick = { viewModel.continueWithGoogle(context) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(if (isWatch) 12.dp else 32.dp))
                    }
                }
            }
        }
    }

    if (showCountryDialog) {
        CountryPickerDialog(
            selected = state.selectedCountry,
            onSelect = {
                viewModel.selectCountry(it)
                showCountryDialog = false
            },
            onDismiss = { showCountryDialog = false }
        )
    }
}

@Composable
private fun TelefamBrandHeader(
    logoSize: Dp,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TelefamLogoCircle(size = logoSize)
        Spacer(modifier = Modifier.height(if (compact) 6.dp else 12.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = if (compact) {
                MaterialTheme.typography.headlineSmall
            } else {
                MaterialTheme.typography.displaySmall
            },
            color = TelefamCrimson,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.brand_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TelefamCardSwitcher(
    state: TelefamAuthUiState,
    viewModel: TelefamAuthViewModel,
    onOpenCountryPicker: () -> Unit,
    onGoogleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TelefamGlowingShieldCard(modifier = modifier) {
        AnimatedContent(
            targetState = state.step,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "telefam_auth_step"
        ) { step ->
            when (step) {
                AuthStep.OTP_VERIFY -> OtpVerifyCardContent(
                    state = state,
                    formatCountdown = viewModel::formatCountdown,
                    onOtpChange = viewModel::onOtpChanged,
                    onVerifyOtp = viewModel::verifyOtp,
                    onResendOtp = viewModel::resendOtp,
                    onChangeTarget = viewModel::backToInput
                )

                else -> AuthInputCardContent(
                    state = state,
                    onOpenCountryPicker = onOpenCountryPicker,
                    onPhoneChange = viewModel::onPhoneChanged,
                    onEmailChange = viewModel::onEmailChanged,
                    onSendOtp = viewModel::sendOtp,
                    onGoogleClick = onGoogleClick,
                    onToggleChannel = viewModel::toggleInputChannel
                )
            }
        }
    }
}

@Composable
private fun AuthInputCardContent(
    state: TelefamAuthUiState,
    onOpenCountryPicker: () -> Unit,
    onPhoneChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onSendOtp: () -> Unit,
    onGoogleClick: () -> Unit,
    onToggleChannel: () -> Unit
) {
    val isPhone = state.channel == VerificationChannel.PHONE
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dividerColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(if (isPhone) R.string.auth_phone_title else R.string.auth_email_title),
            style = MaterialTheme.typography.headlineSmall,
            color = TelefamCrimson,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(if (isPhone) R.string.auth_phone_subtitle else R.string.auth_email_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = mutedColor,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.2.dp, TelefamInputBorderGreen, RoundedCornerShape(12.dp))
                .background(surfaceColor),
            contentAlignment = Alignment.CenterStart
        ) {
            if (isPhone) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .height(52.dp)
                            .clickable(role = Role.Button, onClick = onOpenCountryPicker)
                            .padding(start = 12.dp, end = 6.dp)
                            .testTag("country_code_selector"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.selectedCountry.flagEmoji,
                            fontSize = 18.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = state.selectedCountry.dialCode,
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                color = onSurfaceColor
                            )
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = stringResource(R.string.cd_country_selector),
                            tint = onSurfaceColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(dividerColor)
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (state.phoneInput.isEmpty()) {
                            Text(
                                text = stringResource(R.string.auth_phone_hint),
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 15.sp,
                                    color = TelefamHintGray
                                )
                            )
                        }
                        BasicTextField(
                            value = state.phoneInput,
                            onValueChange = onPhoneChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                color = onSurfaceColor
                            ),
                            cursorBrush = SolidColor(TelefamCrimson),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { onSendOtp() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("phone_number_input")
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Email,
                        contentDescription = null,
                        tint = TelefamInputBorderGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (state.emailInput.isEmpty()) {
                            Text(
                                text = stringResource(R.string.auth_email_hint),
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 15.sp,
                                    color = TelefamHintGray
                                )
                            )
                        }
                        BasicTextField(
                            value = state.emailInput,
                            onValueChange = onEmailChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                color = onSurfaceColor
                            ),
                            cursorBrush = SolidColor(TelefamCrimson),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { onSendOtp() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("email_address_input")
                        )
                    }
                }
            }
        }

        if (!state.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("auth_error_text")
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        TelefamPrimaryButton(
            text = stringResource(R.string.auth_send_otp),
            isLoading = state.isLoading,
            enabled = if (isPhone) state.phoneInput.isNotBlank() else state.emailInput.isNotBlank(),
            testTag = "send_otp_button",
            onClick = onSendOtp
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 1.dp,
                color = dividerColor
            )
            Text(
                text = stringResource(R.string.auth_or),
                style = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = onSurfaceColor
                ),
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 1.dp,
                color = dividerColor
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            onClick = onGoogleClick,
            enabled = !state.isLoading,
            shape = RoundedCornerShape(14.dp),
            color = surfaceColor,
            border = BorderStroke(1.dp, dividerColor),
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("google_signin_button")
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GoogleGLogoCanvas()
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.auth_continue_google),
                    style = TextStyle(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = onSurfaceColor
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(
                if (isPhone) R.string.auth_use_email_instead else R.string.auth_use_phone_instead
            ),
            style = TextStyle(
                fontFamily = PlusJakartaSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = TelefamCrimson
            ),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = !state.isLoading, onClick = onToggleChannel)
                .minimumInteractiveComponentSize()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("toggle_channel_button")
        )
    }
}

@Composable
private fun OtpVerifyCardContent(
    state: TelefamAuthUiState,
    formatCountdown: (Long) -> String,
    onOtpChange: (String) -> Unit,
    onVerifyOtp: () -> Unit,
    onResendOtp: () -> Unit,
    onChangeTarget: () -> Unit
) {
    val countdownText = formatCountdown(state.cooldownRemainingSeconds)
    val totalWindowText = formatCountdown(state.lastCooldownTotalSeconds)
    val canResend = state.cooldownRemainingSeconds <= 0L && !state.isLoading
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.otp_title),
            style = MaterialTheme.typography.headlineSmall,
            color = TelefamCrimson,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.otp_subtitle_prefix),
            style = MaterialTheme.typography.bodySmall,
            color = mutedColor,
            textAlign = TextAlign.Center
        )
        Text(
            text = state.lastSentTargetFormatted.ifBlank { state.maskedTarget },
            style = TextStyle(
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                color = onSurfaceColor
            ),
            textAlign = TextAlign.Center
        )

        if (state.channel == VerificationChannel.EMAIL) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.otp_email_link_hint),
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        BasicTextField(
            value = state.otpDigits,
            onValueChange = onOtpChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = {
                if (state.otpDigits.length == 6) onVerifyOtp()
            }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("otp_code_input"),
            decorationBox = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    repeat(6) { index ->
                        val ch = state.otpDigits.getOrNull(index)
                        val isFocused = index == state.otpDigits.length.coerceAtMost(5)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isFocused) 1.6.dp else 1.dp,
                                    color = TelefamInputBorderGreen,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .background(surfaceColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ch?.toString() ?: "\u2022",
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (ch != null) 20.sp else 22.sp,
                                    color = if (ch != null) onSurfaceColor else TelefamHintGray
                                )
                            )
                        }
                    }
                }
            }
        )

        if (!state.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("otp_error_text")
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        TelefamPrimaryButton(
            text = stringResource(R.string.otp_verify_button),
            isLoading = state.isLoading,
            enabled = state.otpDigits.length == 6,
            testTag = "verify_otp_button",
            onClick = onVerifyOtp
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = buildAnnotatedString {
                append(stringResource(R.string.otp_resend_in_prefix))
                append(" ")
                withStyle(SpanStyle(color = TelefamCrimson, fontWeight = FontWeight.Bold)) {
                    append(countdownText)
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = onSurfaceColor,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${stringResource(R.string.otp_after_prefix)} $totalWindowText ${stringResource(R.string.otp_you_can)} ",
                style = MaterialTheme.typography.bodySmall,
                color = onSurfaceColor
            )
            Text(
                text = stringResource(R.string.otp_resend_action),
                style = TextStyle(
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = if (canResend) TelefamCrimson else TelefamCrimson.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = canResend, onClick = onResendOtp)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("resend_otp_button")
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(
                if (state.channel == VerificationChannel.PHONE) {
                    R.string.otp_change_phone
                } else {
                    R.string.otp_change_email
                }
            ),
            style = TextStyle(
                fontFamily = PlusJakartaSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = TelefamCrimson
            ),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = !state.isLoading, onClick = onChangeTarget)
                .minimumInteractiveComponentSize()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("change_identifier_button")
        )
    }
}

@Composable
private fun CountryPickerDialog(
    selected: CountryCodeOption,
    onSelect: (CountryCodeOption) -> Unit,
    onDismiss: () -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = surfaceColor,
        title = {
            Text(
                text = stringResource(R.string.cd_country_selector),
                style = MaterialTheme.typography.titleMedium,
                color = TelefamCrimson
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier.height(300.dp)
            ) {
                items(DefaultCountries) { option ->
                    val isSelected = option.dialCode == selected.dialCode && option.name == selected.name
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) TelefamEmeraldMid.copy(alpha = 0.12f) else surfaceColor)
                            .clickable { onSelect(option) }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = option.flagEmoji, fontSize = 20.sp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = option.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = onSurfaceColor,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = option.dialCode,
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = TelefamCrimson
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = TelefamCrimson)
            }
        }
    )
}
