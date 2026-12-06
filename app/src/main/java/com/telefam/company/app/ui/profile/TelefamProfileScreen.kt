package com.telefam.company.app.ui.profile

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telefam.company.app.R
import com.telefam.company.app.data.local.OwnerProfile
import com.telefam.company.app.media.CropViewportParams
import com.telefam.company.app.media.TelefamImageSanitizer
import com.telefam.company.app.ui.auth.flagEmojiForIso2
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
import com.telefam.company.app.ui.theme.TelefamHeaderRed
import com.telefam.company.app.ui.theme.TelefamInkDark
import com.telefam.company.app.ui.theme.TelefamLightEmptyCircle
import com.telefam.company.app.ui.theme.TelefamSlateText
import com.telefam.company.app.ui.theme.TelefamWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ProfileFeedFilter(val titleRes: Int, val icon: ImageVector) {
    POSTS(R.string.profile_tab_posts, Icons.Outlined.GridView),
    REPOSTS(R.string.profile_tab_reposts, Icons.Outlined.Repeat),
    LOCKED(R.string.profile_tab_locked, Icons.Outlined.Lock),
    SAVED(R.string.profile_tab_saved, Icons.Outlined.BookmarkBorder)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TelefamProfileScreen(
    profile: OwnerProfile?,
    isDark: Boolean,
    isWatch: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onSaveEdit: (displayName: String, username: String, bio: String, countryCode: String, gender: String) -> Unit,
    onUploadAvatar: (Bitmap, CropViewportParams) -> Unit,
    onAddBackgroundUri: (android.net.Uri) -> Unit,
    onRemoveBackgroundAt: (Int) -> Unit,
    onComingSoon: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFilter by remember { mutableStateOf(ProfileFeedFilter.POSTS) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showBgManagerDialog by remember { mutableStateOf(false) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = TelefamImageSanitizer.decodeBitmapForCrop(context, uri)
                if (bmp != null) {
                    pendingCropBitmap = bmp
                }
            }
        }
    }

    val backgroundPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAddBackgroundUri(uri)
        }
    }

    val surfaceBg = if (isDark) TelefamDarkBg else TelefamWhite
    val cardBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
    val pillBorder = if (isDark) TelefamDarkPillBorder else TelefamDividerGray
    val circleTintBg = if (isDark) TelefamDarkEmptyCircle else TelefamLightEmptyCircle

    val displayName = profile?.displayName ?: "Telefam User"
    val username = profile?.username ?: "@telefam"
    val countryCode = profile?.countryCode ?: "KE"
    val bio = profile?.bio.orEmpty()
    val gender = profile?.gender ?: "UNSPECIFIED"

    val bgFiles = profile?.backgroundLocalFiles.orEmpty()
    var activeBgIndex by remember(bgFiles.size) { mutableIntStateOf(0) }

    LaunchedEffect(bgFiles) {
        if (bgFiles.size > 1) {
            while (true) {
                delay(5_000L)
                activeBgIndex = (activeBgIndex + 1) % bgFiles.size
            }
        } else {
            activeBgIndex = 0
        }
    }

    val shareTemplate = stringResource(R.string.profile_share_template, displayName, username)

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .background(surfaceBg)
            .testTag("profile_pull_to_refresh")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            val bannerHeight = if (isWatch) 130.dp else 210.dp
            val avatarSize = if (isWatch) 68.dp else 104.dp
            val horizontalPad = if (isWatch) 10.dp else 18.dp
            val contentWidthCap = if (maxWidth >= 700.dp) 640.dp else maxWidth

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = contentWidthCap)
            ) {
                // Banner + Overlapping Avatar Section
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Top Banner (User backgrounds auto-cycling every 5s or Sunset Mountain illustration)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(bannerHeight)
                    ) {
                        if (bgFiles.isNotEmpty()) {
                            val currentFile = bgFiles.getOrElse(activeBgIndex) { bgFiles.first() }
                            AnimatedContent(
                                targetState = currentFile,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(700)) togetherWith fadeOut(animationSpec = tween(700))
                                },
                                label = "profile_bg_crossfade",
                                modifier = Modifier.fillMaxSize()
                            ) { fileName ->
                                val bgBmp by produceState<ImageBitmap?>(initialValue = null, fileName, profile?.userId) {
                                    val uid = profile?.userId.orEmpty()
                                    value = if (uid.isNotBlank()) {
                                        TelefamImageSanitizer.loadDecryptedImageBitmap(context, uid, fileName)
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
                        } else {
                            DefaultMountainBannerArtwork(modifier = Modifier.fillMaxSize())
                        }

                        // Signature crimson top wave matching reference screenshot
                        TopCrimsonBannerWave(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isWatch) 34.dp else 56.dp)
                                .align(Alignment.TopCenter)
                        )

                        // Bottom-right "Change Background" dark pill button
                        Surface(
                            onClick = { showBgManagerDialog = true },
                            shape = RoundedCornerShape(22.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = horizontalPad, bottom = 14.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("profile_change_background_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CameraAlt,
                                    contentDescription = stringResource(R.string.cd_change_background),
                                    tint = TelefamWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (!isWatch) {
                                    Text(
                                        text = stringResource(R.string.profile_change_background),
                                        style = TextStyle(
                                            fontFamily = PlusJakartaSansFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.5.sp,
                                            lineHeight = 14.sp,
                                            color = TelefamWhite
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Row overlapping bottom edge of banner: Avatar left + Action Pills right
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                top = bannerHeight - (avatarSize * 0.48f),
                                start = horizontalPad,
                                end = horizontalPad
                            ),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Circular Owner Avatar (NO verification badge!) + camera button
                        Box(modifier = Modifier.size(avatarSize)) {
                            TelefamOwnerAvatarCircle(
                                profile = profile,
                                size = avatarSize,
                                borderWidth = 4.dp,
                                borderColor = surfaceBg,
                                fontSizeSp = if (isWatch) 26f else 40f,
                                modifier = Modifier
                                    .shadow(4.dp, CircleShape)
                                    .clickable {
                                        avatarPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("profile_owner_avatar")
                            )

                            Surface(
                                onClick = {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = CircleShape,
                                color = if (isDark) TelefamDarkPill else TelefamWhite,
                                shadowElevation = 4.dp,
                                border = BorderStroke(1.dp, pillBorder),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 2.dp, y = 2.dp)
                                    .size(if (isWatch) 28.dp else 34.dp)
                                    .testTag("profile_avatar_camera_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.CameraAlt,
                                        contentDescription = stringResource(R.string.cd_change_avatar),
                                        tint = primaryText,
                                        modifier = Modifier.size(if (isWatch) 15.dp else 18.dp)
                                    )
                                }
                            }
                        }

                        if (!isWatch) {
                            Spacer(modifier = Modifier.width(10.dp))
                            Row(
                                modifier = Modifier.padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedPillAction(
                                    icon = Icons.Outlined.Edit,
                                    label = stringResource(R.string.profile_edit),
                                    bgColor = cardBg,
                                    borderColor = pillBorder,
                                    textColor = primaryText,
                                    testTag = "profile_edit_button",
                                    onClick = { showEditDialog = true }
                                )
                                OutlinedPillAction(
                                    icon = Icons.Outlined.Settings,
                                    label = stringResource(R.string.profile_settings),
                                    bgColor = cardBg,
                                    borderColor = pillBorder,
                                    textColor = primaryText,
                                    testTag = "profile_settings_button",
                                    onClick = onComingSoon
                                )
                            }
                        }
                    }
                }

                if (isWatch) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPad),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedPillAction(
                            icon = Icons.Outlined.Edit,
                            label = stringResource(R.string.profile_edit),
                            bgColor = cardBg,
                            borderColor = pillBorder,
                            textColor = primaryText,
                            testTag = "profile_edit_button",
                            onClick = { showEditDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedPillAction(
                            icon = Icons.Outlined.Settings,
                            label = stringResource(R.string.profile_settings),
                            bgColor = cardBg,
                            borderColor = pillBorder,
                            textColor = primaryText,
                            testTag = "profile_settings_button",
                            onClick = onComingSoon,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Owner Identity Section (No verification badge!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = displayName,
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isWatch) 18.sp else 23.sp,
                            color = primaryText
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("profile_display_name")
                    )

                    Text(
                        text = username,
                        style = TextStyle(
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = if (isWatch) 13.sp else 15.sp,
                            color = secondaryText
                        ),
                        modifier = Modifier.testTag("profile_username")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Quote / Bio + Country Flag + Optional Gender
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FormatQuote,
                            contentDescription = null,
                            tint = primaryText,
                            modifier = Modifier.size(18.dp)
                        )
                        if (bio.isNotBlank()) {
                            Text(
                                text = bio,
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 14.sp,
                                    color = secondaryText
                                ),
                                modifier = Modifier.weight(1f, fill = false),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = flagEmojiForIso2(countryCode),
                            fontSize = 18.sp,
                            modifier = Modifier.testTag("profile_country_flag")
                        )
                        if (gender != "UNSPECIFIED" && gender.isNotBlank()) {
                            Text(
                                text = "• ${gender.lowercase().replace('_', ' ').replaceFirstChar { it.titlecase() }}",
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 13.sp,
                                    color = secondaryText
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Followers | Following + Crimson Share Profile Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        StatCounterColumn(
                            count = profile?.followersCount ?: 0L,
                            label = stringResource(R.string.profile_followers),
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            onClick = onComingSoon,
                            testTag = "profile_followers_stat",
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(
                            thickness = 1.dp,
                            color = pillBorder,
                            modifier = Modifier.height(34.dp)
                        )
                        StatCounterColumn(
                            count = profile?.followingCount ?: 0L,
                            label = stringResource(R.string.profile_following),
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            onClick = onComingSoon,
                            testTag = "profile_following_stat",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Surface(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareTemplate)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, null))
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = TelefamCrimson,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .height(46.dp)
                            .testTag("profile_share_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = if (isWatch) 12.dp else 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = null,
                                tint = TelefamWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            if (!isWatch) {
                                Text(
                                    text = stringResource(R.string.profile_share),
                                    style = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = TelefamWhite
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Filter Pills Row: Posts, Reposts, Locked, Saved
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProfileFeedFilter.entries.forEach { tab ->
                        val active = tab == selectedFilter
                        Surface(
                            onClick = { selectedFilter = tab },
                            shape = RoundedCornerShape(22.dp),
                            color = if (active) TelefamCrimson else cardBg,
                            border = if (active) null else BorderStroke(1.dp, pillBorder),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("profile_filter_${tab.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = if (active) TelefamWhite else primaryText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(tab.titleRes),
                                    style = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        fontSize = 13.sp,
                                        color = if (active) TelefamWhite else primaryText
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Rounded "Coming soon" Content Card matching screenshot
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, pillBorder.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad)
                        .testTag("profile_feed_coming_soon_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = if (isWatch) 20.dp else 34.dp, horizontal = 20.dp),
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
                                imageVector = selectedFilter.icon,
                                contentDescription = null,
                                tint = TelefamCrimson,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(selectedFilter.titleRes),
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
    }

    if (showEditDialog && profile != null) {
        TelefamEditProfileDialog(
            profile = profile,
            onSave = { name, user, bioText, country, g ->
                onSaveEdit(name, user, bioText, country, g)
                showEditDialog = false
            },
            onDismiss = { showEditDialog = false }
        )
    }

    if (showBgManagerDialog && profile != null) {
        TelefamBackgroundManagerDialog(
            profile = profile,
            onAddClick = {
                backgroundPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onRemoveAt = onRemoveBackgroundAt,
            onDismiss = { showBgManagerDialog = false }
        )
    }

    val cropSrc = pendingCropBitmap
    if (cropSrc != null) {
        TelefamPhotoCropDialog(
            sourceBitmap = cropSrc,
            onConfirm = { params ->
                pendingCropBitmap = null
                onUploadAvatar(cropSrc, params)
            },
            onDismiss = {
                pendingCropBitmap = null
                cropSrc.recycle()
            }
        )
    }
}

@Composable
fun TelefamOwnerAvatarCircle(
    profile: OwnerProfile?,
    size: Dp,
    borderWidth: Dp,
    borderColor: Color,
    fontSizeSp: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val avatarFile = profile?.avatarLocalFile.orEmpty()
    val userId = profile?.userId.orEmpty()

    val avatarBmp by produceState<ImageBitmap?>(initialValue = null, avatarFile, userId) {
        value = if (avatarFile.isNotBlank() && userId.isNotBlank()) {
            TelefamImageSanitizer.loadDecryptedImageBitmap(context, userId, avatarFile)
        } else null
    }

    val initialChar = remember(profile?.displayName) {
        val raw = profile?.displayName?.trim().orEmpty()
        if (raw.isEmpty()) "T"
        else {
            val cp = raw.codePointAt(0)
            String(Character.toChars(cp)).uppercase()
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(TelefamCrimson)
            .border(borderWidth, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (avatarBmp != null) {
            Image(
                bitmap = avatarBmp!!,
                contentDescription = stringResource(R.string.nav_profile),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initialChar,
                style = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSizeSp.sp,
                    color = TelefamWhite
                ),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OutlinedPillAction(
    icon: ImageVector,
    label: String,
    bgColor: Color,
    borderColor: Color,
    textColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .height(44.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = textColor
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatCounterColumn(
    count: Long,
    label: String,
    primaryText: Color,
    secondaryText: Color,
    onClick: () -> Unit,
    testTag: String,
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
            )
        )
    }
}

@Composable
internal fun DefaultMountainBannerArtwork(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Warm golden sunset sky gradient matching reference banner
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFDE68A),
                    Color(0xFFFBBF24),
                    Color(0xFFB45309),
                    Color(0xFF451A03)
                ),
                center = Offset(w * 0.44f, h * 0.48f),
                radius = w * 0.72f
            )
        )

        // Back mountain range
        val backMountain = Path().apply {
            moveTo(0f, h * 0.68f)
            lineTo(w * 0.24f, h * 0.36f)
            lineTo(w * 0.56f, h * 0.52f)
            lineTo(w * 0.80f, h * 0.24f)
            lineTo(w, h * 0.45f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(backMountain, color = Color(0xFF4B423D))

        // Mid mountain ridge
        val midMountain = Path().apply {
            moveTo(0f, h * 0.78f)
            lineTo(w * 0.30f, h * 0.58f)
            lineTo(w * 0.65f, h * 0.82f)
            lineTo(w * 0.90f, h * 0.56f)
            lineTo(w, h * 0.64f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(midMountain, color = Color(0xFF332F2F))

        // Dark foreground mountain base
        val frontMountain = Path().apply {
            moveTo(0f, h * 0.94f)
            lineTo(w * 0.16f, h * 0.70f)
            lineTo(w * 0.44f, h * 0.96f)
            lineTo(w * 0.75f, h * 0.64f)
            lineTo(w, h * 0.85f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(frontMountain, color = Color(0xFF191D26))
    }
}

@Composable
private fun TopCrimsonBannerWave(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val wave = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.55f)
            cubicTo(
                w * 0.72f, h * 1.15f,
                w * 0.36f, h * 0.15f,
                0f, h * 0.72f
            )
            close()
        }
        drawPath(wave, color = TelefamHeaderRed)
    }
}
