package com.telefam.company.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MarkChatUnread
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telefam.company.app.R
import com.telefam.company.app.chat.ChatConversationUi
import com.telefam.company.app.data.local.TelefamContact
import com.telefam.company.app.ui.contacts.TelefamContactAvatarCircle
import com.telefam.company.app.ui.settings.TelefamWavyCrimsonHeader
import com.telefam.company.app.ui.theme.InterFamily
import com.telefam.company.app.ui.theme.PlusJakartaSansFamily
import com.telefam.company.app.ui.theme.TelefamCrimson
import com.telefam.company.app.ui.theme.TelefamCrimsonBright
import com.telefam.company.app.ui.theme.TelefamDarkBg
import com.telefam.company.app.ui.theme.TelefamDarkEmptyCircle
import com.telefam.company.app.ui.theme.TelefamDarkPill
import com.telefam.company.app.ui.theme.TelefamDarkPillBorder
import com.telefam.company.app.ui.theme.TelefamDarkSurface
import com.telefam.company.app.ui.theme.TelefamDarkTextPrimary
import com.telefam.company.app.ui.theme.TelefamDarkTextSecondary
import com.telefam.company.app.ui.theme.TelefamDividerGray
import com.telefam.company.app.ui.theme.TelefamInkDark
import com.telefam.company.app.ui.theme.TelefamLightEmptyCircle
import com.telefam.company.app.ui.theme.TelefamSlateText
import com.telefam.company.app.ui.theme.TelefamWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TelefamMessageRequestsScreen(
    ownerUserId: String,
    requests: List<ChatConversationUi>,
    isDark: Boolean,
    isWatch: Boolean,
    onOpenRequestChat: (ChatConversationUi) -> Unit,
    onAcceptRequest: (String) -> Unit,
    onDeclineRequest: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val pageBg = if (isDark) TelefamDarkBg else Color(0xFFFAFAFC)
    val cardBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val cardBorder = if (isDark) TelefamDarkPillBorder else Color(0xFFE7E8EC)
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
    val circleBg = if (isDark) TelefamDarkEmptyCircle else TelefamLightEmptyCircle

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        TelefamWavyCrimsonHeader(
            title = stringResource(R.string.requests_title),
            isWatch = isWatch,
            onBack = onBack,
            backTestTag = "requests_back_button",
            rightContent = {
                if (requests.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFB71C1C))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("requests_header_count_badge"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (requests.size > 99) "99+" else requests.size.toString(),
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TelefamWhite
                            )
                        )
                    }
                }
            }
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val contentW = if (maxWidth >= 700.dp) 640.dp else maxWidth
            if (requests.isEmpty()) {
                FolderEmptyState(
                    icon = Icons.Outlined.MarkChatUnread,
                    title = stringResource(R.string.requests_empty_title),
                    subtitle = stringResource(R.string.requests_empty_subtitle),
                    circleBg = circleBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    isWatch = isWatch,
                    testTag = "requests_empty_state"
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        horizontal = if (isWatch) 8.dp else 16.dp,
                        vertical = if (isWatch) 8.dp else 14.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .widthIn(max = contentW)
                        .fillMaxSize()
                        .testTag("requests_list")
                ) {
                    items(requests, key = { it.peerUserId }) { conv ->
                        val contactStub = TelefamContact(
                            userId = conv.peerUserId,
                            displayName = conv.displayName,
                            nickname = conv.nickname,
                            username = conv.username,
                            avatarMediaId = conv.avatarMediaId,
                            avatarLocalFile = conv.avatarLocalFile
                        )
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(role = Role.Button) { onOpenRequestChat(conv) }
                                .testTag("request_card_${conv.peerUserId}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = if (isWatch) 10.dp else 14.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TelefamContactAvatarCircle(
                                        ownerUserId = ownerUserId,
                                        contact = contactStub,
                                        size = if (isWatch) 38.dp else 48.dp,
                                        borderWidth = 0.dp,
                                        borderColor = Color.Transparent,
                                        fontSizeSp = if (isWatch) 14f else 17f
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = conv.effectiveName,
                                                style = TextStyle(
                                                    fontFamily = PlusJakartaSansFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = if (isWatch) 13.5.sp else 15.5.sp,
                                                    color = primaryText
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = formatFolderTime(conv.lastMessageEpochSec),
                                                style = TextStyle(
                                                    fontFamily = InterFamily,
                                                    fontSize = 11.5.sp,
                                                    color = secondaryText
                                                )
                                            )
                                        }
                                        if (conv.username.isNotBlank()) {
                                            Text(
                                                text = conv.username,
                                                style = TextStyle(
                                                    fontFamily = InterFamily,
                                                    fontSize = 12.sp,
                                                    color = secondaryText
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = conv.lastPreview.ifBlank { conv.username },
                                            style = TextStyle(
                                                fontFamily = InterFamily,
                                                fontSize = 13.sp,
                                                color = primaryText.copy(alpha = 0.85f)
                                            ),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onDeclineRequest(conv.peerUserId) },
                                        shape = RoundedCornerShape(22.dp),
                                        border = BorderStroke(1.dp, TelefamCrimson.copy(alpha = 0.45f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TelefamCrimson),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("request_decline_${conv.peerUserId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.requests_decline),
                                            fontFamily = PlusJakartaSansFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.5.sp,
                                            maxLines = 1
                                        )
                                    }
                                    Button(
                                        onClick = { onAcceptRequest(conv.peerUserId) },
                                        shape = RoundedCornerShape(22.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = TelefamCrimsonBright,
                                            contentColor = TelefamWhite
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("request_accept_${conv.peerUserId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.requests_accept),
                                            fontFamily = PlusJakartaSansFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.5.sp,
                                            maxLines = 1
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
}

@Composable
fun TelefamArchivedChatsScreen(
    ownerUserId: String,
    archivedConversations: List<ChatConversationUi>,
    isDark: Boolean,
    isWatch: Boolean,
    onOpenConversation: (ChatConversationUi) -> Unit,
    onUnarchive: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val pageBg = if (isDark) TelefamDarkBg else Color(0xFFFAFAFC)
    val cardBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val cardBorder = if (isDark) TelefamDarkPillBorder else Color(0xFFE7E8EC)
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
    val circleBg = if (isDark) TelefamDarkEmptyCircle else TelefamLightEmptyCircle

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        TelefamWavyCrimsonHeader(
            title = stringResource(R.string.archived_title),
            isWatch = isWatch,
            onBack = onBack,
            backTestTag = "archived_back_button"
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val contentW = if (maxWidth >= 700.dp) 640.dp else maxWidth
            if (archivedConversations.isEmpty()) {
                FolderEmptyState(
                    icon = Icons.Outlined.Archive,
                    title = stringResource(R.string.archived_empty_title),
                    subtitle = stringResource(R.string.archived_empty_subtitle),
                    circleBg = circleBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    isWatch = isWatch,
                    testTag = "archived_empty_state"
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        horizontal = if (isWatch) 8.dp else 16.dp,
                        vertical = if (isWatch) 8.dp else 14.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .widthIn(max = contentW)
                        .fillMaxSize()
                        .testTag("archived_list")
                ) {
                    items(archivedConversations, key = { it.peerUserId }) { conv ->
                        val contactStub = TelefamContact(
                            userId = conv.peerUserId,
                            displayName = conv.displayName,
                            nickname = conv.nickname,
                            username = conv.username,
                            avatarMediaId = conv.avatarMediaId,
                            avatarLocalFile = conv.avatarLocalFile
                        )
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(role = Role.Button) { onOpenConversation(conv) }
                                .testTag("archived_card_${conv.peerUserId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = if (isWatch) 10.dp else 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TelefamContactAvatarCircle(
                                    ownerUserId = ownerUserId,
                                    contact = contactStub,
                                    size = if (isWatch) 38.dp else 48.dp,
                                    borderWidth = 0.dp,
                                    borderColor = Color.Transparent,
                                    fontSizeSp = if (isWatch) 14f else 17f
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = conv.effectiveName,
                                            style = TextStyle(
                                                fontFamily = PlusJakartaSansFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = if (isWatch) 13.5.sp else 15.5.sp,
                                                color = primaryText
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = formatFolderTime(conv.lastMessageEpochSec),
                                            style = TextStyle(
                                                fontFamily = InterFamily,
                                                fontSize = 11.5.sp,
                                                color = secondaryText
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = conv.lastPreview.ifBlank { conv.username },
                                        style = TextStyle(
                                            fontFamily = InterFamily,
                                            fontSize = 13.sp,
                                            color = secondaryText
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { onUnarchive(conv.peerUserId) },
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(1.dp, TelefamCrimson.copy(alpha = 0.35f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TelefamCrimson),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(40.dp)
                                        .testTag("archived_unarchive_${conv.peerUserId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Unarchive,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    if (!isWatch) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.archived_unarchive),
                                            fontFamily = PlusJakartaSansFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.5.sp,
                                            maxLines = 1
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
}

@Composable
fun TelefamLockedChatsScreen(
    ownerUserId: String,
    lockedConversations: List<ChatConversationUi>,
    hasPassword: Boolean,
    isUnlocked: Boolean,
    errorMessage: String?,
    cooldownSeconds: Long,
    isDark: Boolean,
    isWatch: Boolean,
    onCreatePassword: (passcode: String, confirmPasscode: String) -> Unit,
    onUnlock: (passcode: String) -> Unit,
    onLockView: () -> Unit,
    onChangePassword: (current: String, newPass: String, confirmPass: String, onDone: () -> Unit) -> Unit,
    onResetEverything: () -> Unit,
    onOpenConversation: (ChatConversationUi) -> Unit,
    onUnlockChat: (String) -> Unit,
    onClearError: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var showResetDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }

    var createPass by remember { mutableStateOf("") }
    var createConfirm by remember { mutableStateOf("") }
    var createPassVisible by remember { mutableStateOf(false) }

    var unlockPass by remember { mutableStateOf("") }
    var unlockPassVisible by remember { mutableStateOf(false) }

    val pageBg = if (isDark) TelefamDarkBg else Color(0xFFFAFAFC)
    val cardBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val cardBorder = if (isDark) TelefamDarkPillBorder else Color(0xFFE7E8EC)
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
    val circleBg = if (isDark) TelefamDarkEmptyCircle else TelefamLightEmptyCircle

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        TelefamWavyCrimsonHeader(
            title = stringResource(R.string.locked_title),
            isWatch = isWatch,
            onBack = onBack,
            backTestTag = "locked_back_button",
            rightContent = {
                if (hasPassword && isUnlocked) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                onClearError()
                                showChangePasswordDialog = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF7D0006).copy(alpha = 0.78f))
                                .testTag("locked_change_password_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = stringResource(R.string.locked_change_password),
                                tint = TelefamWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                unlockPass = ""
                                onLockView()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF7D0006).copy(alpha = 0.78f))
                                .testTag("locked_relock_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = stringResource(R.string.locked_lock_folder_action),
                                tint = TelefamWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val contentW = if (maxWidth >= 700.dp) 640.dp else maxWidth

            if (!hasPassword) {
                // Create password with confirmation screen
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = if (isWatch) 10.dp else 20.dp, vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.widthIn(max = 440.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(if (isWatch) 14.dp else 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isWatch) 48.dp else 64.dp)
                                    .clip(CircleShape)
                                    .background(circleBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = TelefamCrimson,
                                    modifier = Modifier.size(if (isWatch) 24.dp else 30.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.locked_create_title),
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isWatch) 16.sp else 19.sp,
                                    color = primaryText
                                ),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.locked_create_subtitle),
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = if (isWatch) 11.5.sp else 13.5.sp,
                                    lineHeight = 19.sp,
                                    color = secondaryText
                                ),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(18.dp))

                            PasscodeTextField(
                                value = createPass,
                                onValueChange = {
                                    createPass = it
                                    onClearError()
                                },
                                label = stringResource(R.string.locked_password_hint),
                                visible = createPassVisible,
                                onToggleVisible = { createPassVisible = !createPassVisible },
                                isDark = isDark,
                                imeAction = ImeAction.Next,
                                onDone = {},
                                testTag = "locked_create_password_input"
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            PasscodeTextField(
                                value = createConfirm,
                                onValueChange = {
                                    createConfirm = it
                                    onClearError()
                                },
                                label = stringResource(R.string.locked_confirm_password_hint),
                                visible = createPassVisible,
                                onToggleVisible = { createPassVisible = !createPassVisible },
                                isDark = isDark,
                                imeAction = ImeAction.Done,
                                onDone = { onCreatePassword(createPass, createConfirm) },
                                testTag = "locked_create_confirm_input"
                            )

                            if (!errorMessage.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = errorMessage,
                                    style = TextStyle(
                                        fontFamily = InterFamily,
                                        fontSize = 13.sp,
                                        color = TelefamCrimson
                                    ),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag("locked_error_text")
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))
                            Button(
                                onClick = { onCreatePassword(createPass, createConfirm) },
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TelefamCrimsonBright,
                                    contentColor = TelefamWhite
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("locked_create_submit_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.locked_create_button),
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
            } else if (!isUnlocked) {
                // Unlock prompt with Reset button
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = if (isWatch) 10.dp else 20.dp, vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.widthIn(max = 440.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(if (isWatch) 14.dp else 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isWatch) 48.dp else 64.dp)
                                    .clip(CircleShape)
                                    .background(circleBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = TelefamCrimson,
                                    modifier = Modifier.size(if (isWatch) 24.dp else 30.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.locked_unlock_title),
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isWatch) 16.sp else 19.sp,
                                    color = primaryText
                                ),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.locked_unlock_subtitle),
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = if (isWatch) 11.5.sp else 13.5.sp,
                                    lineHeight = 19.sp,
                                    color = secondaryText
                                ),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(18.dp))

                            PasscodeTextField(
                                value = unlockPass,
                                onValueChange = {
                                    unlockPass = it
                                    onClearError()
                                },
                                label = stringResource(R.string.locked_password_hint),
                                visible = unlockPassVisible,
                                onToggleVisible = { unlockPassVisible = !unlockPassVisible },
                                isDark = isDark,
                                imeAction = ImeAction.Done,
                                onDone = {
                                    if (cooldownSeconds <= 0L) onUnlock(unlockPass)
                                },
                                testTag = "locked_unlock_password_input"
                            )

                            val displayedError = when {
                                cooldownSeconds > 0L -> stringResource(R.string.locked_error_cooldown_fmt, cooldownSeconds)
                                !errorMessage.isNullOrBlank() -> errorMessage
                                else -> null
                            }
                            if (!displayedError.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = displayedError,
                                    style = TextStyle(
                                        fontFamily = InterFamily,
                                        fontSize = 13.sp,
                                        color = TelefamCrimson
                                    ),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag("locked_unlock_error_text")
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))
                            Button(
                                onClick = { onUnlock(unlockPass) },
                                enabled = cooldownSeconds <= 0L,
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TelefamCrimsonBright,
                                    contentColor = TelefamWhite
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("locked_unlock_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.locked_unlock_button),
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            TextButton(
                                onClick = { showResetDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("locked_reset_open_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteForever,
                                    contentDescription = null,
                                    tint = TelefamCrimson,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.locked_reset_action),
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                    color = TelefamCrimson
                                )
                            }
                        }
                    }
                }
            } else {
                // Unlocked Locked Chats list + toolbar actions (Change password / Reset / Lock)
                Column(
                    modifier = Modifier
                        .widthIn(max = contentW)
                        .fillMaxSize()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isWatch) 8.dp else 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onClearError()
                                showChangePasswordDialog = true
                            },
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, cardBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryText),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("locked_toolbar_change_password")
                        ) {
                            Icon(Icons.Rounded.Key, null, modifier = Modifier.size(16.dp), tint = TelefamCrimson)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.locked_change_password),
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { showResetDialog = true },
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, TelefamCrimson.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TelefamCrimson),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("locked_toolbar_reset")
                        ) {
                            Icon(Icons.Rounded.DeleteForever, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.locked_reset_action),
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (lockedConversations.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            FolderEmptyState(
                                icon = Icons.Outlined.LockOpen,
                                title = stringResource(R.string.locked_empty_title),
                                subtitle = stringResource(R.string.locked_empty_subtitle),
                                circleBg = circleBg,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                isWatch = isWatch,
                                testTag = "locked_empty_state"
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                horizontal = if (isWatch) 8.dp else 16.dp,
                                vertical = 6.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("locked_list")
                        ) {
                            items(lockedConversations, key = { it.peerUserId }) { conv ->
                                val contactStub = TelefamContact(
                                    userId = conv.peerUserId,
                                    displayName = conv.displayName,
                                    nickname = conv.nickname,
                                    username = conv.username,
                                    avatarMediaId = conv.avatarMediaId,
                                    avatarLocalFile = conv.avatarLocalFile
                                )
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = cardBg,
                                    border = BorderStroke(1.dp, cardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable(role = Role.Button) { onOpenConversation(conv) }
                                        .testTag("locked_card_${conv.peerUserId}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = if (isWatch) 10.dp else 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TelefamContactAvatarCircle(
                                            ownerUserId = ownerUserId,
                                            contact = contactStub,
                                            size = if (isWatch) 38.dp else 48.dp,
                                            borderWidth = 0.dp,
                                            borderColor = Color.Transparent,
                                            fontSizeSp = if (isWatch) 14f else 17f
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = conv.effectiveName,
                                                    style = TextStyle(
                                                        fontFamily = PlusJakartaSansFamily,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = if (isWatch) 13.5.sp else 15.5.sp,
                                                        color = primaryText
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = formatFolderTime(conv.lastMessageEpochSec),
                                                    style = TextStyle(
                                                        fontFamily = InterFamily,
                                                        fontSize = 11.5.sp,
                                                        color = secondaryText
                                                    )
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = conv.lastPreview.ifBlank { conv.username },
                                                style = TextStyle(
                                                    fontFamily = InterFamily,
                                                    fontSize = 13.sp,
                                                    color = secondaryText
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        OutlinedButton(
                                            onClick = { onUnlockChat(conv.peerUserId) },
                                            shape = RoundedCornerShape(20.dp),
                                            border = BorderStroke(1.dp, TelefamCrimson.copy(alpha = 0.35f)),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TelefamCrimson),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .height(40.dp)
                                                .testTag("locked_unlock_chat_${conv.peerUserId}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LockOpen,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            if (!isWatch) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = stringResource(R.string.locked_unlock_button),
                                                    fontFamily = PlusJakartaSansFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.5.sp,
                                                    maxLines = 1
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
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = if (isDark) TelefamDarkSurface else TelefamWhite,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = null,
                    tint = TelefamCrimson
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.locked_reset_title),
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Bold,
                    color = primaryText
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.locked_reset_warning),
                    fontFamily = InterFamily,
                    fontSize = 14.sp,
                    color = secondaryText
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    modifier = Modifier.testTag("locked_reset_cancel")
                ) {
                    Text(stringResource(R.string.profile_cancel), color = secondaryText)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        unlockPass = ""
                        createPass = ""
                        createConfirm = ""
                        onResetEverything()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TelefamCrimson,
                        contentColor = TelefamWhite
                    ),
                    modifier = Modifier.testTag("locked_reset_confirm")
                ) {
                    Text(stringResource(R.string.locked_reset_confirm))
                }
            }
        )
    }

    if (showChangePasswordDialog) {
        var currentPass by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }
        var confirmNewPass by remember { mutableStateOf("") }
        var fieldsVisible by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                onClearError()
                showChangePasswordDialog = false
            },
            containerColor = if (isDark) TelefamDarkSurface else TelefamWhite,
            title = {
                Text(
                    text = stringResource(R.string.locked_change_password),
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Bold,
                    color = primaryText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PasscodeTextField(
                        value = currentPass,
                        onValueChange = {
                            currentPass = it
                            onClearError()
                        },
                        label = stringResource(R.string.locked_current_password_hint),
                        visible = fieldsVisible,
                        onToggleVisible = { fieldsVisible = !fieldsVisible },
                        isDark = isDark,
                        imeAction = ImeAction.Next,
                        onDone = {},
                        testTag = "locked_change_current_input"
                    )
                    PasscodeTextField(
                        value = newPass,
                        onValueChange = {
                            newPass = it
                            onClearError()
                        },
                        label = stringResource(R.string.locked_new_password_hint),
                        visible = fieldsVisible,
                        onToggleVisible = { fieldsVisible = !fieldsVisible },
                        isDark = isDark,
                        imeAction = ImeAction.Next,
                        onDone = {},
                        testTag = "locked_change_new_input"
                    )
                    PasscodeTextField(
                        value = confirmNewPass,
                        onValueChange = {
                            confirmNewPass = it
                            onClearError()
                        },
                        label = stringResource(R.string.locked_confirm_new_password_hint),
                        visible = fieldsVisible,
                        onToggleVisible = { fieldsVisible = !fieldsVisible },
                        isDark = isDark,
                        imeAction = ImeAction.Done,
                        onDone = {
                            if (cooldownSeconds <= 0L) {
                                onChangePassword(currentPass, newPass, confirmNewPass) {
                                    showChangePasswordDialog = false
                                }
                            }
                        },
                        testTag = "locked_change_confirm_input"
                    )
                    val changeErr = when {
                        cooldownSeconds > 0L -> stringResource(R.string.locked_error_cooldown_fmt, cooldownSeconds)
                        !errorMessage.isNullOrBlank() -> errorMessage
                        else -> null
                    }
                    if (!changeErr.isNullOrBlank()) {
                        Text(
                            text = changeErr,
                            style = TextStyle(fontFamily = InterFamily, fontSize = 12.5.sp, color = TelefamCrimson),
                            modifier = Modifier.testTag("locked_change_error_text")
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onClearError()
                        showChangePasswordDialog = false
                    },
                    modifier = Modifier.testTag("locked_change_cancel")
                ) {
                    Text(stringResource(R.string.profile_cancel), color = secondaryText)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onChangePassword(currentPass, newPass, confirmNewPass) {
                            showChangePasswordDialog = false
                        }
                    },
                    enabled = cooldownSeconds <= 0L,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TelefamCrimsonBright,
                        contentColor = TelefamWhite
                    ),
                    modifier = Modifier.testTag("locked_change_submit")
                ) {
                    Text(stringResource(R.string.locked_save_password_button))
                }
            }
        )
    }
}

@Composable
fun CreatePasscodeToLockDialog(
    errorMessage: String?,
    isDark: Boolean,
    onClearError: () -> Unit,
    onConfirm: (passcode: String, confirmPasscode: String) -> Unit,
    onDismiss: () -> Unit
) {
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isDark) TelefamDarkSurface else TelefamWhite,
        icon = { Icon(Icons.Rounded.Lock, null, tint = TelefamCrimson) },
        title = {
            Text(
                text = stringResource(R.string.locked_create_to_lock_title),
                fontFamily = PlusJakartaSansFamily,
                fontWeight = FontWeight.Bold,
                color = primaryText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.locked_create_to_lock_subtitle),
                    fontFamily = InterFamily,
                    fontSize = 13.5.sp,
                    color = secondaryText
                )
                PasscodeTextField(
                    value = pass,
                    onValueChange = {
                        pass = it
                        onClearError()
                    },
                    label = stringResource(R.string.locked_password_hint),
                    visible = visible,
                    onToggleVisible = { visible = !visible },
                    isDark = isDark,
                    imeAction = ImeAction.Next,
                    onDone = {},
                    testTag = "lock_dialog_pass_input"
                )
                PasscodeTextField(
                    value = confirm,
                    onValueChange = {
                        confirm = it
                        onClearError()
                    },
                    label = stringResource(R.string.locked_confirm_password_hint),
                    visible = visible,
                    onToggleVisible = { visible = !visible },
                    isDark = isDark,
                    imeAction = ImeAction.Done,
                    onDone = { onConfirm(pass, confirm) },
                    testTag = "lock_dialog_confirm_input"
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = TextStyle(fontFamily = InterFamily, fontSize = 12.5.sp, color = TelefamCrimson),
                        modifier = Modifier.testTag("lock_dialog_error_text")
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("lock_dialog_cancel")
            ) {
                Text(stringResource(R.string.profile_cancel), color = secondaryText)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pass, confirm) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TelefamCrimsonBright,
                    contentColor = TelefamWhite
                ),
                modifier = Modifier.testTag("lock_dialog_submit")
            ) {
                Text(stringResource(R.string.locked_create_button))
            }
        }
    )
}

