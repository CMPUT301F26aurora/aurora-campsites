package com.example.auroracampsites.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController

@Composable
fun NotificationHistoryScreen(
    navController: NavController,
    onBackClick: () -> Unit = { navController.popBackStack() }
){
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Spacer(modifier = Modifier.height(26.dp))

        // Back button to return to search list
        Button(
            onClick = onBackClick,
            modifier = Modifier.testTag("detailBackButton")
        ) {
            Text("Back to Home Screen")
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text("Notifications", style = MaterialTheme.typography.titleLarge)
        HorizontalDivider()
        Text("Notification history is not connected yet.")
    }

}
