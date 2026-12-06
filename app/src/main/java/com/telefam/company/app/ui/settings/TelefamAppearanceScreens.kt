package com.telefam.company.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.telefam.company.app.ui.theme.TelefamDarkPillBorder
import com.telefam.company.app.ui.theme.TelefamDarkSurface
import com.telefam.company.app.ui.theme.TelefamDarkTextPrimary
import com.telefam.company.app.ui.theme.TelefamDarkTextSecondary
import com.telefam.company.app.ui.theme.TelefamInkDark
import com.telefam.company.app.ui.theme.TelefamSlateText
import com.telefam.company.app.ui.theme.TelefamWhite

@Composable
fun TelefamThemePickerScreen(
    selectedThemeId: String,
    selectedBubbleId: String,
    privacySettings: PrivacySettingsModel,
    isDark: Boolean,
    isWatch: Boolean,
    onSelectTheme: (String) -> Unit,
    onToggleDarkLight: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var activeCategory by remember { mutableStateOf(ThemeCategory.ALL) }

    val pageBg = if (isDark) TelefamDarkBg else Color(0xFFF6F6F8)
    val chipCardBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val borderCol = if (isDark) TelefamDarkPillBorder else Color(0xFFE3E5EC)
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText

    val visibleThemes = remember(activeCategory) {
        if (activeCategory == ThemeCategory.ALL) {
            TelefamThemePresets
        } else {
            TelefamThemePresets.filter { it.category == activeCategory }
        }
    }
    val currentBubble = remember(selectedBubbleId) { findBubblePreset(selectedBubbleId) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        TelefamWavyCrimsonHeader(
            title = stringResource(R.string.themes_title),
            isWatch = isWatch,
            onBack = onBack,
            backTestTag = "themes_back_button",
            rightContent = {
                IconButton(
                    onClick = { onToggleDarkLight(isDark) },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF7D0006).copy(alpha = 0.78f))
                        .testTag("themes_dark_light_toggle")
                ) {
                    Icon(
                        imageVector = if (isDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                        contentDescription = stringResource(R.string.cd_toggle_theme),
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
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val columns = when {
                isWatch -> 2
                maxWidth >= 900.dp -> 5
                maxWidth >= 600.dp -> 4
                else -> 3
            }
            val gridMaxWidth = if (maxWidth >= 1000.dp) 960.dp else maxWidth
            val hPad = if (isWatch) 8.dp else 12.dp
            val spacing = if (isWatch) 6.dp else 9.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = gridMaxWidth)
            ) {
                // Category Filter Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = hPad, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val categories = listOf(
                        ThemeCategory.ALL to R.string.themes_cat_all,
                        ThemeCategory.LANDSCAPES to R.string.themes_cat_landscapes,
                        ThemeCategory.WILDLIFE to R.string.themes_cat_wildlife,
                        ThemeCategory.ARCHITECTURE to R.string.themes_cat_architecture,
                        ThemeCategory.CLASSIC to R.string.themes_cat_classic
                    )
                    categories.forEach { (cat, labelRes) ->
                        val selected = activeCategory == cat
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(36.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (selected) TelefamCrimson else chipCardBg)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) TelefamCrimson else borderCol,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable(role = Role.Tab) { activeCategory = cat }
                                .padding(horizontal = 14.dp)
                                .testTag("theme_cat_${cat.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = if (selected) TelefamWhite else primaryText
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                // 3-Column Rounded Portrait Theme Gallery matching uploaded screenshots
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(start = hPad, end = hPad, bottom = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("theme_gallery_grid")
                ) {
                    item(span = { GridItemSpan(columns) }) {
                        // Small Live Backdrop + Active Bubble Preview card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (isWatch) 92.dp else 124.dp)
                            ) {
                                TelefamThemeWallpaperCanvas(
                                    presetId = selectedThemeId,
                                    isDark = isDark,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = findThemePreset(selectedThemeId).title,
                                        style = TextStyle(
                                            fontFamily = PlusJakartaSansFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (selectedThemeId == "classic_telefam" && !isDark) TelefamInkDark else TelefamWhite
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (selectedThemeId == "classic_telefam" && !isDark) {
                                                    Color.White.copy(alpha = 0.85f)
                                                } else {
                                                    Color.Black.copy(alpha = 0.42f)
                                                }
                                            )
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        TelefamStyledChatBubble(
                                            bubblePreset = currentBubble,
                                            isOutgoing = false,
                                            text = "Telefam!",
                                            timestamp = "09:40",
                                            isDark = isDark,
                                            compact = true
                                        )
                                        TelefamStyledChatBubble(
                                            bubblePreset = currentBubble,
                                            isOutgoing = true,
                                            text = "Ready!",
                                            timestamp = "09:41",
                                            isDark = isDark,
                                            showDeliveryCheck = privacySettings.deliveryStatus,
                                            showReadCheck = privacySettings.readReceipt,
                                            compact = true
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(visibleThemes, key = { it.id }) { preset ->
                        val isSelected = preset.id == selectedThemeId
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.68f)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (isSelected) 2.6.dp else 0.8.dp,
                                    color = if (isSelected) TelefamCrimson else borderCol.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable(role = Role.Button) { onSelectTheme(preset.id) }
                                .testTag("theme_item_${preset.id}")
                        ) {
                            TelefamThemeWallpaperCanvas(
                                presetId = preset.id,
                                isDark = isDark,
                                modifier = Modifier.fillMaxSize()
                            )

                            // Clean subtle bottom scrim with title
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                                        )
                                    )
                                    .padding(horizontal = 8.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = preset.title,
                                    style = TextStyle(
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = if (isWatch) 10.sp else 11.5.sp,
                                        color = TelefamWhite
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(TelefamCrimson)
                                        .border(1.5.dp, TelefamWhite, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = TelefamWhite,
                                        modifier = Modifier.size(15.dp)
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

@Composable
fun TelefamBubbleStylesScreen(
    selectedBubbleId: String,
    selectedThemeId: String,
    privacySettings: PrivacySettingsModel,
    isDark: Boolean,
    isWatch: Boolean,
    onSelectBubble: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val pageBg = if (isDark) TelefamDarkBg else Color(0xFFF6F6F8)
    val cardBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val cardBorder = if (isDark) TelefamDarkPillBorder else Color(0xFFE3E5EC)
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
    val activeBubble = remember(selectedBubbleId) { findBubblePreset(selectedBubbleId) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        TelefamWavyCrimsonHeader(
            title = stringResource(R.string.bubbles_title),
            isWatch = isWatch,
            onBack = onBack,
            backTestTag = "bubbles_back_button"
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val columns = when {
                isWatch -> 1
                maxWidth >= 840.dp -> 3
                else -> 2
            }
            val gridMaxWidth = if (maxWidth >= 960.dp) 900.dp else maxWidth
            val hPad = if (isWatch) 8.dp else 14.dp

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = hPad, end = hPad, top = 12.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = gridMaxWidth)
                    .testTag("bubble_styles_grid")
            ) {
                // Live small preview over active theme backdrop
                item(span = { GridItemSpan(columns) }) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.bubbles_preview_label),
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isWatch) 13.sp else 15.sp,
                                color = primaryText
                            )
                        )

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                            ) {
                                TelefamThemeWallpaperCanvas(
                                    presetId = selectedThemeId,
                                    isDark = isDark,
                                    modifier = Modifier.matchParentSize()
                                )

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(if (isWatch) 10.dp else 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TelefamStyledChatBubble(
                                        bubblePreset = activeBubble,
                                        isOutgoing = false,
                                        text = stringResource(R.string.bubbles_preview_incoming),
                                        timestamp = "09:40",
                                        isDark = isDark,
                                        modifier = Modifier.align(Alignment.Start)
                                    )
                                    TelefamStyledChatBubble(
                                        bubblePreset = activeBubble,
                                        isOutgoing = true,
                                        text = stringResource(R.string.bubbles_preview_outgoing),
                                        timestamp = "09:41",
                                        isDark = isDark,
                                        showDeliveryCheck = privacySettings.deliveryStatus,
                                        showReadCheck = privacySettings.readReceipt,
                                        modifier = Modifier.align(Alignment.End)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.bubbles_choose_style),
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isWatch) 13.sp else 15.sp,
                                color = primaryText
                            )
                        )
                    }
                }

                // 10 Decorated Bubble Style Cards
                items(TelefamBubblePresets, key = { it.id }) { bubble ->
                    val isSelected = bubble.id == selectedBubbleId
                    Surface(
                        onClick = { onSelectBubble(bubble.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = cardBg,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) TelefamCrimson else cardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bubble_item_${bubble.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(listOf(bubble.outgoingStart, bubble.outgoingEnd))
                                            )
                                            .border(1.dp, bubble.borderColor, CircleShape)
                                    )
                                    Text(
                                        text = bubble.name,
                                        style = TextStyle(
                                            fontFamily = PlusJakartaSansFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = primaryText
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(TelefamCrimson),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = TelefamWhite,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }

                            // Mini two-bubble decoration preview inside each card
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isDark) Color(0xFF14151A) else Color(0xFFF3F4F7))
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    TelefamStyledChatBubble(
                                        bubblePreset = bubble,
                                        isOutgoing = false,
                                        text = "Hey!",
                                        timestamp = "09:40",
                                        isDark = isDark,
                                        compact = true,
                                        modifier = Modifier.align(Alignment.Start)
                                    )
                                    TelefamStyledChatBubble(
                                        bubblePreset = bubble,
                                        isOutgoing = true,
                                        text = "Love it!",
                                        timestamp = "09:41",
                                        isDark = isDark,
                                        compact = true,
                                        modifier = Modifier.align(Alignment.End)
                                    )
                                }
                            }

                            Text(
                                text = bubble.subtitle,
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 11.5.sp,
                                    color = secondaryText
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
