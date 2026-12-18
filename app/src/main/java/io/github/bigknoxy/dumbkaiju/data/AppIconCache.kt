package io.github.bigknoxy.dumbkaiju.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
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
                val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, ICON_SIZE_PX, ICON_SIZE_PX)
                drawable.draw(canvas)
                bitmap.asImageBitmap().also { imageBitmap ->
                    cache.put(packageName, imageBitmap)
                }
            }.getOrNull()
        }
    }
}
