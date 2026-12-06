package com.telefam.company.app.ui.contacts

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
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
import com.telefam.company.app.data.local.ContactRelationship
import com.telefam.company.app.data.local.ContactsFilterTab
import com.telefam.company.app.data.local.TelefamContact
import com.telefam.company.app.media.TelefamImageSanitizer
import com.telefam.company.app.ui.theme.InterFamily
import com.telefam.company.app.ui.theme.PlusJakartaSansFamily
import com.telefam.company.app.ui.theme.TelefamCrimson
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

private val ContactAvatarNavy = Color(0xFF1F3E64)
private val ContactAvatarTeal = Color(0xFF1B4D5C)
private val ContactAvatarSlate = Color(0xFF2B3A4B)
private val ContactAvatarCrimson = Color(0xFFB71C1C)

@Composable
fun TelefamContactsScreen(
    ownerUserId: String,
    contacts: List<TelefamContact>,
    activeTab: ContactsFilterTab,
    searchQuery: String,
    isLoadingInitial: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    isDark: Boolean,
    isWatch: Boolean,
    onSearchChanged: (String) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onSelectFilterTab: (ContactsFilterTab) -> Unit,
    onContactClick: (TelefamContact) -> Unit,
    onToggleFollow: (TelefamContact) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bodyBg = if (isDark) TelefamDarkBg else TelefamWhite
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
    val pillBorder = if (isDark) TelefamDarkPillBorder else TelefamDividerGray

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TelefamHeaderRed)
    ) {
        ContactsCrimsonHeader(
            searchQuery = searchQuery,
            activeTab = activeTab,
            isDark = isDark,
            isWatch = isWatch,
            onSearchChanged = onSearchChanged,
            onToggleTheme = onToggleTheme,
            onSelectFilterTab = onSelectFilterTab
        )

        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            shape = RoundedCornerShape(
                topStart = if (isWatch) 18.dp else 26.dp,
                topEnd = if (isWatch) 18.dp else 26.dp
            ),
            color = bodyBg
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                val maxListWidth = if (maxWidth >= 700.dp) 680.dp else maxWidth
                val sectionTitle = when (activeTab) {
                    ContactsFilterTab.ALL -> stringResource(R.string.contacts_tab_all)
                    ContactsFilterTab.SUGGESTIONS -> stringResource(R.string.contacts_tab_suggestions)
                    ContactsFilterTab.FOLLOWERS -> stringResource(R.string.contacts_tab_followers)
                    ContactsFilterTab.FOLLOWING -> stringResource(R.string.contacts_tab_following)
                }.uppercase()

                if (isLoadingInitial && contacts.isEmpty()) {
                    ContactsShimmerSkeletonList(
                        sectionTitle = sectionTitle,
                        isDark = isDark,
                        isWatch = isWatch,
                        secondaryText = secondaryText,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = maxListWidth)
                    )
                } else if (contacts.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = maxListWidth)
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(if (isDark) TelefamDarkEmptyCircle else TelefamLightEmptyCircle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Group,
                                contentDescription = null,
                                tint = TelefamCrimson,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.contacts_empty_title),
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp,
                                color = primaryText
                            ),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.contacts_empty_subtitle),
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = 13.5.sp,
                                color = secondaryText
                            ),
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = maxListWidth)
                            .testTag("contacts_lazy_list"),
                        contentPadding = PaddingValues(
                            start = if (isWatch) 10.dp else 16.dp,
                            end = if (isWatch) 10.dp else 16.dp,
                            top = 18.dp,
                            bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "section_header") {
                            Text(
                                text = sectionTitle,
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.8.sp,
                                    color = secondaryText
                                ),
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }

                        itemsIndexed(
                            items = contacts,
                            key = { _, item -> item.userId }
                        ) { index, contact ->
                            if (index >= contacts.size - 2 && hasMore && !isLoadingMore) {
                                LaunchedEffect(contacts.size, activeTab) {
                                    onLoadMore()
                                }
                            }
                            ContactRowItem(
                                ownerUserId = ownerUserId,
                                contact = contact,
                                isDark = isDark,
                                isWatch = isWatch,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                pillBorder = pillBorder,
                                onRowClick = { onContactClick(contact) },
                                onActionClick = { onToggleFollow(contact) }
                            )
                        }

                        if (isLoadingMore) {
                            items(2) {
                                ContactShimmerSkeletonRow(isDark = isDark, isWatch = isWatch)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactsCrimsonHeader(
    searchQuery: String,
    activeTab: ContactsFilterTab,
    isDark: Boolean,
    isWatch: Boolean,
    onSearchChanged: (String) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onSelectFilterTab: (ContactsFilterTab) -> Unit
) {
    val pillBg = if (isDark) TelefamDarkPill else TelefamWhite
    val pillBorder = if (isDark) TelefamDarkPillBorder else TelefamDividerGray
    val pillTextColor = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val placeholderColor = if (isDark) TelefamDarkTextSecondary else TelefamSlateText

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(TelefamHeaderRed)
            .statusBarsPadding()
            .padding(bottom = if (isWatch) 8.dp else 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (isWatch) 8.dp else 14.dp,
                    vertical = if (isWatch) 6.dp else 10.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(if (isWatch) 40.dp else 46.dp)
                    .clip(RoundedCornerShape(23.dp))
                    .background(pillBg)
                    .border(1.dp, pillBorder, RoundedCornerShape(23.dp))
                    .padding(horizontal = 14.dp)
                    .testTag("contacts_search_input"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    tint = placeholderColor,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.contacts_search_hint),
                            style = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = if (isWatch) 12.5.sp else 14.sp,
                                color = placeholderColor
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChanged,
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = InterFamily,
                            fontSize = if (isWatch) 12.5.sp else 14.sp,
                            color = pillTextColor
                        ),
                        cursorBrush = SolidColor(TelefamCrimson),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchChanged("") },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_search),
                            tint = placeholderColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(if (isWatch) 34.dp else 38.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(pillBg)
                    .border(1.dp, pillBorder, RoundedCornerShape(19.dp))
                    .clickable(role = Role.Switch) { onToggleTheme(isDark) }
                    .padding(horizontal = if (isWatch) 10.dp else 13.dp)
                    .testTag("contacts_theme_toggle"),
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
        }

        // Sub-tabs: All, Suggestions, Followers, Following
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = if (isWatch) 8.dp else 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val tabs = listOf(
                ContactsFilterTab.ALL to R.string.contacts_tab_all,
                ContactsFilterTab.SUGGESTIONS to R.string.contacts_tab_suggestions,
                ContactsFilterTab.FOLLOWERS to R.string.contacts_tab_followers,
                ContactsFilterTab.FOLLOWING to R.string.contacts_tab_following
            )
            tabs.forEach { (tab, titleRes) ->
                val selected = tab == activeTab
                Surface(
                    onClick = { onSelectFilterTab(tab) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) {
                        if (isDark) TelefamDarkSurface else TelefamWhite
                    } else Color.Transparent,
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("contacts_tab_${tab.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(titleRes),
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = if (isWatch) 12.5.sp else 14.sp,
                                color = if (selected) TelefamCrimson else TelefamWhite
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ContactRowItem(
    ownerUserId: String,
    contact: TelefamContact,
    isDark: Boolean,
    isWatch: Boolean,
    primaryText: Color,
    secondaryText: Color,
    pillBorder: Color,
    onRowClick: () -> Unit,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onRowClick)
            .padding(vertical = 4.dp)
            .testTag("contact_row_${contact.userId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TelefamContactAvatarCircle(
            ownerUserId = ownerUserId,
            contact = contact,
            size = if (isWatch) 40.dp else 48.dp,
            borderWidth = 0.dp,
            borderColor = Color.Transparent,
            fontSizeSp = if (isWatch) 14f else 17f
        )

        Spacer(modifier = Modifier.width(if (isWatch) 8.dp else 12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.effectiveName,
                style = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = if (isWatch) 13.5.sp else 15.5.sp,
                    color = primaryText
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = contact.username,
                style = TextStyle(
                    fontFamily = InterFamily,
                    fontSize = if (isWatch) 11.5.sp else 13.5.sp,
                    color = secondaryText
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        TelefamRelationshipButton(
            relationship = contact.relationship,
            isDark = isDark,
            compact = isWatch,
            pillBorder = pillBorder,
            primaryText = primaryText,
            testTag = "contact_follow_btn_${contact.userId}",
            onClick = onActionClick
        )
    }
}

@Composable
internal fun TelefamContactAvatarCircle(
    ownerUserId: String,
    contact: TelefamContact,
    size: Dp,
    borderWidth: Dp,
    borderColor: Color,
    fontSizeSp: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val avatarBmp by produceState<ImageBitmap?>(
        initialValue = null,
        contact.avatarLocalFile,
        ownerUserId
    ) {
        value = if (contact.avatarLocalFile.isNotBlank() && ownerUserId.isNotBlank()) {
            TelefamImageSanitizer.loadDecryptedImageBitmap(context, ownerUserId, contact.avatarLocalFile)
        } else null
    }

    val fallbackBg = remember(contact.avatarTone) {
        when (contact.avatarTone) {
            2 -> ContactAvatarTeal
            3 -> ContactAvatarSlate
            4 -> ContactAvatarCrimson
            else -> ContactAvatarNavy
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(fallbackBg)
            .then(
                if (borderWidth > 0.dp) Modifier.border(borderWidth, borderColor, CircleShape)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (avatarBmp != null) {
            Image(
                bitmap = avatarBmp!!,
                contentDescription = contact.effectiveName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = contact.avatarInitials,
                style = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = fontSizeSp.sp,
                    color = TelefamWhite
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun TelefamRelationshipButton(
    relationship: ContactRelationship,
    isDark: Boolean,
    compact: Boolean,
    pillBorder: Color,
    primaryText: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg: Color
    val fg: Color
    val border: BorderStroke?
    val icon: androidx.compose.ui.graphics.vector.ImageVector
    val labelRes: Int

    when (relationship) {
        ContactRelationship.FRIENDS -> {
            bg = if (isDark) TelefamDarkSurface else TelefamWhite
            fg = TelefamCrimson
            border = BorderStroke(1.dp, TelefamCrimson.copy(alpha = 0.65f))
            icon = Icons.Outlined.Group
            labelRes = R.string.contacts_friends
        }
        ContactRelationship.FOLLOW -> {
            bg = TelefamCrimson
            fg = TelefamWhite
            border = null
            icon = Icons.Outlined.PersonAdd
            labelRes = R.string.contacts_follow
        }
        ContactRelationship.FOLLOW_BACK -> {
            bg = TelefamCrimson
            fg = TelefamWhite
            border = null
            icon = Icons.Outlined.PersonAdd
            labelRes = R.string.contacts_follow_back
        }
        ContactRelationship.FOLLOWING -> {
            bg = if (isDark) TelefamDarkSurface else TelefamWhite
            fg = primaryText
            border = BorderStroke(1.dp, pillBorder)
            icon = Icons.Outlined.Person
            labelRes = R.string.contacts_following
        }
    }

    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(22.dp),
            color = bg,
            border = border,
            modifier = Modifier
                .height(if (compact) 36.dp else 40.dp)
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = if (compact) 11.dp else 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(if (compact) 15.dp else 17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(labelRes),
                    style = TextStyle(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (compact) 12.sp else 13.sp,
                        color = fg
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ContactsShimmerSkeletonList(
    sectionTitle: String,
    isDark: Boolean,
    isWatch: Boolean,
    secondaryText: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(
            horizontal = if (isWatch) 10.dp else 16.dp,
            vertical = 18.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = sectionTitle,
            style = TextStyle(
                fontFamily = PlusJakartaSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 0.8.sp,
                color = secondaryText
            )
        )
        repeat(6) {
            ContactShimmerSkeletonRow(isDark = isDark, isWatch = isWatch)
        }
    }
}

@Composable
private fun ContactShimmerSkeletonRow(isDark: Boolean, isWatch: Boolean) {
    val transition = rememberInfiniteTransition(label = "contacts_shimmer")
    val progress by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    val base = if (isDark) Color(0xFF262626) else Color(0xFFE8ECEF)
    val highlight = if (isDark) Color(0xFF383838) else Color(0xFFF6F8FA)
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(progress - 200f, 0f),
        end = Offset(progress, 120f)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("contacts_skeleton_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (isWatch) 40.dp else 48.dp)
                .clip(CircleShape)
                .background(brush)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(brush)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.36f)
                    .height(11.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(brush)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .width(if (isWatch) 78.dp else 96.dp)
                .height(38.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(brush)
        )
    }
}
