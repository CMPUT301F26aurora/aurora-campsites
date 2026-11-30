package com.example.auroracampsites.data.models

import com.google.firebase.Timestamp

/** Stores the configuration of uploaded images.
 * @property id The unique ID of the message.
 * @property downloadUrl The url of the download.
 * @property imageDescription The text description of the image.
 * @property uploadedBy The ID of the user who uploaded said image.
 * @property uploadedAt The timestamp when the image was uploaded..
 *  */

data class Image(
    val id: String = "",
    val downloadUrl: String = "",
    val imageDescription: String = "",
    val uploadedBy: String = "",
    val uploadedAt: Timestamp? =null
)