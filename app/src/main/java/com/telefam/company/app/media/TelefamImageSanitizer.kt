package com.telefam.company.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.collection.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.telefam.company.app.nativecore.TelefamNativeEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

data class SanitizedLocalMedia(
    val mediaId: String,
    val localFileName: String,
    val extension: String,
    val sha256Fingerprint: String,
    val jpegBytes: ByteArray
)

data class CropViewportParams(
    val zoom: Float = 1f,
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f
)

object TelefamImageSanitizer {

    private const val MAX_RAW_PICKED_BYTES = 12 * 1024 * 1024
    private const val MAX_AVATAR_BYTES = 2 * 1024 * 1024
    private const val MAX_BACKGROUND_BYTES = 4 * 1024 * 1024
    private const val AVATAR_DIM = 512
    private const val BG_MAX_DIM = 1280
    private const val CROP_PREVIEW_MAX_DIM = 1024
    private const val CACHE_DIR_NAME = "media_cache"

    private val bitmapMemoryCache = object : LruCache<String, ImageBitmap>(12) {}

    private fun cacheDir(context: Context): File {
        return File(context.applicationContext.filesDir, CACHE_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    private fun resolveExtension(context: Context, uri: Uri): String {
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val fromMime = when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
            else -> MimeTypeMap.getSingleton().getExtensionFromMimeType(mime).orEmpty().lowercase()
        }
        if (fromMime in setOf("jpg", "jpeg", "png", "webp")) return fromMime
        val pathExt = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return if (pathExt in setOf("jpg", "jpeg", "png", "webp")) pathExt else "jpg"
    }

    private fun readAndValidateRawBytes(context: Context, uri: Uri): Pair<String, ByteArray>? {
        val ext = resolveExtension(context, uri)
        val raw = context.contentResolver.openInputStream(uri)?.use { input ->
            val baos = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > MAX_RAW_PICKED_BYTES) return null
                baos.write(buf, 0, read)
            }
            baos.toByteArray()
        } ?: return null

