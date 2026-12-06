package com.telefam.company.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forward
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telefam.company.app.R
import com.telefam.company.app.data.local.PrivacySettingsModel
import com.telefam.company.app.ui.theme.InterFamily
import com.telefam.company.app.ui.theme.PlusJakartaSansFamily
import com.telefam.company.app.ui.theme.TelefamCrimson
import com.telefam.company.app.ui.theme.TelefamDarkBg
import com.telefam.company.app.ui.theme.TelefamDarkPill
import com.telefam.company.app.ui.theme.TelefamDarkPillBorder
import com.telefam.company.app.ui.theme.TelefamDarkSurface
import com.telefam.company.app.ui.theme.TelefamDarkTextPrimary
import com.telefam.company.app.ui.theme.TelefamDarkTextSecondary
import com.telefam.company.app.ui.theme.TelefamDividerGray
import com.telefam.company.app.ui.theme.TelefamInkDark
import com.telefam.company.app.ui.theme.TelefamSlateText
import com.telefam.company.app.ui.theme.TelefamWhite

@Composable
fun TelefamPrivacySettingsScreen(
    settings: PrivacySettingsModel,
    isDark: Boolean,
    isWatch: Boolean,
    onUpdateSettings: (PrivacySettingsModel) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var showSecurityInfoDialog by remember { mutableStateOf(false) }

    val pageBg = if (isDark) TelefamDarkBg else Color(0xFFFAFAFC)
    val cardBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val cardBorder = if (isDark) TelefamDarkPillBorder else Color(0xFFE7E8EC)
    val bannerBg = if (isDark) Color(0xFF28191D) else Color(0xFFF7EEF1)
    val pillBg = if (isDark) Color(0xFF3A181F) else Color(0xFFFDECEF)
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        TelefamWavyCrimsonHeader(
            title = stringResource(R.string.privacy_title),
            isWatch = isWatch,
            onBack = onBack,
            backTestTag = "privacy_back_button",
            rightContent = {
                IconButton(
                    onClick = { showSecurityInfoDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF7D0006).copy(alpha = 0.78f))
                        .testTag("privacy_lock_info_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = stringResource(R.string.privacy_title),
                        tint = TelefamWhite,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val horizontalPad = if (isWatch) 8.dp else 16.dp
            val maxContentW = if (maxWidth >= 700.dp) 640.dp else maxWidth

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = maxContentW)
                    .padding(horizontal = horizontalPad, vertical = if (isWatch) 8.dp else 14.dp),
                verticalArrangement = Arrangement.spacedBy(if (isWatch) 8.dp else 10.dp)
            ) {
                // Intro Banner ("Your Privacy, Your Control") matching reference image
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = bannerBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isWatch) 10.dp else 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        PrivacyShieldGlyph(size = if (isWatch) 36.dp else 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.privacy_banner_title),
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isWatch) 14.sp else 17.sp,
                                    color = primaryText
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.privacy_banner_subtitle),
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = if (isWatch) 11.sp else 13.sp,
                                    lineHeight = if (isWatch) 15.sp else 18.sp,
                                    color = secondaryText
                                )
                            )
                        }
                    }
                }

                // Red Pill Section Header ("Privacy Options")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                listOf(Color(0xFFD6000D), Color(0xFFEA111C))
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = if (isWatch) 7.dp else 9.dp)
                ) {
                    Text(
                        text = stringResource(R.string.privacy_options_header),
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isWatch) 13.sp else 15.sp,
                            color = TelefamWhite
                        )
                    )
                }

                // 1. Who Can Screenshot
                PrivacyAudienceOptionCard(
                    title = stringResource(R.string.privacy_screenshot_title),
                    description = stringResource(R.string.privacy_screenshot_desc),
                    selectedAudience = settings.whoCanScreenshot,
                    iconBadge = { PrivacyRoundedSquareIcon(Color(0xFFFF1A1A), Icons.Rounded.PhotoCamera) },
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    pillBg = pillBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    isDark = isDark,
                    isWatch = isWatch,
                    testTag = "privacy_opt_screenshot",
                    onSelectAudience = { onUpdateSettings(settings.copy(whoCanScreenshot = it)) }
                )

                // 2. Last Seen
                PrivacyAudienceOptionCard(
                    title = stringResource(R.string.privacy_last_seen_title),
                    description = stringResource(R.string.privacy_last_seen_desc),
                    selectedAudience = settings.lastSeen,
                    iconBadge = { PrivacyRoundedSquareIcon(Color(0xFF0E7490), Icons.Rounded.Schedule) },
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    pillBg = pillBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    isDark = isDark,
                    isWatch = isWatch,
                    testTag = "privacy_opt_last_seen",
                    onSelectAudience = { onUpdateSettings(settings.copy(lastSeen = it)) }
                )

                // 3. Online Indicators
                PrivacyAudienceOptionCard(
                    title = stringResource(R.string.privacy_online_title),
                    description = stringResource(R.string.privacy_online_desc),
                    selectedAudience = settings.onlineIndicators,
                    iconBadge = {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00DF00))
                        )
                    },
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    pillBg = pillBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    isDark = isDark,
                    isWatch = isWatch,
                    testTag = "privacy_opt_online",
                    onSelectAudience = { onUpdateSettings(settings.copy(onlineIndicators = it)) }
                )

                // 4. Typing Indicators
                PrivacyAudienceOptionCard(
                    title = stringResource(R.string.privacy_typing_title),
                    description = stringResource(R.string.privacy_typing_desc),
                    selectedAudience = settings.typingIndicators,
                    iconBadge = { PrivacyTypingIcon() },
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    pillBg = pillBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    isDark = isDark,
                    isWatch = isWatch,
                    testTag = "privacy_opt_typing",
                    onSelectAudience = { onUpdateSettings(settings.copy(typingIndicators = it)) }
                )

                // 5. Delivery Status
                PrivacySwitchOptionCard(
                    title = stringResource(R.string.privacy_delivery_title),
                    description = stringResource(R.string.privacy_delivery_desc),
                    checked = settings.deliveryStatus,
                    iconBadge = { PrivacyPlainTintIcon(Color(0xFF0891B2), Icons.Rounded.Check) },
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    isDark = isDark,
                    isWatch = isWatch,
                    testTag = "privacy_opt_delivery_status",
                    onCheckedChange = { onUpdateSettings(settings.copy(deliveryStatus = it)) }
                )

                // 6. Read Receipt
                PrivacySwitchOptionCard(
                    title = stringResource(R.string.privacy_read_receipt_title),
                    description = stringResource(R.string.privacy_read_receipt_desc),
                    checked = settings.readReceipt,
                    iconBadge = { PrivacyPlainTintIcon(Color(0xFF007BFF), Icons.Rounded.DoneAll) },
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    isDark = isDark,
                    isWatch = isWatch,
                    testTag = "privacy_opt_read_receipt",
                    onCheckedChange = { onUpdateSettings(settings.copy(readReceipt = it)) }
                )

                // 7. Forward Message
                PrivacyAudienceOptionCard(
                    title = stringResource(R.string.privacy_forward_title),
                    description = stringResource(R.string.privacy_forward_desc),
                    selectedAudience = settings.forwardMessage,
                    iconBadge = { PrivacyPlainTintIcon(Color(0xFFEE0000), Icons.AutoMirrored.Rounded.Forward) },
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    pillBg = pillBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    isDark = isDark,
                    isWatch = isWatch,
                    testTag = "privacy_opt_forward",
                    onSelectAudience = { onUpdateSettings(settings.copy(forwardMessage = it)) }
                )

                // 8. Copy
                PrivacyAudienceOptionCard(
                    title = stringResource(R.string.privacy_copy_title),
                    description = stringResource(R.string.privacy_copy_desc),
                    selectedAudience = settings.copyMessages,
                    iconBadge = { PrivacyPlainTintIcon(Color(0xFF9300EB), Icons.Rounded.ContentCopy) },
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    pillBg = pillBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    isDark = isDark,
                    isWatch = isWatch,
                    testTag = "privacy_opt_copy",
                    onSelectAudience = { onUpdateSettings(settings.copy(copyMessages = it)) }
                )

                // 9. Save Media
                PrivacyAudienceOptionCard(
                    title = stringResource(R.string.privacy_save_media_title),
                    description = stringResource(R.string.privacy_save_media_desc),
                    selectedAudience = settings.saveMedia,
                    iconBadge = { PrivacyPlainTintIcon(Color(0xFF16A34A), Icons.Rounded.Download) },
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    pillBg = pillBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    isDark = isDark,
                    isWatch = isWatch,
                    testTag = "privacy_opt_save_media",
                    onSelectAudience = { onUpdateSettings(settings.copy(saveMedia = it)) }
                )

                // 10. Message Request
                PrivacySwitchOptionCard(
                    title = stringResource(R.string.privacy_message_request_title),
                    description = stringResource(R.string.privacy_message_request_desc),
                    checked = settings.messageRequest,
                    iconBadge = { PrivacyRoundedSquareIcon(Color(0xFFF97316), Icons.Rounded.Mail) },
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    isDark = isDark,
                    isWatch = isWatch,
                    testTag = "privacy_opt_message_request",
                    onCheckedChange = { onUpdateSettings(settings.copy(messageRequest = it)) }
                )

                // 11. Call
                PrivacyAudienceOptionCard(
                    title = stringResource(R.string.privacy_call_title),
                    description = stringResource(R.string.privacy_call_desc),
                    selectedAudience = settings.callPermission,
                    iconBadge = { PrivacyPlainTintIcon(Color(0xFF16A34A), Icons.Rounded.Call) },
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    pillBg = pillBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    isDark = isDark,
                    isWatch = isWatch,
                    testTag = "privacy_opt_call",
                    onSelectAudience = { onUpdateSettings(settings.copy(callPermission = it)) }
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showSecurityInfoDialog) {
        AlertDialog(
            onDismissRequest = { showSecurityInfoDialog = false },
            containerColor = cardBg,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = TelefamCrimson
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.privacy_banner_title),
                    style = TextStyle(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = primaryText
                    )
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.privacy_shield_active),
                    style = TextStyle(
                        fontFamily = InterFamily,
                        fontSize = 14.sp,
                        color = secondaryText
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { showSecurityInfoDialog = false }) {
                    Text(
                        text = stringResource(R.string.report_done),
                        color = TelefamCrimson,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }
}

