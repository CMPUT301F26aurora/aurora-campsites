package com.example.auroracampsites.data.repository

import com.example.auroracampsites.data.models.WaitList
import com.example.auroracampsites.data.models.Lottery
import com.example.auroracampsites.data.models.memberSiteIds
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

/** Stores entrants separately for each lottery round. */
class WaitListRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {
    private fun lotteryRef(id: String) = db.collection("lotteries").document(id)

    suspend fun getActiveLottery(campsiteId: String): Lottery? {
        require(campsiteId.isNotBlank())
        val site = db.collection("campsites").document(campsiteId).get().await()
        if (site.getBoolean("isDeleted") == true || site.getBoolean("deleted") == true) return null
        val id = site.getString("activeLotteryId")?.takeIf { it.isNotBlank() } ?: return null
        val lottery = lotteryRef(id).get().await().toObject(Lottery::class.java)?.copy(id = id)
        return lottery?.takeIf { campsiteId in it.memberSiteIds() }
    }

    fun registrationOpen(lottery: Lottery): Boolean {
        val today = LocalDate.now()
        return lottery.status == "REGISTRATION" &&
                !today.isBefore(LocalDate.parse(lottery.registrationStart)) &&
                !today.isAfter(LocalDate.parse(lottery.registrationEnd))
    }

    suspend fun joinWaitList(campsiteId: String, userId: String, lotteryId: String) {
        changeEntry(campsiteId, userId, lotteryId, true)
    }

    suspend fun leaveWaitList(campsiteId: String, userId: String, lotteryId: String) {
        changeEntry(campsiteId, userId, lotteryId, false)
    }

    private suspend fun changeEntry(campsiteId: String, userId: String, lotteryId: String, join: Boolean) {
        require(campsiteId.isNotBlank() && userId.isNotBlank() && lotteryId.isNotBlank())
        val siteRef = db.collection("campsites").document(campsiteId)
        val roundRef = lotteryRef(lotteryId)
        val entryRef = roundRef.collection("waitlist").document(userId)
        db.runTransaction { tx ->
            val site = tx.get(siteRef)
            val round = requireNotNull(tx.get(roundRef).toObject(Lottery::class.java))
            val entry = tx.get(entryRef)
            check(site.getBoolean("isDeleted") != true && site.getBoolean("deleted") != true) { "Campsite removed." }
            check(site.getString("activeLotteryId") == lotteryId && campsiteId in round.memberSiteIds())
            check(registrationOpen(round)) { "Registration is closed." }
            if (join && !entry.exists()) {
                tx.set(entryRef, WaitList(userId, userId, Timestamp.now(), "Waiting"))
            } else if (!join && entry.exists()) {
                check(entry.getString("status") == "Waiting")
                tx.delete(entryRef)
            }
            // Update the parent so a future draw can detect concurrent membership changes.
            if ((join && !entry.exists()) || (!join && entry.exists())) {
                tx.update(roundRef, "membershipVersion", com.google.firebase.firestore.FieldValue.increment(1L))
            }
        }.await()
    }

    suspend fun getWaitListEntry(campsiteId: String, userId: String, lotteryId: String? = null): WaitList? {
        require(userId.isNotBlank())
        val id = lotteryId ?: getActiveLottery(campsiteId)?.id ?: return null
        val round = lotteryRef(id).get().await()
        if (campsiteId !in (round.toObject(Lottery::class.java)?.memberSiteIds() ?: emptyList())) return null
        val doc = lotteryRef(id).collection("waitlist").document(userId).get().await()
        return doc.toObject(WaitList::class.java)?.copy(id = doc.id)
    }

    suspend fun getUserWaitListEntries(userId: String): List<Pair<Lottery, WaitList>> {
        require(userId.isNotBlank())
        val docs = db.collectionGroup("waitlist").whereEqualTo("entrantID", userId).get().await()
        val results = mutableListOf<Pair<Lottery, WaitList>>()
        for (doc in docs.documents) {
            val parent = doc.reference.parent.parent ?: continue
            if (parent.parent.path != "lotteries") continue
            val round = parent.get().await().toObject(Lottery::class.java)?.copy(id = parent.id) ?: continue
            val entry = doc.toObject(WaitList::class.java)?.copy(id = doc.id) ?: continue
            results.add(round to entry)
        }
        return results
    }
    /** US 01.04.03 - Decline an unclaimed win and randomly promote an eligible entrant. */
    suspend fun declineWin(campsiteId: String, userId: String, lotteryId: String) {
        require(campsiteId.isNotBlank() && userId.isNotBlank() && lotteryId.isNotBlank())
        val roundRef = lotteryRef(lotteryId)
        val siteRef = db.collection("campsites").document(campsiteId)
        val entryRef = roundRef.collection("waitlist").document(userId)
        val candidates = roundRef.collection("waitlist")
            .whereEqualTo("status", "Lost")
            .get(com.google.firebase.firestore.Source.SERVER).await().documents
            .map { it.reference }.shuffled(java.util.Random())
        db.runTransaction { tx ->
            val site = tx.get(siteRef)
            val roundDoc = tx.get(roundRef)
            val round = requireNotNull(roundDoc.toObject(Lottery::class.java))
            val entry = tx.get(entryRef)
            check(site.exists() && site.getBoolean("deleted") != true && site.getBoolean("isDeleted") != true)
            check(site.getString("activeLotteryId") == lotteryId && campsiteId in round.memberSiteIds() && round.ownerId == site.getString("ownerID")) { "Lottery is no longer active." }
            check(round.status == "DRAWN" && !LocalDate.now().isAfter(LocalDate.parse(round.bookingEnd))) { "Lottery is closed." }
            check(entry.getString("entrantID") == userId && entry.getString("status") == "Won") { "No winning entry." }
            check(entry.getString("reservationId").isNullOrBlank()) { "You have already booked." }
            val replacement = candidates.asSequence().map { tx.get(it) }.firstOrNull {
                it.exists() && it.getString("status") == "Lost" &&
                        it.getString("entrantID") == it.id && it.id != userId &&
                        it.getString("reservationId").isNullOrBlank()
            }
            val count = requireNotNull(roundDoc.getLong("winnerCount")) { "Winner count unavailable." }
            check(count > 0 && count <= round.numberOfWinners.toLong()) { "Invalid winner count." }
            tx.update(entryRef, "status", "Declined")
            if (replacement != null) tx.update(replacement.reference, "status", "Won")
            tx.update(roundRef, "winnerCount", if (replacement == null) count - 1 else count)
        }.await()
    }
}
