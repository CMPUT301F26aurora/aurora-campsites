package com.example.auroracampsites.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.auroracampsites.data.models.Message
import com.example.auroracampsites.data.models.Reservation
import com.example.auroracampsites.data.models.UserRole
import com.example.auroracampsites.data.repository.CommunicationRepository
import com.example.auroracampsites.data.repository.UserRepository
import com.example.auroracampsites.data.session.UserSession
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Locale

@Composable
fun AdminOwnerMessageLogsScreen(navController: NavController) {

    val repository = remember { CommunicationRepository() }
    val userRepository = remember { UserRepository() }
    val context = LocalContext.current

    var messages by remember {
        mutableStateOf<List<Message>>(emptyList())
    }

    var reservations by remember {
        mutableStateOf<Map<String, Reservation>>(emptyMap())
    }

    var searchText by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var showFilterMenu by remember { mutableStateOf(false) }

    var startDate by remember { mutableStateOf("") }
    var endDate by remember { mutableStateOf("") }

    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            val userId = UserSession.getCurrentUserId(context)
            val user = userRepository.getUserById(userId)

            if (user?.role != UserRole.ADMIN) {
                errorMessage = "Administrator permission is required."
            } else {
                val loadedMessages = repository.fetchAllMessages()
                val reservationMap = mutableMapOf<String, Reservation>()

                val reservationIds = loadedMessages
                    .map { it.reservationID }
                    .distinct()

                for (id in reservationIds) {
                    val reservation = repository.getMessageReservation(id)

                    if (reservation != null) {
                        reservationMap[id] = reservation
                    }
                }

                reservations = reservationMap
                messages = loadedMessages
            }

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = "Unable to load owner messages."
        } finally {
            loading = false
        }
    }

    val start = runCatching {
        LocalDate.parse(startDate)
    }.getOrNull()

    val end = runCatching {
        LocalDate.parse(endDate)
    }.getOrNull()

    val invalidDateRange =
        (startDate.isNotBlank() && start == null) ||
                (endDate.isNotBlank() && end == null) ||
                (start != null && end != null && start.isAfter(end))

    val filteredMessages = messages.filter { message ->

        val reservation = reservations[message.reservationID]
        val campsiteName = reservation?.campsiteName.orEmpty()
        val campsiteId = reservation?.campsiteId.orEmpty()

        when (selectedFilter) {

            "Campsite" ->
                campsiteName.contains(searchText, ignoreCase = true) ||
                        campsiteId.contains(searchText, ignoreCase = true)

            "Owner" ->
                message.senderID.contains(searchText, ignoreCase = true)

            "Entrant" ->
                message.recipientID.contains(searchText, ignoreCase = true)

            "Date Range" -> {
                val date = message.timeSent?.toDate()

                val messageDate = date?.let {
                    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(it)
                }

                val parsedDate = messageDate?.let {
                    LocalDate.parse(it)
                }

                !invalidDateRange &&
                        parsedDate != null &&
                        (start == null || !parsedDate.isBefore(start)) &&
                        (end == null || !parsedDate.isAfter(end))
            }

            else ->
                campsiteName.contains(searchText, ignoreCase = true) ||
                        campsiteId.contains(searchText, ignoreCase = true) ||
                        message.senderID.contains(searchText, ignoreCase = true) ||
                        message.recipientID.contains(searchText, ignoreCase = true) ||
                        message.message.contains(searchText, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            text = "AURORA CAMPSITES",
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 18.dp)
        )

        OutlinedButton(
            onClick = { navController.popBackStack() },
            modifier = Modifier.align(Alignment.Start)
        ) {
            Text("Back")
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Owner Message Logs",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {

            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = {
                    Text(
                        when (selectedFilter) {
                            "Campsite" -> "Search by campsite"
                            "Owner" -> "Search by owner ID"
                            "Entrant" -> "Search by entrant ID"
                            "Date Range" -> "Enter dates below"
                            else -> "Search messages"
                        }
                    )
                },
                enabled = selectedFilter != "Date Range",
                singleLine = true,
                modifier = Modifier.weight(1f)
            )

            Box {

                IconButton(
                    onClick = { showFilterMenu = true }
                ) {
                    Icon(
                        imageVector = Icons.Default.List,
                        contentDescription = "Filter"
                    )
                }

                DropdownMenu(
                    expanded = showFilterMenu,
                    onDismissRequest = { showFilterMenu = false }
                ) {

                    val filters = listOf(
                        "All",
                        "Campsite",
                        "Owner",
                        "Entrant",
                        "Date Range"
                    )

                    for (filter in filters) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (filter == "All") {
                                        "All Messages"
                                    } else {
                                        "Filter by $filter"
                                    }
                                )
                            },
                            onClick = {
                                selectedFilter = filter
                                searchText = ""
                                startDate = ""
                                endDate = ""
                                showFilterMenu = false
                            }
                        )
                    }
                }
            }
        }

        if (selectedFilter == "Date Range") {

            OutlinedTextField(
                value = startDate,
                onValueChange = { startDate = it },
                label = { Text("Start Date (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = endDate,
                onValueChange = { endDate = it },
                label = { Text("End Date (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (invalidDateRange) {
                Text(
                    text = "Please enter a valid date range.",
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when {

            loading -> {
                CircularProgressIndicator()
            }

            errorMessage.isNotBlank() -> {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.error
                )
            }

            filteredMessages.isEmpty() -> {
                Text("No messages found.")
            }

            else -> {

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    items(filteredMessages) { message ->

                        val reservation =
                            reservations[message.reservationID]

                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {

                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement =
                                    Arrangement.spacedBy(6.dp)
                            ) {

                                Text(
                                    text = reservation?.campsiteName
                                        ?.ifBlank { "Unknown Campsite" }
                                        ?: "Unknown Campsite",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )

                                Text("Owner: ${message.senderID}")

                                Text("Entrant: ${message.recipientID}")

                                Text("Message: ${message.message}")

                                Text(
                                    "Date: ${formatOwnerMessageDate(message)}"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatOwnerMessageDate(message: Message): String {

    val date = message.timeSent?.toDate()
        ?: return "Unknown Date"

    return SimpleDateFormat(
        "MMM dd, yyyy - hh:mm a",
        Locale.getDefault()
    ).format(date)
}