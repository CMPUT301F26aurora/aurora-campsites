package com.example.auroracampsites.data.models

import com.google.firebase.Timestamp

/** Image metadata model contributed by Misko. */
data class Image(
    val id: String = "",
    val downloadUrl: String = "",
    val imageDescription: String = "",
    val uploadedBy: String = "",
    val uploadedAt: Timestamp? = null
)
