package com.telefam.company.app.stickers

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

enum class StickerAtlasTab(val apiType: String, val label: String) {
    STICKERS("stickers", "Stickers"),
    GIFS("gifs", "GIFs"),
    CLIPS("clips", "Clips"),
    EMOJIS("emojis", "Emojis")
}

@Keep
@Serializable
data class StickerAtlasItem(
    val id: String,
    val type: String, // stickers, gifs, clips, emojis
    val title: String = "",
    val mediaUrl: String,
    val previewUrl: String = "",
    val emojiChar: String = "",
    val width: Int = 256,
    val height: Int = 256,
    val tags: List<String> = emptyList(),
    val localCacheFile: String = ""
)

@Keep
@Serializable
data class StickerCategoryChip(
    val id: String,
    val name: String,
    val query: String
)
