package com.example.ui.components

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.example.PcAssetCatalog
import java.awt.Font
import java.awt.image.BufferedImage
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO
import kotlin.math.roundToInt

/**
 * Desktop (JVM/Skia) asset & 2x2 3D sprite sheet loader with exact parity to Android's
 * SpriteSheet3DCache: thread-safe caching, in-place BFS solid background keying
 * (magenta/green/white), and 2-pixel anti-aliased fringe despill.
 */
object SpriteSheet3DCache {
    private const val FLAG_VISITED: Int = 1
    private const val FLAG_NEAR_TRANSPARENT: Int = 2
    private const val FLAG_FRINGE: Int = 4

    private val bufferedCache = ConcurrentHashMap<Int, BufferedImage>()
    private val imageCache = ConcurrentHashMap<Int, ImageBitmap>()
    private val rawImageCache = ConcurrentHashMap<Int, ImageBitmap>()
    private val fontCache = ConcurrentHashMap<Int, Font>()
    private val decodeLocks = ConcurrentHashMap<Int, Any>()

    fun getCached(resId: Int): ImageBitmap? = imageCache[resId]

    fun getOrLoadBufferedImage(resId: Int, applyChromaKey: Boolean = true): BufferedImage? {
        if (applyChromaKey) {
            bufferedCache[resId]?.let { return it }
        }
        val lock = decodeLocks.computeIfAbsent(resId) { Any() }
        synchronized(lock) {
            if (applyChromaKey) {
                bufferedCache[resId]?.let { return it }
            }
            val resourcePath = PcAssetCatalog.resolveDrawablePath(resId) ?: return null
            val stream = SpriteSheet3DCache::class.java.classLoader.getResourceAsStream(resourcePath)
                ?: return null
            val decoded = stream.use { ImageIO.read(it) } ?: return null
            val argb = toArgbBufferedImage(decoded)
            if (!applyChromaKey) return argb
            val processed = removeSolidKeyBackgroundIfNeeded(argb)
            return bufferedCache.putIfAbsent(resId, processed) ?: processed
        }
    }

    fun getOrLoad(resId: Int): ImageBitmap? {
        imageCache[resId]?.let { return it }
        val bmp = getOrLoadBufferedImage(resId, applyChromaKey = true) ?: return null
        val composeBitmap = bmp.toComposeImageBitmap()
        return imageCache.putIfAbsent(resId, composeBitmap) ?: composeBitmap
    }

    /**
     * Loads backdrops, portraits, and non-keyed artwork without chroma-key removal.
     */
    fun getOrLoadRawArtwork(resId: Int): ImageBitmap? {
        rawImageCache[resId]?.let { return it }
        val bmp = getOrLoadBufferedImage(resId, applyChromaKey = false) ?: return null
        val composeBitmap = bmp.toComposeImageBitmap()
        return rawImageCache.putIfAbsent(resId, composeBitmap) ?: composeBitmap
    }

    fun preload(resIds: Collection<Int>) {
        for (resId in resIds) {
            if (imageCache.containsKey(resId)) continue
            getOrLoad(resId)
        }
    }

    fun loadFont(fontResId: Int): Font? {
        fontCache[fontResId]?.let { return it }
        val path = PcAssetCatalog.resolveFontPath(fontResId) ?: return null
        val stream = SpriteSheet3DCache::class.java.classLoader.getResourceAsStream(path)
            ?: return null
        val created = stream.use { Font.createFont(Font.TRUETYPE_FONT, it) }
        return fontCache.putIfAbsent(fontResId, created) ?: created
    }

    fun readFontBytes(fontResId: Int): ByteArray? {
        val path = PcAssetCatalog.resolveFontPath(fontResId) ?: return null
        val stream = SpriteSheet3DCache::class.java.classLoader.getResourceAsStream(path)
            ?: return null
        return stream.use { it.readBytes() }
    }

