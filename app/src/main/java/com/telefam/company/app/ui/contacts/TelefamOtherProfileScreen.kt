package com.telefam.company.app.ui.contacts

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.telefam.company.app.R
import com.telefam.company.app.data.local.TelefamContact
import com.telefam.company.app.media.TelefamImageSanitizer
import com.telefam.company.app.ui.auth.flagEmojiForIso2
import com.telefam.company.app.ui.profile.DefaultMountainBannerArtwork
import com.telefam.company.app.ui.theme.InterFamily
import com.telefam.company.app.ui.theme.PlusJakartaSansFamily
import com.telefam.company.app.ui.theme.TelefamCrimson
import com.telefam.company.app.ui.theme.TelefamDarkBg
import com.telefam.company.app.ui.theme.TelefamDarkEmptyCircle
import com.telefam.company.app.ui.theme.TelefamDarkPillBorder
import com.telefam.company.app.ui.theme.TelefamDarkSurface
import com.telefam.company.app.ui.theme.TelefamDarkTextPrimary
import com.telefam.company.app.ui.theme.TelefamDarkTextSecondary
import com.telefam.company.app.ui.theme.TelefamDividerGray
import com.telefam.company.app.ui.theme.TelefamInkDark
import com.telefam.company.app.ui.theme.TelefamLightEmptyCircle
import com.telefam.company.app.ui.theme.TelefamSlateText
import com.telefam.company.app.ui.theme.TelefamWhite
import kotlinx.coroutines.delay

private enum class OtherProfileTab(val titleRes: Int) {
    POSTS(R.string.profile_tab_posts),
    REPOSTS(R.string.profile_tab_reposts)
}

private data class ReportReasonOption(
    val code: String,
    val label: String
)

