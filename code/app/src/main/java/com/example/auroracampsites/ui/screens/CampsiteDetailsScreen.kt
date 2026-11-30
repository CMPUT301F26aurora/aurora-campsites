package com.example.auroracampsites.ui.screens

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.auroracampsites.data.models.Campsite
import com.example.auroracampsites.data.models.Lottery
import com.example.auroracampsites.data.models.Reservation
import com.example.auroracampsites.data.models.generateQRCode
import com.example.auroracampsites.data.models.memberSiteIds
import com.example.auroracampsites.data.repository.CampsiteRepository
import com.example.auroracampsites.data.repository.LotteryRepository
import com.example.auroracampsites.data.repository.ReservationRepo
import com.example.auroracampsites.data.repository.UserRepository
import com.example.auroracampsites.data.repository.WaitListRepository
import com.example.auroracampsites.data.session.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private fun buildQrInfoForSite(site: Campsite): String = """
    Campsite Name: ${site.name}
    Location: ${site.location}
    Rating: ${site.rating}
    Max Occupancy: ${site.maxOccupancy}
    Description: ${site.description}
    Amenities: ${site.amenities}
    Don't wait: Book today with Aurora Campsites!
""".trimIndent()

@Composable
fun CampsiteDetailsScreen(
    navController: NavController,
    campsite: Campsite = Campsite(),
    onBackClick: () -> Unit = { navController.popBackStack() }
) {
    val coroutineScope = rememberCoroutineScope()
    val campsiteRepository = remember { CampsiteRepository() }
    val lotteryRepository = remember { LotteryRepository() }
    val reservationRepository = remember { ReservationRepo() }
    val context = LocalContext.current
    val currentUserId = remember(context) { UserSession.getCurrentUserId(context) }
    val userRepository = remember { UserRepository() }
    val waitListRepository = remember { WaitListRepository() }

    var activeLottery by remember(campsite.id) { mutableStateOf<Lottery?>(null) }
    var lotteryMemberSites by remember(campsite.id) { mutableStateOf<List<Campsite>>(emptyList()) }
    val isMultiSiteLottery = activeLottery != null && lotteryMemberSites.size > 1
    val displayedSites = remember(campsite, lotteryMemberSites, isMultiSiteLottery) {
        if (isMultiSiteLottery) lotteryMemberSites else listOf(campsite)
    }

    val registrationOpen = activeLottery?.let { waitListRepository.registrationOpen(it) } == true
    var waitListStatus by remember(campsite.id, currentUserId) { mutableStateOf<String?>(null) }
    var isWaitListLoading by remember(campsite.id) { mutableStateOf(true) }
    var isWaitListSubmitting by remember(campsite.id) { mutableStateOf(false) }
    var waitListError by remember(campsite.id) { mutableStateOf("") }
    var statusLoaded by remember(campsite.id) { mutableStateOf(false) }
    var refreshCount by remember(campsite.id) { mutableStateOf(0) }
    val hasJoinedLottery = waitListStatus == "Waiting"
    val hasWonLottery = statusLoaded && waitListStatus == "Won"
    val hasLostLottery = statusLoaded && waitListStatus == "Lost"
    var showLeaveConfirmation by remember(campsite.id) { mutableStateOf(false) }
    var showReservationDialog by remember(campsite.id) { mutableStateOf(false) }
    var hasAcceptedRules by remember(campsite.id, showReservationDialog) { mutableStateOf(false) }
    var selectedWinSite by remember(campsite.id, displayedSites) {
        mutableStateOf(displayedSites.firstOrNull() ?: campsite)
    }
    var selectedBookingDate by remember(campsite.id) {
        mutableStateOf(campsite.availableDates.firstOrNull { it !in campsite.bookedDates } ?: "")
    }
    var isBookingConfirmed by remember(campsite.id) { mutableStateOf(false) }
    var isBookingSubmitting by remember(campsite.id) { mutableStateOf(false) }
    var bookingError by remember(campsite.id) { mutableStateOf("") }
    var showQRCode by remember(campsite.id) { mutableStateOf(false) }

    LaunchedEffect(campsite.id, currentUserId, refreshCount) {
        isWaitListLoading = true
        statusLoaded = false
        waitListError = ""
        try {
            require(campsite.id.isNotBlank())
            val initialLottery = waitListRepository.getActiveLottery(campsite.id)
            if (initialLottery != null) {
                lotteryRepository.autoLotteryDraw(initialLottery.id)
            }
            val currentLottery = waitListRepository.getActiveLottery(campsite.id) ?: initialLottery
            activeLottery = currentLottery
            lotteryMemberSites = if (currentLottery != null) {
                currentLottery.memberSiteIds().mapNotNull { memberId ->
                    if (memberId == campsite.id) campsite
                    else runCatching { campsiteRepository.getCampsiteById(memberId) }.getOrNull()
                }
            } else {
                emptyList()
            }
            waitListStatus = currentLottery?.let {
                waitListRepository.getWaitListEntry(campsite.id, currentUserId, it.id)?.status
            }
            statusLoaded = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            waitListError = if (campsite.id.isBlank()) "Invalid campsite." else "Unable to load waitlist status."
        } finally {
            isWaitListLoading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onBackClick,
            modifier = Modifier.testTag("detailBackButton")
        ) {
            Text("Back to Search")
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isMultiSiteLottery) {
            val lottery = requireNotNull(activeLottery)

            Text(
                text = "Multiple Campsite Lottery",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Registration: ${lottery.registrationStart} to ${lottery.registrationEnd}",
                fontSize = 14.sp
            )
            Text(
                text = "Booking: ${lottery.bookingStart} to ${lottery.bookingEnd}",
                fontSize = 14.sp
            )
            Text(
                text = "Winners Selected: ${lottery.numberOfWinners}",
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            displayedSites.forEach { site ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SavedCampsitePhoto(site.imageBase64)
                        Text(text = site.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(text = "Location: ${site.location}", fontSize = 14.sp)
                        Text(
                            text = "Rating: ${site.rating} / 5.0   •$${site.price} / night",
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Max Occupancy: ${site.maxOccupancy}   •Available: ${site.availableDates}",
                            fontSize = 14.sp
                        )
                        if (site.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = "About: ${site.description}", fontSize = 14.sp)
                        }
                    }
                }
            }
        } else {
            SavedCampsitePhoto(campsite.imageBase64)

            Text(
                text = campsite.name,
                fontSize = 28.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Location: ${campsite.location}",
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Rating: ${campsite.rating} / 5.0          •$${campsite.price} / night",
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Max Occupancy: ${campsite.maxOccupancy}          •Available: ${campsite.availableDates}",
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Waitlist Capacity: ${campsite.waitlistCapacity ?: "Unlimited"}",
                fontSize = 16.sp
            )


            activeLottery?.let { lottery ->
                val includedNames = if (lotteryMemberSites.isNotEmpty()) {
                    lotteryMemberSites.joinToString(", ") { it.name }
                } else {
                    lottery.memberSiteIds().joinToString(", ")
                }

                Spacer(modifier = Modifier.height(16.dp))

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lotteryInfoCard")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Active Campsite Lottery",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Included Campsites: $includedNames",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Registration: ${lottery.registrationStart} to ${lottery.registrationEnd}",
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Booking: ${lottery.bookingStart} to ${lottery.bookingEnd}",
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Winners Selected: ${lottery.numberOfWinners}",
                            fontSize = 14.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "About this Campsite",
                fontSize = 20.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = campsite.description,
                fontSize = 14.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (isMultiSiteLottery) "Amenities by Campsite" else "Amenities",
            fontSize = 20.sp
        )
        Spacer(modifier = Modifier.height(8.dp))

        displayedSites.forEach { site ->
            if (isMultiSiteLottery) {
                Text(
                    text = site.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (site.amenities.isEmpty()) {
                Text(text = "• No amenities listed", fontSize = 14.sp)
            } else {
                site.amenities.forEach { amenity ->
                    Text(
                        text = "• $amenity",
                        fontSize = 14.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Waitlist / Lottery Action Section
        if (activeLottery != null && registrationOpen) {
            Button(
                onClick = {
                    if (hasJoinedLottery) {
                        showLeaveConfirmation = true
                    } else if (statusLoaded && !isWaitListSubmitting) {
                        isWaitListSubmitting = true
                        waitListError = ""
                        coroutineScope.launch {
                            try {
                                userRepository.getOrCreateUser(currentUserId)
                                waitListRepository.joinWaitList(campsite.id, currentUserId, requireNotNull(activeLottery).id)
                                waitListStatus = waitListRepository.getWaitListEntry(campsite.id, currentUserId, requireNotNull(activeLottery).id)?.status
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                statusLoaded = false
                                waitListError = "Unable to join waitlist. Refresh your status."
                            } finally {
                                isWaitListSubmitting = false
                            }
                        }
                    }
                },
                enabled = statusLoaded && !isWaitListLoading && !isWaitListSubmitting &&
                        (waitListStatus == null || hasJoinedLottery),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(if (hasJoinedLottery) "leaveWaitlistButton" else "joinWaitlistButton")
            ) {
                Text(
                    when {
                        isWaitListLoading -> "Loading..."
                        isWaitListSubmitting -> "Please wait..."
                        hasJoinedLottery -> "Leave Waitlist"
                        else -> "Join Waitlist"
                    }
                )
            }

            if (hasJoinedLottery) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "✓ You have successfully joined the waitlist for ${
                        if (isMultiSiteLottery) displayedSites.joinToString(" & ") { it.name } else campsite.name
                    }!",
                    fontSize = 14.sp,
                    modifier = Modifier.testTag("waitlistConfirmationText")
                )
            }
        } else if (activeLottery != null) {
            Button(
                onClick = {},
                enabled = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("waitlistFullButton")
            ) {
                Text("Registration Closed")
            }
        } else {
            Button(
                onClick = {},
                enabled = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("noLotteryButton")
            ) {
                Text("No Active Lottery")
            }
        }

        if (waitListError.isNotEmpty()) {
            Text(waitListError, color = MaterialTheme.colorScheme.error)
        }
        if (campsite.id.isNotBlank()) {
            Button(
                onClick = { refreshCount++ },
                enabled = !isWaitListLoading && !isWaitListSubmitting && !isBookingSubmitting
            ) { Text("Refresh lottery status") }
        }

        Button(
            onClick = { showQRCode = !showQRCode },
            modifier = Modifier.testTag("qrCodeButton")
        ) {
            Text(if (isMultiSiteLottery) "View QR Codes" else "View QR Code")
        }

        if (showQRCode) {
            displayedSites.forEach { site ->
                val info = remember(site) { buildQrInfoForSite(site) }
                val bitmap = remember(info) { runCatching { generateQRCode(info) }.getOrNull() }
                Spacer(modifier = Modifier.height(8.dp))
                Card(modifier = Modifier.fillMaxWidth().testTag("qrCodeCard_${site.id}")) {
                    Column(
                        Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("${site.name} QR code", fontWeight = FontWeight.Medium)
                        Spacer(modifier = Modifier.height(8.dp))
                        if (bitmap != null) {
                            Image(bitmap.asImageBitmap(), "${site.name} QR Campsite Code", Modifier.size(150.dp))
                        } else {
                            Text("Unable to generate QR code.")
                        }
                    }
                }
            }
        }

        // US 01.03.01, US 01.03.02 & US 01.04.02: Lottery Result Notifications ---
        if (hasWonLottery) {
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("winNotificationCard")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Congratulations! You won the lottery!",
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isMultiSiteLottery) {
                            "You won the multi-campsite lottery (${displayedSites.joinToString(" & ") { it.name }}). Please choose your campsite and reservation date to confirm."
                        } else {
                            "You have been selected for ${campsite.name}. Please select your reservation date to confirm."
                        },
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val initialSite = displayedSites.firstOrNull() ?: campsite
                            selectedWinSite = initialSite
                            selectedBookingDate = initialSite.availableDates.firstOrNull { it !in initialSite.bookedDates } ?: ""
                            bookingError = ""
                            showReservationDialog = true
                        },
                        enabled = !isBookingConfirmed && !isWaitListLoading && !isWaitListSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("claimReservationButton")
                    ) {
                        Text(
                            if (isBookingConfirmed) "Reservation Confirmed!"
                            else if (isMultiSiteLottery) "Choose Campsite & Booking Date"
                            else "Select & Confirm Booking Date"
                        )
                    }
                }
            }
        } else if (hasLostLottery) {
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loseNotificationCard")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Not Selected for ${
                            if (isMultiSiteLottery) displayedSites.joinToString(" & ") { it.name } else campsite.name
                        }",
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Thank you for participating in the lottery. Unfortunately, you were not selected for a reservation in this draw.",
                        fontSize = 14.sp
                    )
                }
            }
        }
    }

    // Leave Waitlist Confirmation Dialog
    if (showLeaveConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!isWaitListSubmitting) showLeaveConfirmation = false },
            title = { Text("Leave Waitlist") },
            text = { Text("Are you sure you want to leave the waitlist for ${campsite.name}?") },
            confirmButton = {
                Button(
                    onClick = {
                        if (!isWaitListSubmitting) {
                            isWaitListSubmitting = true
                            waitListError = ""
                            coroutineScope.launch {
                                try {
                                    waitListRepository.leaveWaitList(campsite.id, currentUserId, requireNotNull(activeLottery).id)
                                    waitListStatus = null
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    statusLoaded = false
                                    waitListError = "Unable to leave waitlist. Refresh your status."
                                } finally {
                                    isWaitListSubmitting = false
                                    showLeaveConfirmation = false
                                }
                            }
                        }
                    },
                    enabled = !isWaitListSubmitting,
                    modifier = Modifier.testTag("confirmLeaveButton")
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                Button(
                    onClick = { showLeaveConfirmation = false },
                    enabled = !isWaitListSubmitting,
                    modifier = Modifier.testTag("cancelLeaveButton")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // US 01.03.01 & US 01.04.02 - Reservation Confirmation Dialog (supports choosing site & date for multi-site win)
    if (showReservationDialog) {
        val targetSite = if (isMultiSiteLottery) selectedWinSite else campsite
        val openDatesForSite = targetSite.availableDates.filter { it !in targetSite.bookedDates }

        AlertDialog(
            onDismissRequest = { if (!isBookingSubmitting) showReservationDialog = false },
            title = { Text(if (isMultiSiteLottery) "Choose Campsite & Date" else "Select Reservation Date") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isMultiSiteLottery) {
                        Text(
                            text = "Select Campsite:",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            displayedSites.forEach { siteOption ->
                                FilterChip(
                                    selected = selectedWinSite.id == siteOption.id,
                                    enabled = !isBookingSubmitting,
                                    onClick = {
                                        selectedWinSite = siteOption
                                        selectedBookingDate = siteOption.availableDates.firstOrNull { it !in siteOption.bookedDates } ?: ""
                                        bookingError = ""
                                    },
                                    label = { Text(siteOption.name) },
                                    modifier = Modifier.testTag("selectWinSite_${siteOption.id}")
                                )
                            }
                        }
                    }

                    Text("Selected Campsite: ${targetSite.name}")
                    Text("Price: $${targetSite.price} / night")

                    if (openDatesForSite.isNotEmpty()) {
                        Text(
                            text = "Available Dates:",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            openDatesForSite.forEach { dateOption ->
                                FilterChip(
                                    selected = selectedBookingDate == dateOption,
                                    enabled = !isBookingSubmitting,
                                    onClick = {
                                        selectedBookingDate = dateOption
                                        bookingError = ""
                                    },
                                    label = { Text(dateOption) },
                                    modifier = Modifier.testTag("selectWinDate_$dateOption")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    TextField(
                        value = selectedBookingDate,
                        enabled = !isBookingSubmitting,
                        onValueChange = { newValue -> selectedBookingDate = newValue },
                        label = { Text("Reservation Date (YYYY-MM-DD)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reservationDateInput")
                    )
                    Text(
                        text = "Campsite Rules & Policies",
                        style = MaterialTheme.typography.titleSmall
                    )

                    Surface(
                        tonalElevation = 2.dp,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp, max = 140.dp)
                            .testTag("campsiteRulesBox")
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = targetSite.rules.ifBlank { "No specific campsite rules provided by the owner." },
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Cancellation policy: " + targetSite.cancellationPolicy.ifBlank { "Not specified." },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = hasAcceptedRules,
                                enabled = !isBookingSubmitting,
                                role = Role.Checkbox,
                                onValueChange = { hasAcceptedRules = it }
                            )
                            .padding(vertical = 4.dp)
                            .testTag("acceptRulesRow")
                    ) {
                        Checkbox(
                            checked = hasAcceptedRules,
                            onCheckedChange = null,
                            modifier = Modifier.testTag("acceptRulesCheckbox")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "I have read and agree to the campsite rules and policies.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (bookingError.isNotEmpty()) {
                        Text(bookingError, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!hasAcceptedRules) {
                            bookingError = "Please accept the campsite rules and policies."
                        } else if (!hasWonLottery || isWaitListLoading) {
                            bookingError = "You must win the lottery before booking."
                        } else if (targetSite.id.isBlank() ||
                            selectedBookingDate !in targetSite.availableDates ||
                            selectedBookingDate in targetSite.bookedDates
                        ) {
                            bookingError = "Please select a valid available date."
                        } else if (!isBookingSubmitting && !isBookingConfirmed) {
                            isBookingSubmitting = true
                            bookingError = ""
                            val date = selectedBookingDate
                            val chosenSite = targetSite
                            coroutineScope.launch {
                                try {
                                    userRepository.getOrCreateUser(currentUserId)
                                    val entry = waitListRepository.getWaitListEntry(campsite.id, currentUserId, requireNotNull(activeLottery).id)
                                    if (entry?.status != "Won") {
                                        waitListStatus = entry?.status
                                        bookingError = "You must win the lottery before booking."
                                    } else {
                                        val newReservation = Reservation(
                                            userId = currentUserId,
                                            campsiteId = chosenSite.id,
                                            campsiteName = chosenSite.name,
                                            location = chosenSite.location,
                                            maximumOccupancy = chosenSite.maxOccupancy,
                                            price = chosenSite.price,
                                            startDate = date,
                                            endDate = date,
                                            status = "ACTIVE",
                                            lotteryId = requireNotNull(activeLottery).id
                                        )
                                        val reservationId = reservationRepository.saveReservation(newReservation)
                                        if (reservationId.isNotBlank()) {
                                            isBookingConfirmed = true
                                            showReservationDialog = false
                                            navController.navigate("booking_confirmation/${android.net.Uri.encode(reservationId)}")
                                        } else {
                                            bookingError = "Booking failed. Please try again."
                                        }
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    bookingError = "Booking failed. Please try again."
                                    Log.e("CampsiteDetailsScreen", "Error adding reservation", e)
                                } finally {
                                    isBookingSubmitting = false
                                }
                            }
                        }
                    },
                    enabled = hasAcceptedRules && !isBookingSubmitting && !isBookingConfirmed,
                    modifier = Modifier.testTag("confirmBookingButton")
                ) {
                    Text(if (isBookingSubmitting) "Booking..." else "Confirm Booking")
                }
            },
            dismissButton = {
                Button(
                    onClick = { showReservationDialog = false },
                    enabled = !isBookingSubmitting,
                    modifier = Modifier.testTag("cancelBookingButton")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}