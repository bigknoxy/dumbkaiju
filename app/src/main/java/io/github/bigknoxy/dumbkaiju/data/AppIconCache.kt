package io.github.bigknoxy.dumbkaiju.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AppIconCache {

    private const val ICON_SIZE_PX = 96
    private const val MAX_CACHED_ICONS = 48

    private val cache = LruCache<String, ImageBitmap>(MAX_CACHED_ICONS)

    fun getCached(packageName: String): ImageBitmap? = cache.get(packageName)

    suspend fun loadIcon(context: Context, packageName: String): ImageBitmap? {
        cache.get(packageName)?.let { return it }

        return withContext(Dispatchers.IO) {
            cache.get(packageName)?.let { return@withContext it }

            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val bitmap = renderGlyphBitmap(drawable)
                bitmap.asImageBitmap().also { imageBitmap ->
                    cache.put(packageName, imageBitmap)
                }
            }.getOrNull()
        }
    }

    private fun renderGlyphBitmap(drawable: Drawable): Bitmap {
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val foreground = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            drawable.foreground
        } else {
            null
        }

        if (foreground != null) {
            // AdaptiveIconDrawable layers are 108dp with a 72dp visible viewport (18dp inset per side).
            // Expanding bounds crops the outer safe-zone margin so the foreground glyph fills the 96x96 canvas.
            val bleed = (ICON_SIZE_PX * 0.23f).toInt()
            foreground.setBounds(-bleed, -bleed, ICON_SIZE_PX + bleed, ICON_SIZE_PX + bleed)
            foreground.draw(canvas)
        } else {
            drawable.setBounds(0, 0, ICON_SIZE_PX, ICON_SIZE_PX)
            drawable.draw(canvas)
        }

        normalizeGlyphLuminance(bitmap)
        return bitmap
    }

    /**
     * Normalizes glyph RGB luminance while preserving alpha so monochrome (black/white/colored)
     * and multi-tone foreground glyphs remain crisp and high-contrast under all Kaiju themes.
     */
    private fun normalizeGlyphLuminance(bitmap: Bitmap) {
        val width = bitmap.width
        val height = bitmap.height
        val totalPixels = width * height
        val pixels = IntArray(totalPixels)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        var opaqueCount = 0
        var transparentCount = 0
        var minLum = 1f
        var maxLum = 0f
        var lumSum = 0.0
        var borderOpaqueCount = 0
        var borderLumSum = 0.0

        for (y in 0 until height) {
            val rowOffset = y * width
            val isBorderY = y == 0 || y == height - 1
            for (x in 0 until width) {
                val argb = pixels[rowOffset + x]
                val alpha = (argb ushr 24) and 0xFF
                if (alpha < 32) {
                    transparentCount++
                    continue
                }
                if (alpha < 128) continue

                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f

                opaqueCount++
                lumSum += lum
                if (lum < minLum) minLum = lum
                if (lum > maxLum) maxLum = lum

                if (isBorderY || x == 0 || x == width - 1) {
                    borderOpaqueCount++
                    borderLumSum += lum
                }
            }
        }

        if (opaqueCount == 0) return

        val avgLum = (lumSum / opaqueCount).toFloat()
        val lumRange = maxLum - minLum
        val hasTransparentBackdrop = transparentCount > totalPixels * 0.08f
        val borderAvgLum = if (borderOpaqueCount > 0) (borderLumSum / borderOpaqueCount).toFloat() else avgLum

        val invertDarkGlyph: Boolean
        val flatFullBright: Boolean
        val outMin: Float

        if (hasTransparentBackdrop) {
            flatFullBright = lumRange < 0.14f
            invertDarkGlyph = !flatFullBright && avgLum < 0.30f && maxLum < 0.55f
            outMin = 0.45f
        } else {
            flatFullBright = lumRange < 0.12f
            invertDarkGlyph = !flatFullBright && borderAvgLum > 0.65f && lumRange > 0.15f
            outMin = if (invertDarkGlyph) 0.05f else 0.15f
        }

        for (i in pixels.indices) {
            val argb = pixels[i]
            val alpha = (argb ushr 24) and 0xFF
            if (alpha == 0) continue

            val outLum = if (flatFullBright) {
                1f
            } else {
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
                val normalized = ((lum - minLum) / lumRange.coerceAtLeast(0.001f)).coerceIn(0f, 1f)
                val oriented = if (invertDarkGlyph) 1f - normalized else normalized
                outMin + oriented * (1f - outMin)
            }

            val v = (outLum * 255f + 0.5f).toInt().coerceIn(0, 255)
            pixels[i] = (alpha shl 24) or (v shl 16) or (v shl 8) or v
        }

        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    }
}
