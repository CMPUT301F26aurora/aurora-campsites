package com.example.auroracampsites.data.models

/** Stores the configuration of one campsite lottery. */
data class Lottery(
    val id: String = "",
    val campsiteId: String = "",
    val ownerId: String = "",
    val registrationStart: String = "",
    val registrationEnd: String = "",
    val bookingStart: String = "",
    val bookingEnd: String = "",
    val numberOfWinners: Int = 0,
    val status: String = "REGISTRATION",
    val campsiteIds: List<String> = emptyList()
)

/** Supports legacy single-site rounds. */
fun Lottery.memberSiteIds(): List<String> = (listOf(campsiteId) + campsiteIds).filter { it.isNotBlank() }.distinct()
