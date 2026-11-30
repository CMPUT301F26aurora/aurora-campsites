package com.example.auroracampsites.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.auroracampsites.data.models.Reservation
import com.example.auroracampsites.data.repository.OwnerReservationRepository
import com.example.auroracampsites.data.session.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

/** US 02.08.01 - Owner reservation management and rejection confirmation. */
@Composable
fun OwnerReservationsScreen(navController: NavController) {
    val context = LocalContext.current
    val ownerId = remember(context) { UserSession.getCurrentUserId(context) }
    val repo = remember { OwnerReservationRepository() }
    val communication = remember { com.example.auroracampsites.data.repository.CommunicationRepository() }
    val scope = rememberCoroutineScope()
    var records by remember { mutableStateOf<List<Reservation>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var refresh by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<Reservation?>(null) }
    LaunchedEffect(ownerId, refresh) {
        loading = true
        error = ""
        records = emptyList()
        try { records = repo.loadReservations(ownerId) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = e.message ?: "Unable to load reservations." }
        finally { loading = false }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Manage Reservations", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { navController.popBackStack() }, enabled = !busy) { Text("Back") }
            OutlinedButton(onClick = { refresh++ }, enabled = !busy && !loading) { Text("Refresh") }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        if (message.isNotBlank()) Text(message)
        if (loading || busy) CircularProgressIndicator()
        if (!loading && records.isEmpty() && error.isBlank()) Text("No reservations found for your campsites.")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(records, key = { it.id }) { reservation ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(reservation.campsiteName, style = MaterialTheme.typography.titleMedium)
                        Text("Reservation: ${reservation.id}")
                        Text("Entrant: ${reservation.userId}")
                        Text("Date: ${reservation.startDate}")
                        Text("Status: ${reservation.status}")
                        if (reservation.status == "ACTIVE" && runCatching { !LocalDate.parse(reservation.startDate).isBefore(LocalDate.now()) }.getOrDefault(false)) {
                            OutlinedButton(onClick = { selected = reservation }, enabled = !busy && !loading) { Text("Reject Reservation") }
                            CommunicationButton("Message Entrant") { body ->
                                communication.sendMessage(ownerId, reservation.id, body)
                                "Message sent."
                            }
                        }
                    }
                }
            }
        }
    }
    selected?.let { reservation ->
        AlertDialog(onDismissRequest = { if (!busy) selected = null },
            title = { Text("Reject reservation?") },
            text = { Text("Reject the reservation for ${reservation.campsiteName} on ${reservation.startDate}? The booked date will be released.") },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                busy = true
                selected = null
                error = ""
                message = ""
                scope.launch {
                    try {
                        repo.rejectReservation(ownerId, reservation.id)
                        records = records.map { if (it.id == reservation.id) it.copy(status = "REJECTED") else it }
                        message = "Reservation rejected successfully."
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { error = e.message ?: "Unable to reject reservation." }
                    finally { busy = false }
                }
            }) { Text("Reject") } },
            dismissButton = { TextButton(onClick = { selected = null }, enabled = !busy) { Text("Go Back") } })
    }
}
