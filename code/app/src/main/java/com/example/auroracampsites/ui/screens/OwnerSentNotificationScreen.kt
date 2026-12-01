package com.example.auroracampsites.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.auroracampsites.data.models.Notification
import com.example.auroracampsites.data.repository.CommunicationRepository
import com.example.auroracampsites.data.session.UserSession
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun OwnerSentNotificationsScreen(navController: NavController) {

    val context = LocalContext.current
    val repository = remember { CommunicationRepository() }

    var notifications by remember {
        mutableStateOf<List<Notification>>(emptyList())
    }

    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            val ownerId = UserSession.getCurrentUserId(context)

            notifications = repository.fetchSentNotifications(ownerId)

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = "Unable to load sent notifications."
        } finally {
            loading = false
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
            text = "Sent Notifications",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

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

            notifications.isEmpty() -> {
                Text("No sent notifications found.")
            }

            else -> {

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    items(notifications) { notification ->

                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {

                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement =
                                    Arrangement.spacedBy(6.dp)
                            ) {

                                Text(
                                    text = "Waitlist Notification",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )

                                Text(
                                    "Recipient: ${notification.recipientID}"
                                )

                                Text(
                                    "Message: ${notification.message}"
                                )

                                Text(
                                    "Date: ${formatSentNotificationDate(notification)}"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatSentNotificationDate(
    notification: Notification
): String {

    val date = notification.sentAt?.toDate()
        ?: return "Unknown Date"

    return SimpleDateFormat(
        "MMM dd, yyyy - hh:mm a",
        Locale.getDefault()
    ).format(date)
}