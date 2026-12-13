package com.oshostream.app.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.drawable.toBitmapOrNull
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Shares OshoStream's 25% RAM + 200 MB Coil disk cache with MediaLibrarySession
 * so notification, lockscreen, and Android Auto artwork never triggers duplicate HTTP fetches.
 */
@UnstableApi
class CoilBitmapLoader(
    private val context: Context,
    private val scope: CoroutineScope
) : BitmapLoader {

    override fun supportsMimeType(mimeType: String): Boolean = true

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        scope.launch(Dispatchers.IO) {
            runCatching {
                BitmapFactory.decodeByteArray(data, 0, data.size)
                    ?: error("Failed to decode notification bitmap bytes")
            }.onSuccess { future.set(it) }
                .onFailure { future.setException(it) }
        }
        return future
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        scope.launch(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(uri)
                    .allowHardware(false)
                    .build()
                val result = context.imageLoader.execute(request) as? SuccessResult
                    ?: error("Failed to load artwork from Coil for $uri")
                result.drawable.toBitmapOrNull()
                    ?: error("Drawable had null bitmap for $uri")
            }.onSuccess { future.set(it) }
                .onFailure { future.setException(it) }
        }
        return future
    }
}
