package com.telefam.company.app.ui.chat

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.telefam.company.app.R
import com.telefam.company.app.stickers.StickerAtlasItem
import com.telefam.company.app.stickers.StickerAtlasTab
import com.telefam.company.app.stickers.StickerCategoryChip
import com.telefam.company.app.stickers.TelefamImageLoaderProvider
import com.telefam.company.app.ui.settings.TelefamBubblePreset
import com.telefam.company.app.ui.theme.InterFamily
import com.telefam.company.app.ui.theme.PlusJakartaSansFamily
import com.telefam.company.app.ui.theme.TelefamDarkBg
import com.telefam.company.app.ui.theme.TelefamDarkPill
import com.telefam.company.app.ui.theme.TelefamDarkPillBorder
import com.telefam.company.app.ui.theme.TelefamDarkSurface
import com.telefam.company.app.ui.theme.TelefamDarkTextPrimary
import com.telefam.company.app.ui.theme.TelefamDarkTextSecondary
import com.telefam.company.app.ui.theme.TelefamDividerGray
import com.telefam.company.app.ui.theme.TelefamInkDark
import com.telefam.company.app.ui.theme.TelefamLightFieldBg
import com.telefam.company.app.ui.theme.TelefamSlateText
import com.telefam.company.app.ui.theme.TelefamWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelefamStickerSheet(
    activeTab: StickerAtlasTab,
    query: String,
    categories: List<StickerCategoryChip>,
    items: List<StickerAtlasItem>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    previewItem: StickerAtlasItem?,
    bubblePreset: TelefamBubblePreset,
    isDark: Boolean,
    isWatch: Boolean,
    onSelectTab: (StickerAtlasTab) -> Unit,
    onQueryChanged: (String) -> Unit,
    onLoadMore: () -> Unit,
    onPreviewItem: (StickerAtlasItem) -> Unit,
    onDismissPreview: () -> Unit,
    onSendConfirmed: (StickerAtlasItem) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (isDark) TelefamDarkSurface else TelefamWhite
    val fieldBg = if (isDark) TelefamDarkPill else TelefamLightFieldBg
    val border = if (isDark) TelefamDarkPillBorder else TelefamDividerGray
    val primaryText = if (isDark) TelefamDarkTextPrimary else TelefamInkDark
    val secondaryText = if (isDark) TelefamDarkTextSecondary else TelefamSlateText
    val accentColor = bubblePreset.outgoingStart
    val gridState = rememberLazyGridState()
    val context = LocalContext.current
    val imageLoader = remember(context) { TelefamImageLoaderProvider.get(context) }

    val shouldLoadMore by remember(items.size, hasMore, isLoadingMore) {
        derivedStateOf {
            if (!hasMore || isLoadingMore || items.isEmpty()) false
            else {
                val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= items.size - 6
            }
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        modifier = Modifier.testTag("sticker_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 560.dp)
                .navigationBarsPadding()
                .padding(horizontal = if (isWatch) 8.dp else 14.dp)
        ) {
            // Search box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(fieldBg)
                    .border(1.dp, border, RoundedCornerShape(22.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    tint = secondaryText,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.sticker_search_hint),
                            style = TextStyle(fontFamily = InterFamily, fontSize = 13.5.sp, color = secondaryText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChanged,
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = InterFamily, fontSize = 13.5.sp, color = primaryText),
                        cursorBrush = SolidColor(accentColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sticker_search_input")
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChanged("") },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = secondaryText, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Subtabs: Stickers, GIFs, Clips, Emojis
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StickerAtlasTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Surface(
                        onClick = { onSelectTab(tab) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) accentColor else fieldBg,
                        border = if (selected) null else BorderStroke(1.dp, border),
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .testTag("sticker_tab_${tab.apiType}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tab.label,
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = if (isWatch) 11.sp else 12.5.sp,
                                    color = if (selected) TelefamWhite else primaryText
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (categories.isNotEmpty() && activeTab != StickerAtlasTab.EMOJIS) {
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(categories, key = { it.id }) { cat ->
                        val active = query.equals(cat.query, ignoreCase = true)
                        Surface(
                            onClick = { onQueryChanged(if (active) "" else cat.query) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) accentColor.copy(alpha = 0.18f) else Color.Transparent,
                            border = BorderStroke(1.dp, if (active) accentColor else border)
                        ) {
                            Text(
                                text = cat.name,
                                style = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) accentColor else secondaryText
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val columns = if (isWatch) 3 else 4
            if (isLoading && items.isEmpty()) {
                val shimmerTransition = rememberInfiniteTransition(label = "sticker_skeleton")
                val shimmerAlpha by shimmerTransition.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 0.65f,
                    animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing), RepeatMode.Reverse),
                    label = "shimmer_alpha"
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(12) {
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .alpha(shimmerAlpha)
                                .background(if (isDark) TelefamDarkBg else TelefamDividerGray)
                        )
                    }
                }
            } else if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.sticker_empty),
                        style = TextStyle(fontFamily = InterFamily, fontSize = 14.sp, color = secondaryText),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(items, key = { _, it -> "${it.type}|${it.id}" }) { index, item ->
                        val isStickerOrEmoji = item.type == "stickers" || item.type == "emojis"
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .then(
                                    if (isStickerOrEmoji) Modifier else Modifier.background(fieldBg)
                                )
                                .clickable { onPreviewItem(item) }
                                .padding(if (isStickerOrEmoji) 2.dp else 0.dp)
                                .testTag("sticker_grid_item_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.mediaUrl.isBlank() && item.emojiChar.isNotBlank()) {
                                Text(text = item.emojiChar, fontSize = 36.sp)
                            } else {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(item.previewUrl.ifBlank { item.mediaUrl })
                                        .crossfade(true)
                                        .build(),
                                    imageLoader = imageLoader,
                                    contentDescription = item.title,
                                    contentScale = if (isStickerOrEmoji) ContentScale.Fit else ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }

                    if (isLoadingMore) {
                        item(span = { GridItemSpan(columns) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = accentColor, modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Preview before sending dialog (transparent stage without square background for stickers)
    if (previewItem != null) {
        Dialog(onDismissRequest = onDismissPreview) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = sheetBg.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, border),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sticker_preview_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(180.dp)
                            .clip(RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewItem.mediaUrl.isBlank() && previewItem.emojiChar.isNotBlank()) {
                            Text(text = previewItem.emojiChar, fontSize = 72.sp)
                        } else {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(previewItem.mediaUrl)
                                    .crossfade(true)
                                    .build(),
                                imageLoader = imageLoader,
                                contentDescription = previewItem.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    if (previewItem.title.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = previewItem.title,
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = primaryText
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismissPreview,
                            border = BorderStroke(1.dp, border),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text(stringResource(R.string.sticker_preview_cancel), color = secondaryText)
                        }
                        Button(
                            onClick = {
                                TelefamSoundEffects.playSendPop()
                                onSendConfirmed(previewItem)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("sticker_preview_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, null, tint = TelefamWhite, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.sticker_preview_send), color = TelefamWhite)
                        }
                    }
                }
            }
        }
    }
}
