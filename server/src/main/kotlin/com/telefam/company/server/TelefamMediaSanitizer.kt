package com.telefam.company.server

import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.security.MessageDigest
import java.security.SecureRandom
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.imageio.stream.MemoryCacheImageOutputStream

enum class MediaKind {
    AVATAR,
    BACKGROUND
}

data class SanitizedMediaResult(
    val mediaId: String,
    val sha256Fingerprint: String,
    val compressedBytes: ByteArray,
    val mimeType: String = "image/jpeg"
)

class TelefamMediaSanitizer(
    private val storageRoot: Path = Paths.get(System.getenv("TELEFAM_MEDIA_ROOT") ?: System.getProperty("java.io.tmpdir"), "telefam_media")
) {
    private val rng = SecureRandom()

    companion object {
        const val MAX_AVATAR_BYTES = 2 * 1024 * 1024
        const val MAX_BACKGROUND_BYTES = 4 * 1024 * 1024
        const val MAX_INPUT_DIMENSION = 4096
        const val TARGET_AVATAR_DIMENSION = 512
        const val TARGET_BACKGROUND_DIMENSION = 1280
        private val allowedExtensions = setOf("jpg", "jpeg", "png", "webp")
    }

    init {
        ImageIO.setUseCache(false)
    }

    fun sanitizeAndStore(
        kind: MediaKind,
        extension: String,
        rawBytes: ByteArray
    ): SanitizedMediaResult {
        val ext = extension.trim().lowercase().removePrefix(".")
        require(ext in allowedExtensions) { "Unsupported image format" }

        val maxAllowed = if (kind == MediaKind.AVATAR) MAX_AVATAR_BYTES else MAX_BACKGROUND_BYTES
        require(rawBytes.size in 12..maxAllowed) { "Invalid image size" }
        require(hasValidMagicBytes(ext, rawBytes)) { "Invalid image signature" }

        // Sandboxed decode with explicit dimension bounds check prior to full pixel allocation
        val decoded: BufferedImage = ByteArrayInputStream(rawBytes).use { bais ->
            val iis = ImageIO.createImageInputStream(bais) ?: throw IllegalArgumentException("Unreadable image stream")
            iis.use { stream ->
                val readers = ImageIO.getImageReaders(stream)
                if (!readers.hasNext()) {
                    throw IllegalArgumentException("Unsupported image codec")
                }
                val reader = readers.next()
                try {
                    reader.setInput(stream, true, true)
                    val w = reader.getWidth(0)
                    val h = reader.getHeight(0)
                    require(w in 1..MAX_INPUT_DIMENSION && h in 1..MAX_INPUT_DIMENSION) {
                        "Image dimensions out of bounds"
                    }
                    reader.read(0) ?: throw IllegalArgumentException("Failed to decode image")
                } finally {
                    reader.dispose()
                }
            }
        }

        val maxTarget = if (kind == MediaKind.AVATAR) TARGET_AVATAR_DIMENSION else TARGET_BACKGROUND_DIMENSION
        val scale = minOf(1.0, maxTarget.toDouble() / maxOf(decoded.width, decoded.height).toDouble())
        val outW = maxOf(1, (decoded.width * scale).toInt())
        val outH = maxOf(1, (decoded.height * scale).toInt())

        // Draw onto a brand-new RGB BufferedImage, stripping ALL EXIF/IPTC/XMP/ICC metadata and comments
        val cleanImage = BufferedImage(outW, outH, BufferedImage.TYPE_INT_RGB)
        val g2d = cleanImage.createGraphics()
        try {
            g2d.color = Color.WHITE
            g2d.fillRect(0, 0, outW, outH)
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g2d.drawImage(decoded, 0, 0, outW, outH, null)
        } finally {
            g2d.dispose()
        }

        val reencodedBytes = ByteArrayOutputStream().use { baos ->
            val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
            try {
                val writeParam = writer.defaultWriteParam.apply {
                    compressionMode = ImageWriteParam.MODE_EXPLICIT
                    compressionQuality = 0.82f
                }
                MemoryCacheImageOutputStream(baos).use { mcios ->
                    writer.output = mcios
                    writer.write(null, IIOImage(cleanImage, null, null), writeParam)
                    mcios.flush()
                }
            } finally {
                writer.dispose()
            }
            baos.toByteArray()
        }

        val mediaId = generateRandomMediaId()
        val fingerprint = sha256Hex(reencodedBytes)
        writeSafelyToDisk(mediaId, reencodedBytes)

        return SanitizedMediaResult(
            mediaId = mediaId,
            sha256Fingerprint = fingerprint,
            compressedBytes = reencodedBytes
        )
    }

    fun readStoredMedia(mediaId: String): ByteArray? {
        if (!isSafeMediaId(mediaId)) return null
        val root = storageRoot.toAbsolutePath().normalize()
        val target = root.resolve(mediaId).normalize()
        if (!target.startsWith(root) || !Files.isRegularFile(target)) return null
        return Files.readAllBytes(target)
    }

    fun deleteStoredMedia(mediaId: String) {
        if (!isSafeMediaId(mediaId)) return
        val root = storageRoot.toAbsolutePath().normalize()
        val target = root.resolve(mediaId).normalize()
        if (target.startsWith(root)) {
            Files.deleteIfExists(target)
        }
    }

    private fun writeSafelyToDisk(mediaId: String, bytes: ByteArray) {
        val root = storageRoot.toAbsolutePath().normalize()
        Files.createDirectories(root)
        val target = root.resolve(mediaId).normalize()
        require(target.startsWith(root)) { "Invalid storage target" }
        Files.write(target, bytes)
    }

    private fun isSafeMediaId(mediaId: String): Boolean {
        return Regex("^tf_[0-9a-f]{32}\\.jpg$").matches(mediaId)
    }

    private fun generateRandomMediaId(): String {
        val rnd = ByteArray(16)
        rng.nextBytes(rnd)
        return "tf_" + rnd.joinToString("") { "%02x".format(it) } + ".jpg"
    }

    private fun sha256Hex(bytes: ByteArray): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
    }

    private fun hasValidMagicBytes(ext: String, bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val isJpeg = (bytes[0].toInt() and 0xFF) == 0xFF &&
            (bytes[1].toInt() and 0xFF) == 0xD8 &&
            (bytes[2].toInt() and 0xFF) == 0xFF
        val isPng = (bytes[0].toInt() and 0xFF) == 0x89 &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()
        val isWebp = bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()

        return when (ext) {
            "jpg", "jpeg" -> isJpeg
            "png" -> isPng
            "webp" -> isWebp
            else -> false
        }
    }
}
