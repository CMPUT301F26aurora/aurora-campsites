package com.example.auroracampsites.data.models

/** Stores the configuration of one campsite lottery.
 * @property id The unique ID of the lottery.
 * @property campsiteId The ID of the campsite.
 * @property ownerId The ID of the lottery owner.
 * @property registrationStart The start time of the reservation.
 * @property registrationEnd The end time of the reservation.
 * @property bookingStart The start time of the booking period.
 * @property bookingEnd The end time of the booking period.
 * @property numberOfWinners The possible number of winners.
 * @property status The status of the lottery.
 *  */
data class Lottery(
    val id: String = "",
    val campsiteId: String = "",
    val ownerId: String = "",
    val registrationStart: String = "",
    val registrationEnd: String = "",
    val bookingStart: String = "",
    val bookingEnd: String = "",
    val numberOfWinners: Int = 0,
    val status: String = "REGISTRATION"
)