    private fun toArgbBufferedImage(src: BufferedImage): BufferedImage {
        if (src.type == BufferedImage.TYPE_INT_ARGB) return src
        val out = BufferedImage(src.width, src.height, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics()
        try {
            g.drawImage(src, 0, 0, null)
        } finally {
            g.dispose()
        }
        return out
    }

    private enum class BgKeyType { NONE, MAGENTA, GREEN, WHITE }

    private fun isStrictBackgroundPixel(px: Int, keyType: BgKeyType): Boolean {
        val r = (px ushr 16) and 0xFF
        val g = (px ushr 8) and 0xFF
        val b = px and 0xFF
        return when (keyType) {
            BgKeyType.MAGENTA -> {
                val rbMin = if (r < b) r else b
                rbMin - g > 58 && r > 140 && b > 140
            }
            BgKeyType.GREEN -> {
                val rbMax = if (r > b) r else b
                g - rbMax > 58 && g > 140
            }
            BgKeyType.WHITE -> {
                val maxC = maxOf(r, maxOf(g, b))
                val minC = minOf(r, minOf(g, b))
                r > 230 && g > 230 && b > 230 && (maxC - minC) < 24
            }
            BgKeyType.NONE -> false
        }
    }

    private fun removeSolidKeyBackgroundIfNeeded(src: BufferedImage): BufferedImage {
        val w = src.width
        val h = src.height
        if (w < 8 || h < 8) return src

        val cornerA = (src.getRGB(2, 2) ushr 24) and 0xFF
        val cornerB = (src.getRGB(w - 3, 2) ushr 24) and 0xFF
        if (cornerA < 16 && cornerB < 16) {
            return src
        }

        val p0 = src.getRGB(2, 2)
        val p1 = src.getRGB(w - 3, 2)
        val p2 = src.getRGB(2, h - 3)
        val p3 = src.getRGB(w - 3, h - 3)
        val bgR = (((p0 ushr 16) and 0xFF) + ((p1 ushr 16) and 0xFF) + ((p2 ushr 16) and 0xFF) + ((p3 ushr 16) and 0xFF)) / 4
        val bgG = (((p0 ushr 8) and 0xFF) + ((p1 ushr 8) and 0xFF) + ((p2 ushr 8) and 0xFF) + ((p3 ushr 8) and 0xFF)) / 4
        val bgB = ((p0 and 0xFF) + (p1 and 0xFF) + (p2 and 0xFF) + (p3 and 0xFF)) / 4

        val keyType = when {
            bgR > 195 && bgB > 195 && bgG < 90 -> BgKeyType.MAGENTA
            bgG > 195 && bgR < 90 && bgB < 90 -> BgKeyType.GREEN
            bgR > 235 && bgG > 235 && bgB > 235 -> BgKeyType.WHITE
            else -> BgKeyType.NONE
        }
        if (keyType == BgKeyType.NONE) return src

        val total = w * h
        val pixels = IntArray(total)
        src.getRGB(0, 0, w, h, pixels, 0, w)

        val flags = ByteArray(total)
        val queue = IntArray(total)
        var qHead = 0
        var qTail = 0

        val lastRow = (h - 1) * w
        val midRow = (h / 2) * w
        for (x in 0 until w) {
            var idx = x
            if ((flags[idx].toInt() and FLAG_VISITED) == 0 && isStrictBackgroundPixel(pixels[idx], keyType)) {
                flags[idx] = FLAG_VISITED.toByte()
                pixels[idx] = 0
                queue[qTail++] = idx
            }
            idx = lastRow + x
            if ((flags[idx].toInt() and FLAG_VISITED) == 0 && isStrictBackgroundPixel(pixels[idx], keyType)) {
                flags[idx] = FLAG_VISITED.toByte()
                pixels[idx] = 0
                queue[qTail++] = idx
            }
            idx = midRow + x
            if ((flags[idx].toInt() and FLAG_VISITED) == 0 && isStrictBackgroundPixel(pixels[idx], keyType)) {
                flags[idx] = FLAG_VISITED.toByte()
                pixels[idx] = 0
                queue[qTail++] = idx
            }
        }
        val midCol = w / 2
        val lastCol = w - 1
        for (y in 0 until h) {
            val rowBase = y * w
            var idx = rowBase
            if ((flags[idx].toInt() and FLAG_VISITED) == 0 && isStrictBackgroundPixel(pixels[idx], keyType)) {
                flags[idx] = FLAG_VISITED.toByte()
                pixels[idx] = 0
                queue[qTail++] = idx
            }
            idx = rowBase + lastCol
            if ((flags[idx].toInt() and FLAG_VISITED) == 0 && isStrictBackgroundPixel(pixels[idx], keyType)) {
                flags[idx] = FLAG_VISITED.toByte()
                pixels[idx] = 0
                queue[qTail++] = idx
            }
            idx = rowBase + midCol
            if ((flags[idx].toInt() and FLAG_VISITED) == 0 && isStrictBackgroundPixel(pixels[idx], keyType)) {
                flags[idx] = FLAG_VISITED.toByte()
                pixels[idx] = 0
                queue[qTail++] = idx
            }
        }

        if (keyType == BgKeyType.MAGENTA || keyType == BgKeyType.GREEN) {
            for (idx in 0 until total) {
                if ((flags[idx].toInt() and FLAG_VISITED) == 0 && isStrictBackgroundPixel(pixels[idx], keyType)) {
                    flags[idx] = FLAG_VISITED.toByte()
                    pixels[idx] = 0
                    queue[qTail++] = idx
                }
            }
        }

        while (qHead < qTail) {
            val curr = queue[qHead++]
            val x = curr % w
            val y = curr / w
            if (x > 0) {
                val n = curr - 1
                if ((flags[n].toInt() and FLAG_VISITED) == 0 && isStrictBackgroundPixel(pixels[n], keyType)) {
                    flags[n] = FLAG_VISITED.toByte()
                    pixels[n] = 0
                    queue[qTail++] = n
                }
            }
            if (x + 1 < w) {
                val n = curr + 1
                if ((flags[n].toInt() and FLAG_VISITED) == 0 && isStrictBackgroundPixel(pixels[n], keyType)) {
                    flags[n] = FLAG_VISITED.toByte()
                    pixels[n] = 0
                    queue[qTail++] = n
                }
            }
            if (y > 0) {
                val n = curr - w
                if ((flags[n].toInt() and FLAG_VISITED) == 0 && isStrictBackgroundPixel(pixels[n], keyType)) {
                    flags[n] = FLAG_VISITED.toByte()
                    pixels[n] = 0
                    queue[qTail++] = n
                }
            }
            if (y + 1 < h) {
                val n = curr + w
                if ((flags[n].toInt() and FLAG_VISITED) == 0 && isStrictBackgroundPixel(pixels[n], keyType)) {
                    flags[n] = FLAG_VISITED.toByte()
                    pixels[n] = 0
                    queue[qTail++] = n
                }
            }
        }

        for (y in 1 until h - 1) {
            val rowOff = y * w
            for (x in 1 until w - 1) {
                val idx = rowOff + x
                if (pixels[idx] == 0) continue
                if (pixels[idx - 1] == 0 || pixels[idx + 1] == 0 ||
                    pixels[idx - w] == 0 || pixels[idx + w] == 0
                ) {
                    flags[idx] = (flags[idx].toInt() or FLAG_NEAR_TRANSPARENT or FLAG_FRINGE).toByte()
                }
            }
        }

        for (y in 1 until h - 1) {
            val rowOff = y * w
            for (x in 1 until w - 1) {
                val idx = rowOff + x
                val f = flags[idx].toInt()
                if (pixels[idx] == 0 || (f and FLAG_FRINGE) != 0) continue
                if ((flags[idx - 1].toInt() and FLAG_NEAR_TRANSPARENT) != 0 ||
                    (flags[idx + 1].toInt() and FLAG_NEAR_TRANSPARENT) != 0 ||
                    (flags[idx - w].toInt() and FLAG_NEAR_TRANSPARENT) != 0 ||
                    (flags[idx + w].toInt() and FLAG_NEAR_TRANSPARENT) != 0
                ) {
                    flags[idx] = (f or FLAG_FRINGE).toByte()
                }
            }
        }

        for (idx in 0 until total) {
            val f = flags[idx].toInt()
            if ((f and FLAG_FRINGE) == 0) continue
            val px = pixels[idx]
            var a = (px ushr 24) and 0xFF
            var r = (px ushr 16) and 0xFF
            var g = (px ushr 8) and 0xFF
            var b = px and 0xFF

            when (keyType) {
                BgKeyType.MAGENTA -> {
                    val spill = (if (r < b) r else b) - g
                    if (spill > 0) {
                        val factor = ((spill - 10) / 70f).coerceIn(0f, 1f)
                        a = (a * (1f - factor * 0.85f)).roundToInt().coerceIn(0, 255)
                        val cap = (g + 16).coerceAtMost(255)
                        if (r > cap) r = cap
                        if (b > cap) b = cap
                    }
                }
                BgKeyType.GREEN -> {
                    val rbMax = if (r > b) r else b
                    val spill = g - rbMax
                    if (spill > 0) {
                        val factor = ((spill - 10) / 70f).coerceIn(0f, 1f)
                        a = (a * (1f - factor * 0.85f)).roundToInt().coerceIn(0, 255)
                        val cap = (rbMax + 16).coerceAtMost(255)
                        if (g > cap) g = cap
                    }
                }
                BgKeyType.WHITE -> {
                    val minC = minOf(r, minOf(g, b))
                    val maxC = maxOf(r, maxOf(g, b))
                    if (minC > 205 && (maxC - minC) < 35) {
                        val factor = ((minC - 205) / 45f).coerceIn(0f, 1f)
                        a = (a * (1f - factor * 0.8f)).roundToInt().coerceIn(0, 255)
                    }
                }
                BgKeyType.NONE -> Unit
            }
            pixels[idx] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }

        src.setRGB(0, 0, w, h, pixels, 0, w)
        return src
    }
}
