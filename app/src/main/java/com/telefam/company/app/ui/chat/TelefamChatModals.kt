package com.telefam.company.app.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.telefam.company.app.R
import com.telefam.company.app.chat.ChatMessageUi
import com.telefam.company.app.nativecore.TelefamNativeEngine
import com.telefam.company.app.stickers.TelefamImageLoaderProvider
import com.telefam.company.app.ui.theme.InterFamily
import com.telefam.company.app.ui.theme.PlusJakartaSansFamily
import com.telefam.company.app.ui.theme.TelefamCrimson
import com.telefam.company.app.ui.theme.TelefamDarkPill
import com.telefam.company.app.ui.theme.TelefamDarkPillBorder
import com.telefam.company.app.ui.theme.TelefamDarkSurface
import com.telefam.company.app.ui.theme.TelefamDarkTextPrimary
import com.telefam.company.app.ui.theme.TelefamDarkTextSecondary
import com.telefam.company.app.ui.theme.TelefamDividerGray
import com.telefam.company.app.ui.theme.TelefamEmeraldMid
import com.telefam.company.app.ui.theme.TelefamInkDark
import com.telefam.company.app.ui.theme.TelefamLightFieldBg
import com.telefam.company.app.ui.theme.TelefamSlateText
import com.telefam.company.app.ui.theme.TelefamWhite

@Composable
fun VerifyE2eeDialog(
    peerName: String,
    formattedSafetyNumber: String,
    isVerified: Boolean,
    accentColor: Color,
    isDark: Boolean,
    onMarkVerified: () -> Unit,
    onDismiss: () -> Unit
) {
    val cardBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val boxBg = if (isDark) TelefamDarkPill else TelefamLightFieldBg
    val border = if (isDark) TelefamDarkPillBorder else TelefamDividerGray
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cardBg,
        modifier = Modifier.testTag("verify_e2ee_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                }
                Text(
                    text = stringResource(R.string.chat_verify_title),
                    style = TextStyle(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = primaryText
                    )
                )
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.chat_verify_subtitle, peerName),
                    style = TextStyle(fontFamily = InterFamily, fontSize = 13.sp, lineHeight = 18.sp, color = secondaryText),
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = boxBg,
                    border = BorderStroke(1.dp, border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (formattedSafetyNumber.isBlank()) {
                        Text(
                            text = stringResource(R.string.chat_verify_unavailable),
                            style = TextStyle(fontFamily = InterFamily, fontSize = 13.sp, color = secondaryText),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(18.dp)
                        )
                    } else {
                        Text(
                            text = formattedSafetyNumber,
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                lineHeight = 25.sp,
                                letterSpacing = 1.sp,
                                color = primaryText
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .padding(16.dp)
                                .testTag("safety_number_digits_text")
                        )
                    }
                }

                if (formattedSafetyNumber.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isVerified) Icons.Rounded.VerifiedUser else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (isVerified) TelefamEmeraldMid else secondaryText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(
                                if (isVerified) R.string.chat_verify_verified_badge else R.string.chat_verify_unverified_badge
                            ),
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = if (isVerified) TelefamEmeraldMid else secondaryText
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (formattedSafetyNumber.isNotBlank() && !isVerified) {
                Button(
                    onClick = onMarkVerified,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    modifier = Modifier.testTag("mark_e2ee_verified_button")
                ) {
                    Text(stringResource(R.string.chat_verify_mark_button), color = TelefamWhite)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.report_done), color = accentColor)
                }
            }
        },
        dismissButton = {
            if (formattedSafetyNumber.isNotBlank() && !isVerified) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.profile_cancel), color = secondaryText)
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaLinksDocsSheet(
    messages: List<ChatMessageUi>,
    accentColor: Color,
    isDark: Boolean,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val pillBg = if (isDark) TelefamDarkPill else TelefamLightFieldBg
    val border = if (isDark) TelefamDarkPillBorder else TelefamDividerGray
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
    val context = LocalContext.current
    val imageLoader = remember(context) { TelefamImageLoaderProvider.get(context) }

    var selectedTab by remember { mutableIntStateOf(0) }
    val mediaItems = remember(messages) {
        messages.filter { it.mediaUrl.isNotBlank() }
    }
    val links = remember(messages) {
        messages.flatMap { msg ->
            if (msg.text.isBlank()) emptyList()
            else TelefamNativeEngine.nativeExtractHttpsLinksJoined(msg.text)
                .split('\n')
                .filter { it.isNotBlank() }
        }.distinct()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        modifier = Modifier.testTag("media_links_docs_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 500.dp)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = stringResource(R.string.chat_history_title),
                style = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = primaryText
                )
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    R.string.chat_history_tab_media,
                    R.string.chat_history_tab_links,
                    R.string.chat_history_tab_docs
                )
                tabs.forEachIndexed { idx, labelRes ->
                    val active = selectedTab == idx
                    Surface(
                        onClick = { selectedTab = idx },
                        shape = RoundedCornerShape(16.dp),
                        color = if (active) accentColor else pillBg,
                        border = if (active) null else BorderStroke(1.dp, border),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .testTag("history_tab_$idx")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(labelRes),
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = if (active) TelefamWhite else primaryText
                                )
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            when (selectedTab) {
                0 -> {
                    if (mediaItems.isEmpty()) {
                        EmptyHistoryLabel(secondaryText)
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(bottom = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(mediaItems, key = { it.messageId }) { msg ->
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(msg.previewUrl.ifBlank { msg.mediaUrl })
                                        .crossfade(true)
                                        .build(),
                                    imageLoader = imageLoader,
                                    contentDescription = msg.mediaTitle,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(pillBg)
                                        .padding(4.dp)
                                )
                            }
                        }
                    }
                }
                1 -> {
                    if (links.isEmpty()) {
                        EmptyHistoryLabel(secondaryText)
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(links) { link ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = pillBg,
                                    border = BorderStroke(1.dp, border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.Link, null, tint = accentColor, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = link,
                                            style = TextStyle(fontFamily = InterFamily, fontSize = 13.sp, color = primaryText),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> EmptyHistoryLabel(secondaryText)
            }
        }
    }
}

@Composable
private fun EmptyHistoryLabel(secondaryText: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.chat_history_empty),
            style = TextStyle(fontFamily = InterFamily, fontSize = 14.sp, color = secondaryText)
        )
    }
}

