package com.example.auroracampsites.data.models

data class UploadedImage(
    val id: String = "",
    val sourceType: String = "",
    val sourceId: String = "",
    val imageData: String = "",
    val uploadedAt: Long = 0L
)