package app.mnemosyne.coursepackage.security

/**
 * Minimal, dependency-free inspection of image headers. Used to check that an asset really
 * is the image type its extension claims and that its dimensions are reasonable before the
 * app ever asks the platform decoder to decode it (protection against "pixel bombs").
 */
object ImageHeaders {
    enum class Type { PNG, JPEG, WEBP }

    data class Info(val type: Type, val width: Int, val height: Int)

    fun inspect(bytes: ByteArray): Info? = when {
        isPng(bytes) -> pngInfo(bytes)
        isJpeg(bytes) -> jpegInfo(bytes)
        isWebp(bytes) -> webpInfo(bytes)
        else -> null
    }

    fun expectedType(extension: String): Type? = when (extension.lowercase()) {
        "png" -> Type.PNG
        "jpg", "jpeg" -> Type.JPEG
        "webp" -> Type.WEBP
        else -> null
    }

    private fun u8(b: ByteArray, i: Int) = b[i].toInt() and 0xFF
    private fun be16(b: ByteArray, i: Int) = (u8(b, i) shl 8) or u8(b, i + 1)
    private fun be32(b: ByteArray, i: Int) = (u8(b, i) shl 24) or (u8(b, i + 1) shl 16) or (u8(b, i + 2) shl 8) or u8(b, i + 3)
    private fun le16(b: ByteArray, i: Int) = u8(b, i) or (u8(b, i + 1) shl 8)
    private fun le24(b: ByteArray, i: Int) = u8(b, i) or (u8(b, i + 1) shl 8) or (u8(b, i + 2) shl 16)

    private val PNG_SIG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    private fun isPng(b: ByteArray) = b.size >= 24 && PNG_SIG.indices.all { b[it] == PNG_SIG[it] }
    private fun isJpeg(b: ByteArray) = b.size >= 4 && u8(b, 0) == 0xFF && u8(b, 1) == 0xD8 && u8(b, 2) == 0xFF
    private fun isWebp(b: ByteArray) = b.size >= 30 &&
        String(b, 0, 4, Charsets.US_ASCII) == "RIFF" && String(b, 8, 4, Charsets.US_ASCII) == "WEBP"

    private fun pngInfo(b: ByteArray): Info? {
        if (String(b, 12, 4, Charsets.US_ASCII) != "IHDR") return null
        val w = be32(b, 16)
        val h = be32(b, 20)
        return if (w > 0 && h > 0) Info(Type.PNG, w, h) else null
    }

    private fun jpegInfo(b: ByteArray): Info? {
        var i = 2
        while (i + 9 < b.size) {
            if (u8(b, i) != 0xFF) return null
            val marker = u8(b, i + 1)
            if (marker == 0xFF) { i++; continue }
            if (marker == 0xD8 || marker in 0xD0..0xD7 || marker == 0x01) { i += 2; continue }
            val length = be16(b, i + 2)
            if (length < 2) return null
            val isSof = marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC
            if (isSof) {
                val h = be16(b, i + 5)
                val w = be16(b, i + 7)
                return if (w > 0 && h > 0) Info(Type.JPEG, w, h) else null
            }
            i += 2 + length
        }
        return null
    }

    private fun webpInfo(b: ByteArray): Info? {
        return when (String(b, 12, 4, Charsets.US_ASCII)) {
            "VP8 " -> {
                // Frame tag (3 bytes) + start code 9D 01 2A, then 14-bit width/height.
                if (u8(b, 23) != 0x9D || u8(b, 24) != 0x01 || u8(b, 25) != 0x2A) return null
                Info(Type.WEBP, le16(b, 26) and 0x3FFF, le16(b, 28) and 0x3FFF)
            }
            "VP8L" -> {
                if (u8(b, 20) != 0x2F) return null
                val bits = u8(b, 21) or (u8(b, 22) shl 8) or (u8(b, 23) shl 16) or (u8(b, 24) shl 24)
                Info(Type.WEBP, (bits and 0x3FFF) + 1, ((bits shr 14) and 0x3FFF) + 1)
            }
            "VP8X" -> Info(Type.WEBP, le24(b, 24) + 1, le24(b, 27) + 1)
            else -> null
        }
    }
}
