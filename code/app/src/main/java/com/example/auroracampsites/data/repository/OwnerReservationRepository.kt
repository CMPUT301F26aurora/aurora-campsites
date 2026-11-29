package com.example.auroracampsites.data.repository

import com.example.auroracampsites.data.models.Reservation
import com.example.auroracampsites.data.models.Campsite
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

/** US 02.08.01 - View and reject reservations for owned campsites. */
class OwnerReservationRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {
    suspend fun loadReservations(ownerId: String): List<Reservation> {
        require(ownerId.isNotBlank())
        val sites = db.collection("campsites").whereEqualTo("ownerID", ownerId).get(Source.SERVER).await()
        return sites.documents.filterNot { it.getBoolean("deleted") == true || it.getBoolean("isDeleted") == true }
            .flatMap { site ->
                db.collection("reservations").whereEqualTo("campsiteId", site.id).get(Source.SERVER).await()
                    .documents.map { requireNotNull(it.toObject(Reservation::class.java)).copy(id = it.id) }
            }.sortedBy { it.startDate }
    }

    suspend fun rejectReservation(ownerId: String, reservationId: String) {
        require(ownerId.isNotBlank() && reservationId.isNotBlank())
        val ref = db.collection("reservations").document(reservationId)
        db.runTransaction { tx ->
            val reservation = requireNotNull(tx.get(ref).toObject(Reservation::class.java)) { "Reservation not found." }
            check(reservation.status == "ACTIVE") { "Reservation is not active." }
            val date = LocalDate.parse(reservation.startDate)
            check(!date.isBefore(LocalDate.now())) { "Past reservations cannot be rejected." }
            check(reservation.campsiteId.isNotBlank() && reservation.lotteryId.isNotBlank() && reservation.userId.isNotBlank() && reservation.startDate == date.toString() && reservation.endDate == reservation.startDate) { "Unsupported legacy reservation." }
            val siteRef = db.collection("campsites").document(reservation.campsiteId)
            val snapshot = tx.get(siteRef)
            val site = requireNotNull(snapshot.toObject(Campsite::class.java)) { "Campsite not found." }
            check(site.ownerID == ownerId) { "Not your campsite." }
            check(!site.isDeleted && snapshot.getBoolean("deleted") != true && snapshot.getBoolean("isDeleted") != true) { "Campsite removed." }
            val entry = tx.get(db.collection("lotteries").document(reservation.lotteryId).collection("waitlist").document(reservation.userId))
            check(entry.getString("entrantID") == reservation.userId && entry.getString("reservationId") == reservationId) { "Reservation claim could not be verified." }
            check(reservation.startDate in site.bookedDates) { "Date lock could not be verified." }
            tx.update(ref, "status", "REJECTED")
            tx.update(siteRef, "bookedDates", site.bookedDates.filterNot { it == reservation.startDate })
            // Preserve the lottery claim to prevent repeat bookings in the same round.
        }.await()
    }
}
