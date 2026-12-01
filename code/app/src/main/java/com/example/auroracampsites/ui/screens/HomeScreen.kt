package com.example.auroracampsites.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.auroracampsites.data.models.User
import com.example.auroracampsites.data.models.UserRole
import com.example.auroracampsites.data.repository.UserRepository
import com.example.auroracampsites.data.session.UserSession
import kotlinx.coroutines.CancellationException

/*
 * US 01.09.01 - Identification via Device
 * US 03.11.01 - Admin Dual-Role Access
 *
 * Automatically loads the current device profile.
 * Allows administrators to access multiple app functions
 * without changing their original role.
 */

@Composable
fun HomeScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { UserRepository() }

    var currentUser by remember { mutableStateOf<User?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var retry by remember { mutableStateOf(0) }

    LaunchedEffect(retry) {
        loading = true
        error = ""
        currentUser = null

        try {
            val userId = UserSession.getCurrentUserId(context)
            currentUser = repository.getOrCreateUser(userId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Unable to load your profile. Please try again."
        } finally {
            loading = false
        }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Aurora Campsites",
                style = MaterialTheme.typography.headlineMedium
            )

            Text("Explore and manage your camping trips.")

            val user = currentUser

            when {
                loading -> {
                    CircularProgressIndicator()
                    Text("Loading your profile...")
                }

                user == null -> {
                    Text(
                        error,
                        color = MaterialTheme.colorScheme.error
                    )

                    Button(onClick = { retry++ }) {
                        Text("Retry")
                    }
                }

                else -> {
                    Text(
                        if (user.username.isBlank()) {
                            "Welcome!"
                        } else {
                            "Welcome, ${user.username}!"
                        }
                    )

                    Text("Account role: ${user.role.name}")

                    HorizontalDivider()

                    Text(
                        "Camping",
                        style = MaterialTheme.typography.titleLarge
                    )

                    HomeLink(
                        "Search Campsites",
                        "campsite_search",
                        navController
                    )

                    HomeLink(
                        "Available Booking Dates",
                        "available_booking_dates",
                        navController
                    )

                    HomeLink(
                        "My Reservations",
                        "active_reservations",
                        navController
                    )

                    HorizontalDivider()

                    Text(
                        "Settings",
                        style = MaterialTheme.typography.titleLarge
                    )

                    HomeLink(
                        "Profile Settings",
                        "profile_settings",
                        navController
                    )

                    HomeLink(
                        "App Policy",
                        "app_policy",
                        navController
                    )

                    HomeLink("Notifications", "notifications", navController)

                    HorizontalDivider()

                    Text(
                        "Management",
                        style = MaterialTheme.typography.titleLarge
                    )

                    HomeLink(
                        "Campsite Owner",
                        "owner_menu",
                        navController
                    )

                    // US 03.11.01: Admin keeps access to
                    // entrant and owner functions.
                    if (user.role == UserRole.ADMIN) {
                        HomeLink(
                            "Admin",
                            "admin_menu",
                            navController
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLink(
    label: String,
    route: String,
    navController: NavController
) {
    Button(
        onClick = {
            navController.navigate(route) {
                launchSingleTop = true
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label)
    }
}

/** Owner navigation menu. */
@Composable
fun OwnerMenuScreen(navController: NavController) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Campsite Owner",
                style = MaterialTheme.typography.headlineMedium
            )

            HorizontalDivider()

            HomeLink(
                "My Campsites",
                "campsite_owner",
                navController
            )

            HomeLink(
                "Register Campsite",
                "register_campsite",
                navController
            )

            HomeLink(
                "Manage Lotteries",
                "owner_lotteries",
                navController
            )
            // US 02.08.01 - Manage and reject reservations
            HomeLink(
                "Manage Reservations",
                "owner_reservations",
                navController
            )

            HomeLink(
                "Sent Notifications",
                "owner_sent_notifications",
                navController
            )

            TextButton(
                onClick = { navController.popBackStack() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Back to Home")
            }
        }
    }
}
