package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

private const val DATA_URI_PREFIX = "data:image/jpeg;base64,"
private const val MAX_PHOTO_DIMENSION_PX = 512
private const val JPEG_QUALITY = 68

/**
 * Decodes a photo picked via the zero-permission Android Photo Picker,
 * resizes it down safely, re-encodes as clean JPEG (stripping EXIF/GPS metadata),
 * and returns a compact data URI ready for storage until CDN S3 URLs are enabled on ayurbot-backend.
 */
suspend fun encodePickedReviewPhoto(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        var sample = 1
        while (max(bounds.outWidth / sample, bounds.outHeight / sample) > MAX_PHOTO_DIMENSION_PX * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return@runCatching null

        val maxDim = max(decoded.width, decoded.height)
        val scaled = if (maxDim > MAX_PHOTO_DIMENSION_PX) {
            val ratio = MAX_PHOTO_DIMENSION_PX.toFloat() / maxDim.toFloat()
            val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
            val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val out = ByteArrayOutputStream()
        // Re-encoding bitmap strips EXIF/location metadata automatically for user privacy
        scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        scaled.recycle()
        val bytes = out.toByteArray()
        if (bytes.size > 140_000) return@runCatching null
        DATA_URI_PREFIX + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }.getOrNull()
}

private fun decodeDataUriBitmap(raw: String): Bitmap? {
    if (!raw.startsWith(DATA_URI_PREFIX)) return null
    return runCatching {
        val b64 = raw.removePrefix(DATA_URI_PREFIX)
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

@Composable
fun ReviewPhotoThumbnail(
    photoRef: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    onClick: (() -> Unit)? = null
) {
    val bmp = remember(photoRef) { decodeDataUriBitmap(photoRef) }
    val baseModifier = modifier
        .size(size)
        .clip(RoundedCornerShape(10.dp))
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = baseModifier
        )
    } else {
        AsyncImage(
            model = photoRef,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = baseModifier
        )
    }
}

@Composable
fun ReviewPhotoStrip(
    photoRefs: List<String>,
    onPhotoClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    thumbSize: Dp = 64.dp
) {
    if (photoRefs.isEmpty()) return
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        itemsIndexed(photoRefs) { idx, ref ->
            ReviewPhotoThumbnail(
                photoRef = ref,
                contentDescription = "Review photo ${idx + 1}",
                size = thumbSize,
                onClick = { onPhotoClick(ref) },
                modifier = Modifier.testTag("review_photo_$idx")
            )
        }
    }
}

@Composable
fun ReviewPhotoViewerDialog(
    photoRef: String,
    onDismiss: () -> Unit
) {
    val bmp = remember(photoRef) { decodeDataUriBitmap(photoRef) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f))
                .clickable(onClick = onDismiss)
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Full review photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp)
                        .align(Alignment.Center)
                        .padding(16.dp)
                )
            } else {
                AsyncImage(
                    model = photoRef,
                    contentDescription = "Full review photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp)
                        .align(Alignment.Center)
                        .padding(16.dp)
                )
            }
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(20.dp)
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close photo viewer",
                        tint = Color.White
                    )
                }
            }
        }
    }
}
