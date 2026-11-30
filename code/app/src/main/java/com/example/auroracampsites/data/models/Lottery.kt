package com.example.auroracampsites.data.models

/**
 * Stores the configuration of a campsite lottery.
 * @property id Unique lottery ID.
 * @property campsiteId Primary campsite ID.
 * @property ownerId Lottery owner ID.
 * @property registrationStart Registration start date.
 * @property registrationEnd Registration end date.
 * @property bookingStart Booking period start date.
 * @property bookingEnd Booking period end date.
 * @property numberOfWinners Number of winners.
 * @property status Current lottery status.
 * @property campsiteIds Campsites included in this lottery.
 */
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
