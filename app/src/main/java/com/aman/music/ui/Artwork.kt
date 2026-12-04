package com.aman.music.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aman.music.ui.theme.PurpleDeep
import com.aman.music.ui.theme.Surface2
import com.aman.music.ui.theme.motion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

const val ART_THUMB = 160
const val ART_CARD = 360
const val ART_FULL = 1000

/** Memory-bounded artwork cache. Holds only bitmaps (no Context), remembers files with no embedded art, limits parallel reads. */
object ArtworkCache {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 10).toInt().coerceAtLeast(4 shl 20)) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val none = HashSet<String>()
    private val gate = Semaphore(3)
    private fun key(uri: String, px: Int) = "$uri#$px"

    fun peek(uri: String, px: Int): Bitmap? = synchronized(cache) { cache.get(key(uri, px)) }

    suspend fun load(ctx: Context, uri: String, px: Int): Bitmap? {
        synchronized(cache) {
            cache.get(key(uri, px))?.let { return it }
            if (uri in none) return null
        }
        return gate.withPermit {
            withContext(Dispatchers.IO) {
                val r = MediaMetadataRetriever()
                try {
                    r.setDataSource(ctx, Uri.parse(uri))
                    val b = r.embeddedPicture
                    if (b == null) { synchronized(cache) { none.add(uri) }; null }
                    else {
                        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(b, 0, b.size, o)
                        var s = 1
                        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= px) s *= 2
                        val bmp = BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = s })
                        bmp?.also { synchronized(cache) { cache.put(key(uri, px), it) } }
                    }
                } catch (e: Exception) { null } finally { runCatching { r.release() } }
            }
        }
    }
}

@Composable
fun Artwork(
    uri: String?, px: Int, modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp), iconSize: Dp = 24.dp, fade: Boolean = false
) {
    val ctx = LocalContext.current.applicationContext
    val bmp by produceState<Bitmap?>(uri?.let { ArtworkCache.peek(it, px) }, uri, px) {
        value = if (uri == null) null else ArtworkCache.peek(uri, px) ?: ArtworkCache.load(ctx, uri, px)
    }
    val img = remember(bmp) { bmp?.asImageBitmap() }
    Box(modifier.clip(shape).background(Brush.linearGradient(listOf(PurpleDeep, Surface2))), Alignment.Center) {
        if (fade) Crossfade(img, animationSpec = motion(tween(300)), label = "art") { ArtContent(it, iconSize) }
        else ArtContent(img, iconSize)
    }
}

@Composable
private fun ArtContent(img: ImageBitmap?, iconSize: Dp) {
    if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    else Icon(Icons.Filled.MusicNote, null, Modifier.size(iconSize), tint = Color.White.copy(alpha = .8f))
}
