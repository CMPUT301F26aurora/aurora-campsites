package com.example.auroracampsites.data.repository

import com.example.auroracampsites.data.models.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

/** US 01.05.02, US 02.10.01 and 02.12.01 - In-app communications & confirmation notifications. */
class CommunicationRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {
    suspend fun sendReservationConfirmationNotification(userId: String, reservation: Reservation) {
        require(userId.isNotBlank() && reservation.id.isNotBlank())
        val ref = db.collection("notifications").document()
        val summary = "Booking Confirmed (${reservation.id}): ${reservation.campsiteName} at ${reservation.location}, ${reservation.startDate} to ${reservation.endDate} ($${reservation.price})"
        ref.set(
            mapOf(
                "id" to ref.id,
                "recipientID" to userId,
                "entrantID" to userId,
                "message" to summary,
                "sentAt" to FieldValue.serverTimestamp(),
                "type" to "BOOKING_CONFIRMATION",
                "status" to "SENT"
            )
        ).await()
    }

    suspend fun getLatestInboxTimestampSeconds(userId: String): Long {
        if (userId.isBlank()) return 0L
        val latestNotif = notifications(userId).maxOfOrNull { it.sentAt?.seconds ?: 0L } ?: 0L
        val latestMsg = messages(userId).maxOfOrNull { it.timeSent?.seconds ?: 0L } ?: 0L
        return maxOf(latestNotif, latestMsg)
    }

    suspend fun sendMessage(owner: String, reservationId: String, body: String) {
        require(body.isNotBlank() && body.length <= 1000)
        val ref = db.collection("messages").document()
        db.runTransaction { tx ->
            val booking = requireNotNull(tx.get(db.collection("reservations").document(reservationId)).toObject(Reservation::class.java))
            val site = tx.get(db.collection("campsites").document(booking.campsiteId))
            check(site.getString("ownerID") == owner && site.getBoolean("deleted") != true && site.getBoolean("isDeleted") != true)
            check(booking.status == "ACTIVE" && booking.userId.isNotBlank())
            check(tx.get(db.collection("users").document(booking.userId)).exists()) { "Recipient not found." }
            tx.set(ref, mapOf("id" to ref.id, "reservationID" to reservationId, "senderID" to owner, "recipientID" to booking.userId, "message" to body.trim(), "timeSent" to FieldValue.serverTimestamp()))
        }.await()
    }

    suspend fun notifyWaitlist(owner: String, lotteryId: String, body: String): Int {
        require(body.isNotBlank() && body.length <= 1000)
        val roundRef = db.collection("lotteries").document(lotteryId)
        val before = roundRef.get(Source.SERVER).await()
        val entries = roundRef.collection("waitlist").get(Source.SERVER).await().documents
        check(entries.size <= 499) { "Waitlist too large for one send." }
        return db.runTransaction { tx ->
            val round = tx.get(roundRef)
            check(round.getString("ownerId") == owner && round.getString("status") in listOf("REGISTRATION", "DRAWN"))
            val site = tx.get(db.collection("campsites").document(requireNotNull(round.getString("campsiteId"))))
            check(site.getString("ownerID") == owner && site.getString("activeLotteryId") == lotteryId && site.getBoolean("deleted") != true && site.getBoolean("isDeleted") != true)
            check((round.getLong("membershipVersion") ?: 0L) == (before.getLong("membershipVersion") ?: 0L)) { "Waitlist changed. Retry." }
            val recipients = entries.map { tx.get(it.reference) }.filter { it.exists() && it.getString("entrantID") == it.id && it.getString("status") in listOf("Waiting", "Won", "Lost") }.map { it.id }.distinct().filter {
                val user = tx.get(db.collection("users").document(it))
                user.exists() && user.getBoolean("notificationsEnabled") != false
            }
            recipients.forEach { id ->
                val ref = db.collection("notifications").document()

                tx.set(
                    ref,
                    mapOf(
                        "id" to ref.id,
                        "recipientID" to id,
                        "entrantID" to owner,
                        "message" to body.trim(),
                        "sentAt" to FieldValue.serverTimestamp(),
                        "type" to "WAITLIST",
                        "status" to "SENT"
                    )
                )
            }
            recipients.size
        }.await()
    }

    suspend fun notifications(id: String): List<Notification> = db.collection("notifications").whereEqualTo("recipientID", id).get(Source.SERVER).await().documents.mapNotNull { it.toObject(Notification::class.java) }
    suspend fun messages(id: String): List<Message> = db.collection("messages").whereEqualTo("recipientID", id).get(Source.SERVER).await().documents.mapNotNull { it.toObject(Message::class.java) }

    suspend fun fetchAllNotifications(): List<Notification> {
        val snapshot = db.collection("notifications")
            .get(Source.SERVER)
            .await()

        return snapshot.toObjects(Notification::class.java)
            .sortedByDescending { it.sentAt }
    }

    suspend fun fetchAllMessages(): List<Message> {
        val snapshot = db.collection("messages")
            .get(Source.SERVER)
            .await()

        return snapshot.toObjects(Message::class.java)
            .sortedByDescending { it.timeSent }
    }
    suspend fun fetchSentNotifications(ownerId: String): List<Notification> {
        if (ownerId.isBlank()) {
            return emptyList()
        }

        val snapshot = db.collection("notifications")
            .whereEqualTo("entrantID", ownerId)
            .get(Source.SERVER)
            .await()

        return snapshot.toObjects(Notification::class.java)
            .filter { it.type == "WAITLIST" }
            .sortedByDescending { it.sentAt }
    }
    suspend fun getMessageReservation(reservationId: String): Reservation? {
        if (reservationId.isBlank()) {
            return null
        }

        val snapshot = db.collection("reservations")
            .document(reservationId)
            .get(Source.SERVER)
            .await()

        return snapshot.toObject(Reservation::class.java)
    }

}