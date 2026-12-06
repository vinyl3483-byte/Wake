package com.telefam.company.app.stickers

import android.content.Context
import com.telefam.company.app.data.local.CachedStickerEntity
import com.telefam.company.app.data.local.TelefamChatDao
import com.telefam.company.app.nativecore.TelefamNativeEngine
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import java.io.File
import java.security.MessageDigest

class TelefamStickerRepository(
    context: Context,
    private val chatDao: TelefamChatDao
) {
    private val appContext = context.applicationContext
    private val vaultDir = File(appContext.filesDir, "telefam_sticker_vault").apply {
        if (!exists()) mkdirs()
    }
    private val json = Json { ignoreUnknownKeys = true }

    private val httpClient: HttpClient by lazy {
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                requestTimeoutMillis = 12_000
                connectTimeoutMillis = 8_000
                socketTimeoutMillis = 12_000
            }
        }
    }

    suspend fun fetchCategories(): List<StickerCategoryChip> = withContext(Dispatchers.IO) {
        val candidateUrls = listOf(
            "$ATLAS_BASE_URL/api/public/categories",
            "$ATLAS_BASE_URL/api/categories"
        )
        for (endpoint in candidateUrls) {
            val remote = runCatching {
                val resp = httpClient.get(endpoint) {
                    url { parameters.append("type", "stickers") }
                }
                if (resp.status.value in 200..299) {
                    val body = resp.bodyAsText()
                    if (!body.trimStart().startsWith("<")) parseCategories(body) else null
                } else {
                    null
                }
            }.getOrNull()
            if (!remote.isNullOrEmpty()) return@withContext remote
        }
        DefaultCategories
    }

    suspend fun searchStickers(
        tab: StickerAtlasTab,
        query: String,
        page: Int,
        perPage: Int = 30
    ): Pair<List<StickerAtlasItem>, Boolean> = withContext(Dispatchers.IO) {
        val cleanType = TelefamNativeEngine.nativeSanitizeStickerType(tab.apiType)
        val cleanQuery = TelefamNativeEngine.nativeSanitizeSearchQuery(query)
        val safePage = page.coerceAtLeast(1)

        val candidateEndpoints = buildList {
            add("$ATLAS_BASE_URL/api/public/search")
            if (cleanQuery.isBlank()) {
                add("$ATLAS_BASE_URL/api/public/trending")
                add("$ATLAS_BASE_URL/api/public/stickers")
                add("$ATLAS_BASE_URL/api/stickers")
            }
        }

        var remote: Pair<List<StickerAtlasItem>, Boolean>? = null
        for (endpoint in candidateEndpoints) {
            val attempt = runCatching {
                val resp = httpClient.get(endpoint) {
                    url {
                        parameters.append("type", cleanType)
                        if (cleanQuery.isNotBlank()) parameters.append("q", cleanQuery)
                        parameters.append("page", safePage.toString())
                        parameters.append("per_page", perPage.toString())
                    }
                }
                if (resp.status.value in 200..299) {
                    val body = resp.bodyAsText()
                    if (!body.trimStart().startsWith("<")) parseSearchResults(cleanType, body) else null
                } else {
                    null
                }
            }.getOrNull()
            if (attempt != null && attempt.first.isNotEmpty()) {
                remote = attempt
                break
            }
        }

        if (remote != null && remote.first.isNotEmpty()) {
            val nowSec = System.currentTimeMillis() / 1000L
            val entities = remote.first.map { item ->
                CachedStickerEntity(
                    cacheKey = "${item.type}|${item.id}",
                    stickerId = item.id,
                    stickerType = item.type,
                    title = item.title,
                    mediaUrl = item.mediaUrl,
                    previewUrl = item.previewUrl,
                    width = item.width,
                    height = item.height,
                    tagsJoined = item.tags.joinToString(","),
                    localVaultFile = resolveExistingVaultFile(item.mediaUrl),
                    cachedAtEpochSec = nowSec
                )
            }
            chatDao.upsertCachedStickers(entities)
            return@withContext remote
        }

        // Offline fallback from encrypted Room cache
        if (safePage == 1) {
            val cached = if (cleanQuery.isBlank()) {
                chatDao.getCachedStickers(cleanType, perPage)
            } else {
                chatDao.searchCachedStickers(cleanType, cleanQuery, perPage)
            }
            if (cached.isNotEmpty()) {
                val mapped = cached.map {
                    StickerAtlasItem(
                        id = it.stickerId,
                        type = it.stickerType,
                        title = it.title,
                        mediaUrl = it.mediaUrl,
                        previewUrl = it.previewUrl,
                        width = it.width,
                        height = it.height,
                        tags = it.tagsJoined.split(",").filter { t -> t.isNotBlank() },
                        localCacheFile = it.localVaultFile
                    )
                }
                return@withContext mapped to false
            }
        }

        if (tab == StickerAtlasTab.EMOJIS && safePage == 1) {
            return@withContext BuiltInEmojis.filter {
                cleanQuery.isBlank() || it.title.contains(cleanQuery, ignoreCase = true)
            } to false
        }

        emptyList<StickerAtlasItem>() to false
    }

    suspend fun fetchGreetingSticker(): StickerAtlasItem? = withContext(Dispatchers.IO) {
        val queries = listOf("hello wave", "wave", "greeting", "hello", "hi", "")
        for (q in queries) {
            val (items, _) = searchStickers(StickerAtlasTab.STICKERS, q, 1, 12)
            val match = items.firstOrNull { it.mediaUrl.isNotBlank() }
            if (match != null) {
                cacheStickerBytesEncrypted(match)
                return@withContext match
            }
        }
        val cached = chatDao.getCachedStickers("stickers", 1).firstOrNull() ?: return@withContext null
        StickerAtlasItem(
            id = cached.stickerId,
            type = cached.stickerType,
            title = cached.title,
            mediaUrl = cached.mediaUrl,
            previewUrl = cached.previewUrl,
            width = cached.width,
            height = cached.height,
            tags = cached.tagsJoined.split(",").filter { it.isNotBlank() },
            localCacheFile = cached.localVaultFile
        )
    }

    suspend fun precacheTrendingStickersSilently() = withContext(Dispatchers.IO) {
        runCatching {
            val categories = fetchCategories()
            val (greetBatch, _) = searchStickers(StickerAtlasTab.STICKERS, "hello wave", 1, 20)
            greetBatch.take(6).forEach { cacheStickerBytesEncrypted(it) }

            for (tab in listOf(StickerAtlasTab.STICKERS, StickerAtlasTab.GIFS, StickerAtlasTab.CLIPS, StickerAtlasTab.EMOJIS)) {
                var page = 1
                var hasMore = true
                while (hasMore && page <= 3) {
                    val (batch, next) = searchStickers(tab, "", page, 30)
                    if (tab == StickerAtlasTab.STICKERS && page == 1) {
                        batch.take(8).forEach { cacheStickerBytesEncrypted(it) }
                    }
                    hasMore = next && batch.isNotEmpty()
                    page += 1
                }
            }

            categories.take(6).forEach { cat ->
                searchStickers(StickerAtlasTab.STICKERS, cat.query, 1, 24)
            }
        }
    }

    suspend fun loadReactionEmojiPool(extraAtlasEmojis: List<String> = emptyList()): List<String> =
        withContext(Dispatchers.IO) {
            val cachedEmojiChars = chatDao.getCachedStickers("emojis", 80)
                .mapNotNull { entity -> entity.title.trim().takeIf { it.isNotBlank() && it.length <= 8 } }
            (DefaultQuickReactionEmojis + ExpandedReactionEmojis + cachedEmojiChars + extraAtlasEmojis).distinct()
        }

    suspend fun cacheStickerBytesEncrypted(item: StickerAtlasItem): File? = withContext(Dispatchers.IO) {
        val url = normalizeAtlasUrl(item.mediaUrl)
        if (!TelefamNativeEngine.nativeValidateStickerMediaUrl(url)) return@withContext null
        val fileName = hashedVaultName(url)
        val outFile = File(vaultDir, fileName)
        if (outFile.exists() && outFile.length() > 0L) return@withContext outFile

        val bytes = runCatching {
            val resp = httpClient.get(url)
            if (resp.status.value in 200..299) resp.readRawBytes() else null
        }.getOrNull() ?: return@withContext null

        if (bytes.size > 4 * 1024 * 1024) return@withContext null
        val encrypted = TelefamNativeEngine.nativeEncryptBlob("stk:$fileName", bytes) ?: return@withContext null
        outFile.writeBytes(encrypted)
        outFile
    }

    fun loadDecryptedCachedBytes(mediaUrl: String): ByteArray? {
        val normalized = normalizeAtlasUrl(mediaUrl)
        val fileName = hashedVaultName(normalized)
        val file = File(vaultDir, fileName)
        if (!file.exists()) return null
        val enc = runCatching { file.readBytes() }.getOrNull() ?: return null
        return TelefamNativeEngine.nativeDecryptBlob("stk:$fileName", enc)
    }

    private fun resolveExistingVaultFile(mediaUrl: String): String {
        val name = hashedVaultName(normalizeAtlasUrl(mediaUrl))
        return if (File(vaultDir, name).exists()) name else ""
    }

    private fun hashedVaultName(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.encodeToByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32) + ".tfstk"
    }

    private fun normalizeAtlasUrl(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return ""
        return when {
            trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("http://") -> "https://" + trimmed.removePrefix("http://")
            trimmed.startsWith("/") -> "$ATLAS_BASE_URL$trimmed"
            !trimmed.contains("://") && trimmed.contains('.') -> "$ATLAS_BASE_URL/$trimmed"
            else -> trimmed
        }
    }

    private fun parseCategories(raw: String): List<StickerCategoryChip> {
        val root = runCatching { json.parseToJsonElement(raw) }.getOrNull() ?: return DefaultCategories
        val arr: JsonArray = when (root) {
            is JsonArray -> root
            is JsonObject -> {
                root["categories"]?.jsonArray
                    ?: root["data"]?.jsonArray
                    ?: root["items"]?.jsonArray
                    ?: return DefaultCategories
            }
            else -> return DefaultCategories
        }
        val parsed = arr.mapIndexedNotNull { idx, elem ->
            when (elem) {
                is JsonPrimitive -> {
                    val label = elem.contentOrNull?.trim().orEmpty()
                    if (label.isBlank()) null else StickerCategoryChip("cat_$idx", label, label)
                }
                is JsonObject -> {
                    val name = (elem.str("name") ?: elem.str("category") ?: elem.str("title") ?: elem.str("label")).orEmpty().trim()
                    val query = (elem.str("query") ?: elem.str("slug") ?: name).trim()
                    if (name.isBlank()) null else StickerCategoryChip("cat_$idx", name, query)
                }
                else -> null
            }
        }
        return if (parsed.isEmpty()) DefaultCategories else parsed
    }

    private fun parseSearchResults(type: String, raw: String): Pair<List<StickerAtlasItem>, Boolean> {
        val rootElem = runCatching { json.parseToJsonElement(raw) }.getOrNull()
            ?: return emptyList<StickerAtlasItem>() to false
        val root = rootElem as? JsonObject
        val dataObj = root?.get("data") as? JsonObject
        val arr: JsonArray = when (rootElem) {
            is JsonArray -> rootElem
            is JsonObject -> (rootElem["results"] as? JsonArray)
                ?: (rootElem["items"] as? JsonArray)
                ?: (dataObj?.get("data") as? JsonArray)
                ?: (dataObj?.get("items") as? JsonArray)
                ?: (rootElem["data"] as? JsonArray)
                ?: (rootElem["stickers"] as? JsonArray)
                ?: (rootElem["gifs"] as? JsonArray)
                ?: (rootElem["clips"] as? JsonArray)
                ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }

        val hasNext = (root?.get("has_next") as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull()
            ?: (dataObj?.get("has_next") as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull()
            ?: (arr.size >= 20)

        val items = arr.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val id = obj.str("id") ?: obj.str("slug") ?: "${type}_$idx"
            val title = (obj.str("title") ?: obj.str("name") ?: obj.str("slug") ?: "Sticker").take(60)
            val emoji = obj.str("emoji") ?: obj.str("character") ?: ""

            val fileObj = obj["file"] as? JsonObject
            val candidateMedia = findBestUrl(
                obj.str("media_url"),
                obj.str("webp_url"),
                obj.str("sticker_url"),
                obj.str("image_url"),
                obj.str("asset_url"),
                obj.str("src"),
                obj.str("url"),
                obj.str("gif_url"),
                nestedUrl(fileObj, "hd", "webp"),
                nestedUrl(fileObj, "md", "webp"),
                nestedUrl(fileObj, "hd", "gif"),
                nestedUrl(fileObj, "md", "gif"),
                nestedUrl(fileObj, "sm", "webp"),
                nestedUrl(fileObj, "sm", "gif"),
                nestedUrl(fileObj, "md", "mp4"),
                nestedUrl(fileObj, "hd", "png"),
                nestedUrl(fileObj, "md", "png")
            )

            val candidatePreview = findBestUrl(
                obj.str("preview_url"),
                obj.str("thumbnail_url"),
                nestedUrl(fileObj, "sm", "webp"),
                nestedUrl(fileObj, "sm", "gif"),
                nestedUrl(fileObj, "xs", "webp"),
                nestedUrl(fileObj, "sm", "png"),
                candidateMedia
            )

            if (type != "emojis") {
                if (candidateMedia.isBlank() || !TelefamNativeEngine.nativeValidateStickerMediaUrl(candidateMedia)) {
                    return@mapIndexedNotNull null
                }
            } else if (candidateMedia.isBlank() && emoji.isBlank()) {
                return@mapIndexedNotNull null
            }

            val width = obj.intVal("width") ?: nestedInt(fileObj, "hd", "webp", "width") ?: 256
            val height = obj.intVal("height") ?: nestedInt(fileObj, "hd", "webp", "height") ?: 256
            val tags = (obj["tags"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.take(24) }
                ?: emptyList()

            StickerAtlasItem(
                id = id,
                type = type,
                title = title,
                mediaUrl = candidateMedia,
                previewUrl = if (TelefamNativeEngine.nativeValidateStickerMediaUrl(candidatePreview)) candidatePreview else candidateMedia,
                emojiChar = emoji,
                width = width.coerceIn(64, 1024),
                height = height.coerceIn(64, 1024),
                tags = tags
            )
        }
        return items to hasNext
    }

    private fun nestedUrl(fileObj: JsonObject?, sizeKey: String, fmtKey: String): String? {
        val sizeObj = fileObj?.get(sizeKey) as? JsonObject ?: return null
        val fmtObj = sizeObj[fmtKey] as? JsonObject ?: return null
        return fmtObj.str("url")
    }

    private fun nestedInt(fileObj: JsonObject?, sizeKey: String, fmtKey: String, field: String): Int? {
        val sizeObj = fileObj?.get(sizeKey) as? JsonObject ?: return null
        val fmtObj = sizeObj[fmtKey] as? JsonObject ?: return null
        return fmtObj.intVal(field)
    }

    private fun findBestUrl(vararg candidates: String?): String {
        for (c in candidates) {
            val normalized = normalizeAtlasUrl(c)
            if (normalized.isNotBlank() && TelefamNativeEngine.nativeValidateStickerMediaUrl(normalized)) {
                return normalized
            }
        }
        return ""
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.intVal(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    companion object {
        const val ATLAS_BASE_URL = "https://open-mood-sticker-atlas.lovable.app"

        val DefaultQuickReactionEmojis = listOf("❤️", "👍", "👎", "🔥", "🥰", "👏", "😁")

        val ExpandedReactionEmojis = listOf(
            "😂", "🤩", "🥳", "😍", "🤯", "😢", "😭", "😮",
            "🤔", "😎", "🙏", "🤝", "💯", "✨", "🎉", "💔",
            "😡", "🤮", "😴", "😇", "🤗", "🫡", "🫶", "👀",
            "🚀", "🌟", "🎁", "⚡", "👑", "💎", "🌹", "🍀",
            "🍕", "☕", "🎶", "🏆", "🐶", "🦊", "🐱", "🐼",
            "🦄", "🙈", "🙉", "🙊", "💥", "💦", "🌈", "🎈"
        )

        val DefaultCategories = listOf(
            StickerCategoryChip("trending", "Trending", "happy"),
            StickerCategoryChip("hello", "Hello", "hello"),
            StickerCategoryChip("love", "Love", "love"),
            StickerCategoryChip("laugh", "Funny", "laugh"),
            StickerCategoryChip("celebrate", "Celebrate", "party"),
            StickerCategoryChip("cool", "Cool", "cool")
        )

        val BuiltInEmojis = (DefaultQuickReactionEmojis + ExpandedReactionEmojis).distinct().mapIndexed { idx, glyph ->
            StickerAtlasItem(
                id = "emoji_$idx",
                type = "emojis",
                title = glyph,
                mediaUrl = "",
                previewUrl = "",
                emojiChar = glyph
            )
        }
    }
}
