package com.example.auroracampsites.ui.screens

import android.content.Context
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Bounded JPEG encoding for the course project's Firestore-only storage. */
internal suspend fun encodePhoto(context: Context, uri: Uri, maxSide: Int): String = withContext(Dispatchers.IO) {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Invalid image." }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide * 2) sample *= 2
    val bitmap = requireNotNull(context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    }) { "Unable to read image." }
    val ratio = minOf(1.0, maxSide.toDouble() / maxOf(bitmap.width, bitmap.height))
    val scaled = Bitmap.createScaledBitmap(bitmap, maxOf(1, (bitmap.width * ratio).toInt()), maxOf(1, (bitmap.height * ratio).toInt()), true)
    try {
        for (quality in listOf(85, 70, 55, 40, 25, 10)) {
            val bytes = ByteArrayOutputStream().use { stream ->
                check(scaled.compress(Bitmap.CompressFormat.JPEG, quality, stream))
                stream.toByteArray()
            }
            if (bytes.size <= 150 * 1024) return@withContext Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
        error("Image too large. Choose a smaller image.")
    } finally {
        if (scaled !== bitmap) scaled.recycle()
        bitmap.recycle()
    }
}
internal suspend fun decodePhoto(value: String) = withContext(Dispatchers.IO) {
    if (value.isBlank() || value.length > 204800) null else try {
        val bytes = Base64.decode(value, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: IllegalArgumentException) { null }
}
@Composable
internal fun SavedCampsitePhoto(value: String) {
    var bitmap by remember(value) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(value) { bitmap = decodePhoto(value) }
    bitmap?.let { Image(it, "Campsite photo", Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.Fit) }
}