@Composable
fun MuteDurationDialog(
    currentMutedUntilEpochSec: Long,
    accentColor: Color,
    isDark: Boolean,
    onSelectMuteUntil: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val cardBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
    val nowSec = System.currentTimeMillis() / 1000L

    val options = listOf(
        R.string.chat_mute_unmute to 0L,
        R.string.chat_mute_8h to (nowSec + 8L * 3600L),
        R.string.chat_mute_1w to (nowSec + 7L * 86400L),
        R.string.chat_mute_always to 4_102_444_800L
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cardBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.NotificationsOff, null, tint = accentColor, modifier = Modifier.size(20.dp))
                Text(
                    text = stringResource(R.string.chat_mute_title),
                    style = TextStyle(fontFamily = PlusJakartaSansFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = primaryText)
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { (labelRes, targetSec) ->
                    val isSelected = if (targetSec == 0L) currentMutedUntilEpochSec <= nowSec else currentMutedUntilEpochSec > nowSec && kotlin.math.abs(currentMutedUntilEpochSec - targetSec) < 3600L
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectMuteUntil(targetSec)
                                onDismiss()
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = {
                                onSelectMuteUntil(targetSec)
                                onDismiss()
                            },
                            colors = RadioButtonDefaults.colors(selectedColor = accentColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(labelRes),
                            style = TextStyle(fontFamily = InterFamily, fontSize = 14.5.sp, color = primaryText)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.profile_cancel), color = secondaryText)
            }
        }
    )
}

@Composable
fun DisappearingMessagesDialog(
    currentSeconds: Long,
    accentColor: Color,
    isDark: Boolean,
    onSelectSeconds: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val cardBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText

    val options = listOf(
        R.string.chat_disappearing_off to 0L,
        R.string.chat_disappearing_24h to 86400L,
        R.string.chat_disappearing_7d to 604800L,
        R.string.chat_disappearing_30d to 2592000L
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cardBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Timer, null, tint = accentColor, modifier = Modifier.size(20.dp))
                Text(
                    text = stringResource(R.string.chat_disappearing_title),
                    style = TextStyle(fontFamily = PlusJakartaSansFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = primaryText)
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { (labelRes, sec) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectSeconds(sec)
                                onDismiss()
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = currentSeconds == sec,
                            onClick = {
                                onSelectSeconds(sec)
                                onDismiss()
                            },
                            colors = RadioButtonDefaults.colors(selectedColor = accentColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(labelRes),
                            style = TextStyle(fontFamily = InterFamily, fontSize = 14.5.sp, color = primaryText)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.profile_cancel), color = secondaryText)
            }
        }
    )
}

@Composable
fun ForwardMessageDialog(
    ownerUserId: String,
    candidates: List<com.telefam.company.app.data.local.TelefamContact>,
    accentColor: Color,
    isDark: Boolean,
    onForward: (List<com.telefam.company.app.data.local.TelefamContact>) -> Unit,
    onDismiss: () -> Unit
) {
    val cardBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
    val selectedIds = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cardBg,
        modifier = Modifier.testTag("forward_message_dialog"),
        title = {
            Text(
                text = stringResource(R.string.chat_forward_title),
                style = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = primaryText
                )
            )
        },
        text = {
            if (candidates.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.chat_forward_empty),
                        style = TextStyle(fontFamily = InterFamily, fontSize = 14.sp, color = secondaryText)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(candidates, key = { it.userId }) { contact ->
                        val isChecked = selectedIds[contact.userId] == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedIds[contact.userId] = !isChecked }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                .testTag("forward_candidate_${contact.userId}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            com.telefam.company.app.ui.contacts.TelefamContactAvatarCircle(
                                ownerUserId = ownerUserId,
                                contact = contact,
                                size = 38.dp,
                                borderWidth = 0.dp,
                                borderColor = Color.Transparent,
                                fontSizeSp = 13f
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = contact.effectiveName,
                                    style = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = primaryText
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = contact.username,
                                    style = TextStyle(fontFamily = InterFamily, fontSize = 12.sp, color = secondaryText),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            androidx.compose.material3.Checkbox(
                                checked = isChecked,
                                onCheckedChange = { selectedIds[contact.userId] = it },
                                colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = accentColor)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val selectedContacts = candidates.filter { selectedIds[it.userId] == true }
            Button(
                onClick = { onForward(selectedContacts) },
                enabled = selectedContacts.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                modifier = Modifier.testTag("forward_confirm_button")
            ) {
                Text(
                    text = stringResource(R.string.chat_forward_send, selectedContacts.size),
                    color = TelefamWhite
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.profile_cancel), color = secondaryText)
            }
        }
    )
}

