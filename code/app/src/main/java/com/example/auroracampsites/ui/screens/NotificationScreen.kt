package com.example.auroracampsites.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.auroracampsites.data.repository.CommunicationRepository
import com.example.auroracampsites.data.session.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun NotificationHistoryScreen(navController: NavController, onBackClick: () -> Unit = { navController.popBackStack() }) {
    val context = LocalContext.current
    val id = remember(context) { UserSession.getCurrentUserId(context) }
    val repo = remember { CommunicationRepository() }
    var records by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var refresh by remember { mutableStateOf(0) }
    LaunchedEffect(id, refresh) {
        loading = true; error = ""; records = emptyList()
        try {
            val loaded = (
                    repo.notifications(id).map { (it.sentAt?.seconds ?: 0L) to "Notification: ${it.message}" } +
                            repo.messages(id).map { (it.timeSent?.seconds ?: 0L) to "Reservation message: ${it.message}\nReservation: ${it.reservationID}" }
                    ).sortedByDescending { it.first }
            records = loaded
            val newestSec = loaded.maxOfOrNull { it.first } ?: 0L
            if (newestSec > 0L) {
                context.getSharedPreferences("notifs", Context.MODE_PRIVATE).edit().putLong("seen_$id", newestSec).apply()
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = e.message ?: "Unable to load inbox." }
        finally { loading = false }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onBackClick) { Text("Back to Home Screen") }
        Text("Notifications", style = MaterialTheme.typography.headlineSmall)
        OutlinedButton(onClick = { refresh++ }, enabled = !loading) { Text("Refresh") }
        if (loading) CircularProgressIndicator()
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        if (!loading && error.isBlank() && records.isEmpty()) Text("No messages or notifications.")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(records) { item -> Card(Modifier.fillMaxWidth()) { Text(item.second, Modifier.padding(16.dp)) } }
        }
    }
}

@Composable
internal fun CommunicationButton(label: String, send: suspend (String) -> String) {
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var body by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    OutlinedButton(onClick = { open = true; result = "" }, enabled = !busy) { Text(label) }
    if (result.isNotBlank()) Text(result)
    if (open) AlertDialog(onDismissRequest = { if (!busy) open = false }, title = { Text(label) }, text = {
        OutlinedTextField(value = body, onValueChange = { if (it.length <= 1000) body = it }, enabled = !busy, label = { Text("Message") })
    }, confirmButton = { TextButton(enabled = !busy && body.isNotBlank(), onClick = {
        busy = true
        scope.launch {
            try { result = send(body); body = ""; open = false }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { result = e.message ?: "Send failed."; open = false }
            finally { busy = false }
        }
    }) { Text(if (busy) "Sending..." else "Send") } }, dismissButton = { TextButton(enabled = !busy, onClick = { open = false }) { Text("Cancel") } })
}