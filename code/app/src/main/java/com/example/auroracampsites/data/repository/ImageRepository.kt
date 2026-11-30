package com.example.auroracampsites.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.auroracampsites.data.models.UploadedImage
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class ImageRepository {

    private val db = Firebase.firestore
    private val imagesRef = db.collection("images")

    suspend fun uploadImage(
        context: Context,
        uri: Uri,
        sourceType: String,
        sourceId: String
    ) {
        val imageData = withContext(Dispatchers.IO) {
            encodeImage(context, uri)
        }

        val docRef = imagesRef.document()

        val image = UploadedImage(
            id = docRef.id,
            sourceType = sourceType,
            sourceId = sourceId,
            imageData = imageData,
            uploadedAt = System.currentTimeMillis()
        )

        docRef.set(image).await()
    }

    suspend fun fetchImages(): List<UploadedImage> {
        val snapshot = imagesRef.get().await()
        return snapshot.toObjects(UploadedImage::class.java)
    }

    suspend fun deleteImage(image: UploadedImage) {
        imagesRef.document(image.id).delete().await()
    }

    private fun encodeImage(
        context: Context,
        uri: Uri
    ): String {
        val options = BitmapFactory.Options()
        options.inJustDecodeBounds = true

        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }

        require(options.outWidth > 0 && options.outHeight > 0)

        var sampleSize = 1

        while (options.outWidth / sampleSize > 800 ||
            options.outHeight / sampleSize > 800) {
            sampleSize *= 2
        }

        options.inJustDecodeBounds = false
        options.inSampleSize = sampleSize

        val bitmap = context.contentResolver
            .openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: throw IllegalArgumentException("Invalid image")

        val outputStream = ByteArrayOutputStream()

        bitmap.compress(
            Bitmap.CompressFormat.JPEG,
            70,
            outputStream
        )

        val imageData = Base64.encodeToString(
            outputStream.toByteArray(),
            Base64.NO_WRAP
        )

        bitmap.recycle()

        require(imageData.length <= 900000) {
            "Image is too large"
        }

        return imageData
    }

    fun decodeImage(imageData: String): Bitmap? {
        return try {
            val bytes = Base64.decode(
                imageData,
                Base64.DEFAULT
            )

            BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size
            )
        } catch (e: Exception) {
            null
        }
    }
}