        if (!TelefamNativeEngine.nativeValidateImageBytes(ext, raw, MAX_RAW_PICKED_BYTES)) {
            return null
        }
        return ext to raw
    }

    private fun decodeDownsampled(raw: ByteArray, maxDim: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, opts)
        val w = opts.outWidth
        val h = opts.outHeight
        if (w <= 0 || h <= 0 || w > 8192 || h > 8192) return null

        var sample = 1
        while ((w / sample) > maxDim * 2 || (h / sample) > maxDim * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(raw, 0, raw.size, decodeOpts)
    }

    suspend fun decodeBitmapForCrop(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val pair = readAndValidateRawBytes(context, uri) ?: return@withContext null
        decodeDownsampled(pair.second, CROP_PREVIEW_MAX_DIM)
    }

    suspend fun cropAndSanitizeAvatar(
        context: Context,
        source: Bitmap,
        crop: CropViewportParams,
        userId: String
    ): SanitizedLocalMedia? = withContext(Dispatchers.IO) {
        val srcW = source.width
        val srcH = source.height
        if (srcW <= 0 || srcH <= 0) return@withContext null

        val minSide = min(srcW, srcH).toFloat()
        val cropSide = (minSide / crop.zoom.coerceIn(1f, 4f)).coerceAtLeast(32f)
        val maxShiftX = ((srcW - cropSide) / 2f).coerceAtLeast(0f)
        val maxShiftY = ((srcH - cropSide) / 2f).coerceAtLeast(0f)

        val centerX = srcW / 2f - (crop.offsetXFraction.coerceIn(-1f, 1f) * maxShiftX)
        val centerY = srcH / 2f - (crop.offsetYFraction.coerceIn(-1f, 1f) * maxShiftY)

        val left = (centerX - cropSide / 2f).roundToInt().coerceIn(0, (srcW - 1).coerceAtLeast(0))
        val top = (centerY - cropSide / 2f).roundToInt().coerceIn(0, (srcH - 1).coerceAtLeast(0))
        val sideInt = cropSide.roundToInt().coerceIn(1, min(srcW - left, srcH - top))

        val cleanBitmap = Bitmap.createBitmap(AVATAR_DIM, AVATAR_DIM, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(cleanBitmap)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(
            source,
            Rect(left, top, left + sideInt, top + sideInt),
            Rect(0, 0, AVATAR_DIM, AVATAR_DIM),
            null
        )

        val jpegBytes = compressReencodedJpeg(cleanBitmap, 82, MAX_AVATAR_BYTES)
        cleanBitmap.recycle()
        if (jpegBytes == null) return@withContext null

        encryptAndSaveLocalMedia(context, userId, jpegBytes)
    }

    suspend fun sanitizeBackgroundFromUri(
        context: Context,
        uri: Uri,
        userId: String
    ): SanitizedLocalMedia? = withContext(Dispatchers.IO) {
        val (_, raw) = readAndValidateRawBytes(context, uri) ?: return@withContext null
        val decoded = decodeDownsampled(raw, BG_MAX_DIM) ?: return@withContext null
        val scale = min(1f, BG_MAX_DIM.toFloat() / maxOf(decoded.width, decoded.height).toFloat())
        val outW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
        val outH = (decoded.height * scale).roundToInt().coerceAtLeast(1)

        val cleanBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(cleanBitmap)
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmap(
            decoded,
            Rect(0, 0, decoded.width, decoded.height),
            Rect(0, 0, outW, outH),
            null
        )
        decoded.recycle()

        val jpegBytes = compressReencodedJpeg(cleanBitmap, 80, MAX_BACKGROUND_BYTES)
        cleanBitmap.recycle()
        if (jpegBytes == null) return@withContext null

        encryptAndSaveLocalMedia(context, userId, jpegBytes)
    }

    suspend fun saveRemoteMediaEncrypted(
        context: Context,
        userId: String,
        mediaId: String,
        jpegBytes: ByteArray
    ): String? = withContext(Dispatchers.IO) {
        if (!TelefamNativeEngine.nativeValidateImageBytes("jpg", jpegBytes, MAX_BACKGROUND_BYTES)) {
            return@withContext null
        }
        val safeName = sanitizeMediaFileName(mediaId) ?: return@withContext null
        val encFileName = "$safeName.enc"
        val enc = TelefamNativeEngine.nativeEncryptBlob("media:$userId:$safeName", jpegBytes) ?: return@withContext null
        val outFile = File(cacheDir(context), encFileName)
        if (!outFile.canonicalPath.startsWith(cacheDir(context).canonicalPath + File.separator)) return@withContext null
        outFile.writeBytes(enc)
        bitmapMemoryCache.remove("$userId:$encFileName")
        encFileName
    }

    suspend fun loadDecryptedImageBitmap(
        context: Context,
        userId: String,
        localFileName: String
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        if (localFileName.isBlank()) return@withContext null
        val cacheKey = "$userId:$localFileName"
        bitmapMemoryCache[cacheKey]?.let { return@withContext it }

        val dir = cacheDir(context)
        val file = File(dir, localFileName)
        if (!file.canonicalPath.startsWith(dir.canonicalPath + File.separator) || !file.isFile) {
            return@withContext null
        }
        val enc = runCatching { file.readBytes() }.getOrNull() ?: return@withContext null
        val mediaKey = localFileName.removeSuffix(".enc")
        val plain = TelefamNativeEngine.nativeDecryptBlob("media:$userId:$mediaKey", enc) ?: return@withContext null
        val bmp = BitmapFactory.decodeByteArray(plain, 0, plain.size) ?: return@withContext null
        val imageBitmap = bmp.asImageBitmap()
        bitmapMemoryCache.put(cacheKey, imageBitmap)
        imageBitmap
    }

    suspend fun readDecryptedMediaBytes(
        context: Context,
        userId: String,
        localFileName: String
    ): ByteArray? = withContext(Dispatchers.IO) {
        if (localFileName.isBlank()) return@withContext null
        val dir = cacheDir(context)
        val file = File(dir, localFileName)
        if (!file.canonicalPath.startsWith(dir.canonicalPath + File.separator) || !file.isFile) {
            return@withContext null
        }
        val enc = runCatching { file.readBytes() }.getOrNull() ?: return@withContext null
        val mediaKey = localFileName.removeSuffix(".enc")
        TelefamNativeEngine.nativeDecryptBlob("media:$userId:$mediaKey", enc)
    }

    fun deleteLocalMediaFile(context: Context, userId: String, localFileName: String) {
        if (localFileName.isBlank()) return
        bitmapMemoryCache.remove("$userId:$localFileName")
        val dir = cacheDir(context)
        val file = File(dir, localFileName)
        if (file.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
            file.delete()
        }
    }

    private fun encryptAndSaveLocalMedia(
        context: Context,
        userId: String,
        jpegBytes: ByteArray
    ): SanitizedLocalMedia? {
        val fingerprint = TelefamNativeEngine.nativeComputeMediaFingerprint(jpegBytes)
        val mediaId = TelefamNativeEngine.nativeGenerateRandomMediaId("jpg")
        val enc = TelefamNativeEngine.nativeEncryptBlob("media:$userId:$mediaId", jpegBytes) ?: return null
        val encFileName = "$mediaId.enc"
        val dir = cacheDir(context)
        val outFile = File(dir, encFileName)
        if (!outFile.canonicalPath.startsWith(dir.canonicalPath + File.separator)) return null
        outFile.writeBytes(enc)
        return SanitizedLocalMedia(
            mediaId = mediaId,
            localFileName = encFileName,
            extension = "jpg",
            sha256Fingerprint = fingerprint,
            jpegBytes = jpegBytes
        )
    }

    private fun compressReencodedJpeg(bitmap: Bitmap, initialQuality: Int, maxBytes: Int): ByteArray? {
        var quality = initialQuality
        while (quality >= 45) {
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            val bytes = baos.toByteArray()
            if (bytes.size <= maxBytes) {
                return bytes
            }
            quality -= 10
        }
        return null
    }

    private fun sanitizeMediaFileName(name: String): String? {
        val clean = name.substringAfterLast('/').substringAfterLast('\\')
        return if (Regex("^[a-zA-Z0-9_.-]{4,64}$").matches(clean)) clean else null
    }
}