@Composable
private fun PrivacyAudienceOptionCard(
    title: String,
    description: String,
    selectedAudience: String,
    iconBadge: @Composable () -> Unit,
    cardBg: Color,
    cardBorder: Color,
    pillBg: Color,
    primaryText: Color,
    secondaryText: Color,
    isDark: Boolean,
    isWatch: Boolean,
    testTag: String,
    onSelectAudience: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val normalized = if (selectedAudience.uppercase() == "NOBODY") "NOBODY" else "ANYONE"
    val label = stringResource(
        if (normalized == "NOBODY") R.string.privacy_audience_nobody else R.string.privacy_audience_anyone
    )
    val menuBg = if (isDark) TelefamDarkPill else TelefamWhite

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isWatch) 10.dp else 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isWatch) {
                iconBadge()
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = TextStyle(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (isWatch) 13.sp else 15.5.sp,
                        color = primaryText
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = TextStyle(
                        fontFamily = InterFamily,
                        fontSize = if (isWatch) 10.5.sp else 12.5.sp,
                        lineHeight = if (isWatch) 14.sp else 16.sp,
                        color = secondaryText
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(38.dp)
                        .clip(RoundedCornerShape(19.dp))
                        .background(pillBg)
                        .border(1.dp, TelefamCrimson.copy(alpha = if (isDark) 0.4f else 0.14f), RoundedCornerShape(19.dp))
                        .clickable(role = Role.DropdownList) { expanded = true }
                        .padding(horizontal = 12.dp)
                        .testTag(testTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = label,
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (isWatch) 12.sp else 13.5.sp,
                            color = TelefamCrimson
                        )
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = TelefamCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    containerColor = menuBg
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.privacy_audience_anyone),
                                color = if (normalized == "ANYONE") TelefamCrimson else primaryText,
                                fontWeight = if (normalized == "ANYONE") FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        trailingIcon = if (normalized == "ANYONE") {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = TelefamCrimson,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            expanded = false
                            onSelectAudience("ANYONE")
                        },
                        modifier = Modifier.testTag("${testTag}_anyone")
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.privacy_audience_nobody),
                                color = if (normalized == "NOBODY") TelefamCrimson else primaryText,
                                fontWeight = if (normalized == "NOBODY") FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        trailingIcon = if (normalized == "NOBODY") {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = TelefamCrimson,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            expanded = false
                            onSelectAudience("NOBODY")
                        },
                        modifier = Modifier.testTag("${testTag}_nobody")
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivacySwitchOptionCard(
    title: String,
    description: String,
    checked: Boolean,
    iconBadge: @Composable () -> Unit,
    cardBg: Color,
    cardBorder: Color,
    primaryText: Color,
    secondaryText: Color,
    isDark: Boolean,
    isWatch: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Switch) { onCheckedChange(!checked) }
                .padding(horizontal = if (isWatch) 10.dp else 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isWatch) {
                iconBadge()
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = TextStyle(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (isWatch) 13.sp else 15.5.sp,
                        color = primaryText
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = TextStyle(
                        fontFamily = InterFamily,
                        fontSize = if (isWatch) 10.5.sp else 12.5.sp,
                        lineHeight = if (isWatch) 14.sp else 16.sp,
                        color = secondaryText
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TelefamWhite,
                    checkedTrackColor = Color(0xFFE60012),
                    checkedBorderColor = Color(0xFFE60012),
                    uncheckedThumbColor = TelefamWhite,
                    uncheckedTrackColor = if (isDark) TelefamDarkPillBorder else Color(0xFFC9CDD6),
                    uncheckedBorderColor = if (isDark) TelefamDarkPillBorder else Color(0xFFC9CDD6)
                ),
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun PrivacyShieldGlyph(size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val shield = Path().apply {
                moveTo(w * 0.5f, h * 0.04f)
                lineTo(w * 0.90f, h * 0.20f)
                lineTo(w * 0.90f, h * 0.52f)
                cubicTo(w * 0.90f, h * 0.78f, w * 0.66f, h * 0.92f, w * 0.5f, h * 0.97f)
                cubicTo(w * 0.34f, h * 0.92f, w * 0.10f, h * 0.78f, w * 0.10f, h * 0.52f)
                lineTo(w * 0.10f, h * 0.20f)
                close()
            }
            drawPath(shield, color = Color(0xFFDD0010))
        }
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = TelefamWhite,
            modifier = Modifier.size(size * 0.44f)
        )
    }
}

@Composable
private fun PrivacyRoundedSquareIcon(bg: Color, icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TelefamWhite,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun PrivacyPlainTintIcon(tint: Color, icon: ImageVector) {
    Box(
        modifier = Modifier.size(34.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
private fun PrivacyTypingIcon() {
    Box(
        modifier = Modifier.size(34.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MarkChatUnread,
            contentDescription = null,
            tint = Color(0xFF007BFF),
            modifier = Modifier.size(26.dp)
        )
    }
}