private val ReportReasons = listOf(
    ReportReasonOption("SPAM_BOT", "Spam or bot activity"),
    ReportReasonOption("HARASSMENT", "Harassment or abuse"),
    ReportReasonOption("IMPERSONATION", "Impersonation"),
    ReportReasonOption("INAPPROPRIATE_CONTENT", "Inappropriate content"),
    ReportReasonOption("SCAM_FRAUD", "Scam or fraud"),
    ReportReasonOption("OTHER", "Other")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelefamOtherProfileScreen(
    ownerUserId: String,
    contact: TelefamContact,
    isDark: Boolean,
    isWatch: Boolean,
    edgeSheetTitle: String?,
    edgeSheetUsers: List<TelefamContact>,
    isEdgeSheetLoading: Boolean,
    onBack: () -> Unit,
    onToggleFollow: (TelefamContact) -> Unit,
    onSetNickname: (targetUserId: String, nickname: String) -> Unit,
    onBlockUser: (targetUserId: String) -> Unit,
    onSubmitReport: (targetUserId: String, reason: String, details: String) -> Unit,
    onOpenEdgeList: (targetUserId: String, edgePath: String, title: String) -> Unit,
    onCloseEdgeList: () -> Unit,
    onSelectEdgeContact: (TelefamContact) -> Unit,
    onBuildProfileLink: (username: String) -> String,
    onShowMessage: (String) -> Unit,
    onOpenChat: (TelefamContact) -> Unit,
    onComingSoon: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val surfaceBg = if (isDark) TelefamDarkBg else TelefamWhite
    val cardBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
    val pillBorder = if (isDark) TelefamDarkPillBorder else TelefamDividerGray
    val circleTintBg = if (isDark) TelefamDarkEmptyCircle else TelefamLightEmptyCircle

    var activeTab by remember { mutableStateOf(OtherProfileTab.POSTS) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAvatarLightbox by remember { mutableStateOf(false) }
    var showNicknameDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var showReportWizard by remember { mutableStateOf(false) }

    val bgFiles = contact.backgroundLocalFiles
    val cycleCount = maxOf(bgFiles.size, if (contact.debugBackgroundCount > 1) contact.debugBackgroundCount else 1)
    var activeBgIndex by remember(contact.userId, cycleCount) { mutableIntStateOf(0) }

    LaunchedEffect(contact.userId, cycleCount) {
        if (cycleCount > 1) {
            while (true) {
                delay(5_000L)
                activeBgIndex = (activeBgIndex + 1) % cycleCount
            }
        } else {
            activeBgIndex = 0
        }
    }

    val linkCopiedMsg = stringResource(R.string.profile_link_copied)
    val followersLabel = stringResource(R.string.profile_followers)
    val followingLabel = stringResource(R.string.profile_following)
    val subscribersLabel = stringResource(R.string.profile_subscribers)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceBg)
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        val bannerHeight = if (isWatch) 130.dp else 215.dp
        val avatarSize = if (isWatch) 68.dp else 104.dp
        val horizontalPad = if (isWatch) 10.dp else 18.dp
        val contentWidthCap = if (maxWidth >= 700.dp) 640.dp else maxWidth

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = contentWidthCap)
                .verticalScroll(rememberScrollState())
        ) {
            // Top Banner + Overlapping Avatar Section
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(bannerHeight)
                ) {
                    if (bgFiles.isNotEmpty()) {
                        val currentFile = bgFiles.getOrElse(activeBgIndex % bgFiles.size) { bgFiles.first() }
                        AnimatedContent(
                            targetState = currentFile,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(700)) togetherWith fadeOut(animationSpec = tween(700))
                            },
                            label = "other_profile_bg_crossfade",
                            modifier = Modifier.fillMaxSize()
                        ) { fileName ->
                            val bgBmp by produceState<ImageBitmap?>(initialValue = null, fileName, ownerUserId) {
                                value = if (ownerUserId.isNotBlank()) {
                                    TelefamImageSanitizer.loadDecryptedImageBitmap(context, ownerUserId, fileName)
                                } else null
                            }
                            if (bgBmp != null) {
                                Image(
                                    bitmap = bgBmp!!,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                DefaultMountainBannerArtwork(modifier = Modifier.fillMaxSize())
                            }
                        }
                    } else if (contact.debugBackgroundCount > 1) {
                        AnimatedContent(
                            targetState = activeBgIndex,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(700)) togetherWith fadeOut(animationSpec = tween(700))
                            },
                            label = "other_profile_banner_idx",
                            modifier = Modifier.fillMaxSize()
                        ) { idx ->
                            Box(modifier = Modifier.fillMaxSize()) {
                                DefaultMountainBannerArtwork(modifier = Modifier.fillMaxSize())
                                val tintAlpha = (idx % 3) * 0.14f
                                if (tintAlpha > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xFF4A154B).copy(alpha = tintAlpha))
                                    )
                                }
                            }
                        }
                    } else {
                        DefaultMountainBannerArtwork(modifier = Modifier.fillMaxSize())
                    }

                    // Top Floating Back & 3-Dots Buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = horizontalPad, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onBack,
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.48f),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("other_profile_back_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = stringResource(R.string.cd_back),
                                    tint = TelefamWhite,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        Box {
                            Surface(
                                onClick = { showOverflowMenu = true },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.48f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("other_profile_more_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = stringResource(R.string.cd_more_options),
                                        tint = TelefamWhite,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                containerColor = cardBg
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_give_nickname), color = primaryText) },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = primaryText) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showNicknameDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_item_nickname")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_copy_profile_link), color = primaryText) },
                                    leadingIcon = { Icon(Icons.Rounded.Link, null, tint = primaryText) },
                                    onClick = {
                                        showOverflowMenu = false
                                        val link = onBuildProfileLink(contact.username)
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Telefam Profile", link))
                                        onShowMessage(linkCopiedMsg)
                                    },
                                    modifier = Modifier.testTag("menu_item_copy_link")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_block), color = TelefamCrimson) },
                                    leadingIcon = { Icon(Icons.Rounded.Block, null, tint = TelefamCrimson) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showBlockDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_item_block")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_report), color = TelefamCrimson) },
                                    leadingIcon = { Icon(Icons.Rounded.Flag, null, tint = TelefamCrimson) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showReportWizard = true
                                    },
                                    modifier = Modifier.testTag("menu_item_report")
                                )
                            }
                        }
                    }
                }

                // Overlapping Avatar (clickable to open full-screen profile photo viewer)
                Box(
                    modifier = Modifier
                        .padding(top = bannerHeight - (avatarSize * 0.48f), start = horizontalPad)
                ) {
                    TelefamContactAvatarCircle(
                        ownerUserId = ownerUserId,
                        contact = contact,
                        size = avatarSize,
                        borderWidth = 4.dp,
                        borderColor = surfaceBg,
                        fontSizeSp = if (isWatch) 22f else 34f,
                        modifier = Modifier
                            .shadow(5.dp, CircleShape)
                            .clickable(role = Role.Image) { showAvatarLightbox = true }
                            .testTag("other_profile_avatar")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Name (or custom nickname) + @username + Country Flag & Bio
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = contact.effectiveName,
                    style = TextStyle(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isWatch) 18.sp else 23.sp,
                        color = primaryText
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("other_profile_display_name")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = contact.username,
                        style = TextStyle(
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = if (isWatch) 13.sp else 15.sp,
                            color = secondaryText
                        ),
                        modifier = Modifier.testTag("other_profile_username")
                    )
                    if (contact.nickname.isNotBlank()) {
                        Text(
                            text = "• ${contact.displayName}",
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = 13.sp,
                                color = secondaryText
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (contact.bio.isNotBlank() || contact.countryCode.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = flagEmojiForIso2(contact.countryCode),
                            fontSize = 16.sp
                        )
                        if (contact.bio.isNotBlank()) {
                            Text(
                                text = contact.bio,
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 13.5.sp,
                                    color = secondaryText
                                ),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Centered 3-Column Stats: Followers | Following | Subscribers
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OtherStatColumn(
                    count = contact.followersCount,
                    label = followersLabel,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    testTag = "other_profile_followers_stat",
                    onClick = { onOpenEdgeList(contact.userId, "followers", followersLabel) },
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(
                    thickness = 1.dp,
                    color = pillBorder,
                    modifier = Modifier.height(34.dp)
                )
                OtherStatColumn(
                    count = contact.followingCount,
                    label = followingLabel,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    testTag = "other_profile_following_stat",
                    onClick = { onOpenEdgeList(contact.userId, "following", followingLabel) },
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(
                    thickness = 1.dp,
                    color = pillBorder,
                    modifier = Modifier.height(34.dp)
                )
                OtherStatColumn(
                    count = contact.subscribersCount,
                    label = subscribersLabel,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    testTag = "other_profile_subscribers_stat",
                    onClick = { onOpenEdgeList(contact.userId, "subscribers", subscribersLabel) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 3-Button Action Row: [Relationship] | [Message] | [Subscribe]
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelefamRelationshipButton(
                    relationship = contact.relationship,
                    isDark = isDark,
                    compact = isWatch,
                    pillBorder = pillBorder,
                    primaryText = primaryText,
                    testTag = "other_profile_relationship_button",
                    onClick = { onToggleFollow(contact) }
                )

                Surface(
                    onClick = { onOpenChat(contact) },
                    shape = RoundedCornerShape(22.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, pillBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(if (isWatch) 36.dp else 40.dp)
                        .testTag("other_profile_message_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (isWatch) 12.dp else 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = primaryText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.profile_message),
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = if (isWatch) 12.sp else 13.5.sp,
                                color = primaryText
                            ),
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    onClick = onComingSoon,
                    shape = RoundedCornerShape(22.dp),
                    color = TelefamCrimson,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(if (isWatch) 36.dp else 40.dp)
                        .testTag("other_profile_subscribe_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (isWatch) 12.dp else 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        SubscribeCrownIcon(
                            tint = TelefamWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.profile_subscribe),
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (isWatch) 12.sp else 13.5.sp,
                                color = TelefamWhite
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Posts & Reposts Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OtherProfileTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Surface(
                        onClick = { activeTab = tab },
                        shape = RoundedCornerShape(22.dp),
                        color = if (selected) TelefamCrimson else cardBg,
                        border = if (selected) null else BorderStroke(1.dp, pillBorder),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("other_profile_tab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (tab == OtherProfileTab.POSTS) Icons.Outlined.GridView else Icons.Outlined.Repeat,
                                contentDescription = null,
                                tint = if (selected) TelefamWhite else primaryText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(tab.titleRes),
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 13.5.sp,
                                    color = if (selected) TelefamWhite else primaryText
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Future Posts / Reposts Coming Soon Card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cardBg,
                border = BorderStroke(1.dp, pillBorder.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad)
                    .testTag("other_profile_posts_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = if (isWatch) 20.dp else 36.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(circleTintBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (activeTab == OtherProfileTab.POSTS) Icons.Outlined.GridView else Icons.Outlined.Repeat,
                            contentDescription = null,
                            tint = TelefamCrimson,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(activeTab.titleRes),
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp,
                            color = primaryText
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.coming_soon),
                        style = TextStyle(
                            fontFamily = InterFamily,
                            fontSize = 14.sp,
                            color = secondaryText
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }

    // Full-screen Profile Photo Viewer Lightbox
    if (showAvatarLightbox) {
        Dialog(
            onDismissRequest = { showAvatarLightbox = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { showAvatarLightbox = false }
                    .testTag("avatar_lightbox_dialog"),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = { showAvatarLightbox = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                        .size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = TelefamWhite
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TelefamContactAvatarCircle(
                        ownerUserId = ownerUserId,
                        contact = contact,
                        size = 260.dp,
                        borderWidth = 3.dp,
                        borderColor = TelefamWhite.copy(alpha = 0.3f),
                        fontSizeSp = 76f
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = contact.effectiveName,
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = TelefamWhite
                        )
                    )
                    Text(
                        text = contact.username,
                        style = TextStyle(
                            fontFamily = InterFamily,
                            fontSize = 14.sp,
                            color = TelefamWhite.copy(alpha = 0.72f)
                        )
                    )
                }
            }
        }
    }

    // Give Nickname Dialog
    if (showNicknameDialog) {
        var nickInput by remember(contact.nickname) { mutableStateOf(contact.nickname) }
        AlertDialog(
            onDismissRequest = { showNicknameDialog = false },
            containerColor = cardBg,
            title = {
                Text(
                    text = stringResource(R.string.nickname_dialog_title),
                    style = TextStyle(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = primaryText
                    )
                )
            },
            text = {
                OutlinedTextField(
                    value = nickInput,
                    onValueChange = { nickInput = it.take(40) },
                    label = { Text(stringResource(R.string.nickname_dialog_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("nickname_input_field")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetNickname(contact.userId, nickInput)
                        showNicknameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson),
                    modifier = Modifier.testTag("nickname_save_button")
                ) {
                    Text(stringResource(R.string.nickname_save), color = TelefamWhite)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (contact.nickname.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onSetNickname(contact.userId, "")
                                showNicknameDialog = false
                            }
                        ) {
                            Text(stringResource(R.string.nickname_clear), color = TelefamCrimson)
                        }
                    }
                    TextButton(onClick = { showNicknameDialog = false }) {
                        Text(stringResource(R.string.profile_cancel), color = secondaryText)
                    }
                }
            }
        )
    }

    // Block Confirmation Dialog
    if (showBlockDialog) {
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            containerColor = cardBg,
            title = {
                Text(
                    text = stringResource(R.string.block_dialog_title),
                    style = TextStyle(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TelefamCrimson
                    )
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.block_dialog_message, contact.effectiveName),
                    style = TextStyle(
                        fontFamily = InterFamily,
                        fontSize = 14.sp,
                        color = primaryText
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockDialog = false
                        onBlockUser(contact.userId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson),
                    modifier = Modifier.testTag("block_confirm_button")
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

    // Multi-Step Report Flow Dialog
    if (showReportWizard) {
        MultiStepReportDialog(
            targetName = contact.effectiveName,
            cardBg = cardBg,
            primaryText = primaryText,
            secondaryText = secondaryText,
            onSubmit = { reasonCode, details ->
                onSubmitReport(contact.userId, reasonCode, details)
            },
            onDismiss = { showReportWizard = false }
        )
    }

    // Followers / Following / Subscribers List Modal
    if (edgeSheetTitle != null) {
        AlertDialog(
            onDismissRequest = onCloseEdgeList,
            containerColor = cardBg,
            title = {
                Text(
                    text = edgeSheetTitle,
                    style = TextStyle(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = primaryText
                    )
                )
            },
            text = {
                if (isEdgeSheetLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = TelefamCrimson)
                    }
                } else if (edgeSheetUsers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.edge_list_empty),
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = 14.sp,
                                color = secondaryText
                            ),
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(edgeSheetUsers, key = { it.userId }) { user ->
                            ContactRowItem(
                                ownerUserId = ownerUserId,
                                contact = user,
                                isDark = isDark,
                                isWatch = isWatch,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                pillBorder = pillBorder,
                                onRowClick = {
                                    onCloseEdgeList()
                                    onSelectEdgeContact(user)
                                },
                                onActionClick = { onToggleFollow(user) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onCloseEdgeList) {
                    Text(stringResource(R.string.report_done), color = TelefamCrimson)
                }
            }
        )
    }
}

@Composable
private fun MultiStepReportDialog(
    targetName: String,
    cardBg: Color,
    primaryText: Color,
    secondaryText: Color,
    onSubmit: (reasonCode: String, details: String) -> Unit,
    onDismiss: () -> Unit
) {
    var step by remember { mutableIntStateOf(1) }
    var selectedReason by remember { mutableStateOf(ReportReasons.first()) }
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
                style = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = primaryText
                )
            )
        },
        text = {
            when (step) {
                1 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.report_step1_subtitle, targetName),
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = 13.5.sp,
                                color = secondaryText
                            ),
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        ReportReasons.forEach { reason ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedReason = reason }
                                    .padding(vertical = 4.dp)
                                    .testTag("report_reason_${reason.code.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedReason == reason,
                                    onClick = { selectedReason = reason },
                                    colors = RadioButtonDefaults.colors(selectedColor = TelefamCrimson)
                                )
                                Text(
                                    text = reason.label,
                                    style = TextStyle(
                                        fontFamily = InterFamily,
                                        fontSize = 14.sp,
                                        color = primaryText
                                    )
                                )
                            }
                        }
                    }
                }
                2 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.report_step2_subtitle),
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = 13.5.sp,
                                color = secondaryText
                            )
                        )
                        OutlinedTextField(
                            value = details,
                            onValueChange = { details = it.take(300) },
                            placeholder = { Text(stringResource(R.string.report_details_hint)) },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("report_details_input")
                        )
                    }
                }
                3 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.report_step3_reason_label),
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = 12.5.sp,
                                color = secondaryText
                            )
                        )
                        Text(
                            text = selectedReason.label,
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = TelefamCrimson
                            )
                        )
                        if (details.isNotBlank()) {
                            Text(
                                text = details,
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 13.5.sp,
                                    color = primaryText
                                )
                            )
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
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF16A34A),
                            modifier = Modifier.size(54.dp)
                        )
                        Text(
                            text = stringResource(R.string.report_success_subtitle),
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = 14.sp,
                                color = secondaryText
                            ),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (step) {
                1, 2 -> {
                    Button(
                        onClick = { step += 1 },
                        colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson),
                        modifier = Modifier.testTag("report_next_button")
                    ) {
                        Text(stringResource(R.string.report_next), color = TelefamWhite)
                    }
                }
                3 -> {
                    Button(
                        onClick = {
                            onSubmit(selectedReason.code, details)
                            step = 4
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson),
                        modifier = Modifier.testTag("report_submit_button")
                    ) {
                        Text(stringResource(R.string.report_submit), color = TelefamWhite)
                    }
                }
                else -> {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson),
                        modifier = Modifier.testTag("report_done_button")
                    ) {
                        Text(stringResource(R.string.report_done), color = TelefamWhite)
                    }
                }
            }
        },
        dismissButton = {
            when (step) {
                1 -> TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.profile_cancel), color = secondaryText)
                }
                2, 3 -> OutlinedButton(onClick = { step -= 1 }) {
                    Text(stringResource(R.string.report_back), color = primaryText)
                }
                else -> Unit
            }
        }
    )
}

@Composable
private fun OtherStatColumn(
    count: Long,
    label: String,
    primaryText: Color,
    secondaryText: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            style = TextStyle(
                fontFamily = PlusJakartaSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = primaryText
            )
        )
        Text(
            text = label,
            style = TextStyle(
                fontFamily = InterFamily,
                fontSize = 13.sp,
                color = secondaryText
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SubscribeCrownIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val crown = Path().apply {
            moveTo(w * 0.14f, h * 0.78f)
            lineTo(w * 0.10f, h * 0.30f)
            lineTo(w * 0.33f, h * 0.50f)
            lineTo(w * 0.50f, h * 0.22f)
            lineTo(w * 0.67f, h * 0.50f)
            lineTo(w * 0.90f, h * 0.30f)
            lineTo(w * 0.86f, h * 0.78f)
            close()
        }
        drawPath(
            path = crown,
            color = tint,
            style = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