@Composable
private fun PasscodeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    isDark: Boolean,
    imeAction: ImeAction,
    onDone: () -> Unit,
    testTag: String
) {
    val textCol = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val borderCol = if (isDark) TelefamDarkPillBorder else TelefamDividerGray
    val containerCol = if (isDark) TelefamDarkPill else Color(0xFFF9FAFB)

    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.take(32)) },
        singleLine = true,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailingIcon = {
            IconButton(
                onClick = onToggleVisible,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = stringResource(R.string.cd_toggle_password_visibility),
                    tint = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
                )
            }
        },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = textCol,
            unfocusedTextColor = textCol,
            focusedContainerColor = containerCol,
            unfocusedContainerColor = containerCol,
            focusedBorderColor = TelefamCrimson,
            unfocusedBorderColor = borderCol,
            focusedLabelColor = TelefamCrimson,
            unfocusedLabelColor = if (isDark) TelefamDarkTextSecondary else TelefamSlateText,
            cursorColor = TelefamCrimson
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
private fun FolderEmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    circleBg: Color,
    primaryText: Color,
    secondaryText: Color,
    isWatch: Boolean,
    testTag: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (isWatch) 12.dp else 28.dp, vertical = 24.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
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
                    tint = TelefamCrimson,
                    modifier = Modifier.size(if (isWatch) 26.dp else 32.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (isWatch) 16.sp else 19.sp,
                    color = primaryText
                ),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = TextStyle(
                    fontFamily = InterFamily,
                    fontSize = if (isWatch) 12.sp else 14.sp,
                    lineHeight = 20.sp,
                    color = secondaryText
                ),
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun formatFolderTime(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val now = System.currentTimeMillis() / 1000L
    val diff = now - epochSec
    val fmt = if (diff < 86400L) SimpleDateFormat("h:mm a", Locale.getDefault())
    else SimpleDateFormat("MMM d", Locale.getDefault())
    return fmt.format(Date(epochSec * 1000L))
}
