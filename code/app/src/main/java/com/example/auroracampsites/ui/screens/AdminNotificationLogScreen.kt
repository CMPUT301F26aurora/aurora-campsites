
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.auroracampsites.data.models.Notification
import com.example.auroracampsites.data.repository.CommunicationRepository
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AdminNotificationLogsScreen(navController: NavController) {

    val repository = remember { CommunicationRepository() }

    var notifications by remember {
        mutableStateOf<List<Notification>>(emptyList())
    }

    var searchText by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var showFilterMenu by remember { mutableStateOf(false) }

    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            notifications = repository.fetchAllNotifications()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = "Unable to load notifications."
        } finally {
            loading = false
        }
    }

    val filteredNotifications = notifications.filter { notification ->

        val date = formatNotificationDate(notification)

        val type = notification.type.replace("_", " ")

        when (selectedFilter) {

            "Date" -> {
                date.contains(searchText, ignoreCase = true)
            }

            "User" -> {
                notification.recipientID.contains(searchText, true) ||
                        notification.entrantID.contains(searchText, true)
            }

            "Type" -> {
                type.contains(searchText, true)
            }

            else -> {
                notification.message.contains(searchText, true) ||
                        notification.recipientID.contains(searchText, true) ||
                        notification.entrantID.contains(searchText, true) ||
                        type.contains(searchText, true) ||
                        date.contains(searchText, true)
            }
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
            fontSize = 25.sp
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 18.dp)
        )

        OutlinedButton(
            onClick = {
                navController.popBackStack()
            },
            modifier = Modifier.align(Alignment.Start)
        ) {
            Text("Back")
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Notification Logs",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = {
                    Text(
                        when (selectedFilter) {
                            "Date" -> "Search Date"
                            "User" -> "Search User ID"
                            "Type" -> "Search Type"
                            else -> "Search Notifications"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )

            Box {

                IconButton(
                    onClick = {
                        showFilterMenu = true
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.List,
                        contentDescription = "Filter Notifications"
                    )
                }

                DropdownMenu(
                    expanded = showFilterMenu,
                    onDismissRequest = {
                        showFilterMenu = false
                    }
                ) {

                    DropdownMenuItem(
                        text = { Text("All Notifications") },
                        onClick = {
                            selectedFilter = "All"
                            searchText = ""
                            showFilterMenu = false
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("Filter by Date") },
                        onClick = {
                            selectedFilter = "Date"
                            searchText = ""
                            showFilterMenu = false
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("Filter by User") },
                        onClick = {
                            selectedFilter = "User"
                            searchText = ""
                            showFilterMenu = false
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("Filter by Type") },
                        onClick = {
                            selectedFilter = "Type"
                            searchText = ""
                            showFilterMenu = false
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (loading) {

            CircularProgressIndicator()

        } else if (errorMessage.isNotEmpty()) {

            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error
            )

        } else if (filteredNotifications.isEmpty()) {

            Text("No notifications found.")

        } else {

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                items(filteredNotifications) { notification ->

                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {

                            Text(
                                text = notification.type.replace("_", " "),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                text = "Recipient: ${notification.recipientID}",
                                fontSize = 14.sp
                            )

                            Spacer(Modifier.height(4.dp))

                            Text(
                                text = "Sender: ${notification.entrantID}",
                                fontSize = 14.sp
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                text = notification.message,
                                fontSize = 16.sp
                            )

                            Spacer(Modifier.height(12.dp))

                            Text(
                                text = formatNotificationDate(notification),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatNotificationDate(notification: Notification): String {

    val date = notification.sentAt?.toDate()
        ?: return "Unknown Date"

    val formatter = SimpleDateFormat(
        "MMM dd, yyyy - hh:mm a",
        Locale.getDefault()
    )

    return formatter.format(date)
}


