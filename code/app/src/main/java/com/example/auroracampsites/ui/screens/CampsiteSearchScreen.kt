package com.example.auroracampsites.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.auroracampsites.data.models.Campsite
import com.example.auroracampsites.data.models.Lottery
import com.example.auroracampsites.data.models.memberSiteIds
import com.example.auroracampsites.data.repository.CampsiteRepository
import com.example.auroracampsites.data.repository.LotteryRepository

private data class MultiSiteLotteryItem(
    val lottery: Lottery,
    val sites: List<Campsite>
)

@Composable
fun CampsiteSearchScreen(navController: NavController) {
    var search by remember { mutableStateOf("") }

    val repository = remember { CampsiteRepository() }
    val lotteryRepository = remember { LotteryRepository() }

    // Hold the full list, active lotteries, and the filtered display list
    var allCampsites by remember { mutableStateOf<List<Campsite>>(emptyList()) }
    val lotteriesById = remember { mutableStateMapOf<String, Lottery>() }
    val displayList = remember { mutableStateListOf<Campsite>() }
    val visibleMultiLotteries = remember { mutableStateListOf<MultiSiteLotteryItem>() }
    var isLoading by remember { mutableStateOf(true) }

    var showFilterSheet by remember { mutableStateOf(false) }

    var provinceFilter by remember { mutableStateOf("") }
    var dateFilter by remember { mutableStateOf("") }
    var guestsFilter by remember { mutableStateOf("") }

    fun rebuildMultiLotteries(sites: List<Campsite>, lotteries: Map<String, Lottery>) {
        visibleMultiLotteries.clear()
        val items = lotteries.values
            .filter { it.memberSiteIds().size > 1 }
            .mapNotNull { lottery ->
                val matchedSites = lottery.memberSiteIds().mapNotNull { id ->
                    allCampsites.firstOrNull { it.id == id }
                }
                if (matchedSites.size > 1) {
                    val matchesSearch = search.isBlank() ||
                            matchedSites.any { site ->
                                site.name.contains(search, ignoreCase = true) ||
                                        site.location.contains(search, ignoreCase = true)
                            }
                    val matchesProvince = provinceFilter.isBlank() ||
                            matchedSites.any { it.location.contains(provinceFilter, ignoreCase = true) }
                    val matchesDate = dateFilter.isBlank() ||
                            matchedSites.any { site -> site.availableDates.any { it.contains(dateFilter, ignoreCase = true) } }
                    val matchesGuests = guestsFilter.toIntOrNull()?.let { reqGuests ->
                        matchedSites.any { it.maxOccupancy >= reqGuests }
                    } ?: true

                    val visibleOrMatched = sites.any { site -> site.id in lottery.memberSiteIds() } ||
                            (matchesSearch && matchesProvince && matchesDate && matchesGuests)

                    if (visibleOrMatched && matchesSearch && matchesProvince && matchesDate && matchesGuests) {
                        MultiSiteLotteryItem(lottery = lottery, sites = matchedSites)
                    } else {
                        null
                    }
                } else {
                    null
                }
            }
        visibleMultiLotteries.addAll(items)
    }

    // Fetch campsites and active lotteries from Firestore when the screen launches
    LaunchedEffect(Unit) {
        isLoading = true
        val fetchedSites = repository.fetchCampsites()
        val lotteryIds = fetchedSites.map { it.activeLotteryId }.filter { it.isNotBlank() }.distinct()
        val loadedLotteries = mutableMapOf<String, Lottery>()
        for (id in lotteryIds) {
            runCatching { lotteryRepository.getLotteryById(id) }
                .getOrNull()
                ?.let { loadedLotteries[id] = it }
        }
        allCampsites = fetchedSites
        lotteriesById.clear()
        lotteriesById.putAll(loadedLotteries)
        displayList.clear()
        displayList.addAll(fetchedSites)
        rebuildMultiLotteries(fetchedSites, lotteriesById)
        isLoading = false
    }

    fun applyFilters() {
        displayList.clear()
        val filtered = allCampsites.filter { campsite ->
            val matchesSearch = search.isBlank() ||
                    campsite.name.contains(search, ignoreCase = true) ||
                    campsite.location.contains(search, ignoreCase = true)

            val matchesProvince = provinceFilter.isBlank() ||
                    campsite.location.contains(provinceFilter, ignoreCase = true)

            val matchesDate = dateFilter.isBlank() ||
                    campsite.availableDates.any { it.contains(dateFilter, ignoreCase = true) }

            val matchesGuests = guestsFilter.toIntOrNull()?.let { reqGuests ->
                campsite.maxOccupancy >= reqGuests
            } ?: true

            matchesSearch && matchesProvince && matchesDate && matchesGuests
        }
        displayList.addAll(filtered)
        rebuildMultiLotteries(filtered, lotteriesById)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = { navController.popBackStack() },
            modifier = Modifier.testTag("backButton")
        ) {
            Text("Back")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Campsite Search",
            fontSize = 30.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search Campsites") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("searchInput")
            )

            Button(
                onClick = { applyFilters() },
                modifier = Modifier.testTag("searchButton")
            ) {
                Text("Search")
            }

            Button(
                onClick = { showFilterSheet = true },
                modifier = Modifier.testTag("filterButton")
            ) {
                Text("Filter")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
            LazyColumn(
                modifier = Modifier.testTag("campsiteList")
            ) {
                items(visibleMultiLotteries, key = { item -> "multi_${item.lottery.id}" }) { item ->
                    val namesLabel = item.sites.joinToString(" & ") { it.name }

                    Spacer(modifier = Modifier.height(12.dp))

                    Card(
                        onClick = {
                            val targetId = item.sites.firstOrNull()?.id.orEmpty()
                            if (targetId.isNotBlank()) {
                                navController.navigate("campsite_details/${Uri.encode(targetId)}")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("multiLotteryCard_${item.lottery.id}")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Multiple Campsite Lottery",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Included Campsites: ${item.sites.joinToString(", ") { it.name }}",
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Registration: ${item.lottery.registrationStart} to ${item.lottery.registrationEnd}",
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Booking: ${item.lottery.bookingStart} to ${item.lottery.bookingEnd}",
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                items(displayList, key = { campsite -> campsite.id }) { campsite ->
                    Spacer(modifier = Modifier.height(12.dp))

                    Card(
                        onClick = {
                            if (campsite.id.isNotBlank()) {
                                navController.navigate("campsite_details/${Uri.encode(campsite.id)}")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("campsiteCard_${campsite.id}")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = campsite.name,
                                fontSize = 20.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Location: ${campsite.location}",
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Max Occupancy: ${campsite.maxOccupancy} guests",
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Rating: ${campsite.rating} / 5.0",
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        AlertDialog(
            onDismissRequest = { showFilterSheet = false },
            title = { Text("Filter Campsites") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = provinceFilter,
                        onValueChange = { provinceFilter = it },
                        label = { Text("Province / State") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("filterProvinceInput")
                    )
                    TextField(
                        value = dateFilter,
                        onValueChange = { dateFilter = it },
                        label = { Text("Booking Date (YYYY-MM-DD)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("filterDateInput")
                    )
                    TextField(
                        value = guestsFilter,
                        onValueChange = { guestsFilter = it },
                        label = { Text("Number of Guests") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("filterGuestsInput")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        applyFilters()
                        showFilterSheet = false
                    },
                    modifier = Modifier.testTag("applyFilterButton")
                ) {
                    Text("Apply Filters")
                }
            },
            dismissButton = {
                Button(
                    onClick = {
                        provinceFilter = ""
                        dateFilter = ""
                        guestsFilter = ""
                        applyFilters()
                        showFilterSheet = false
                    }
                ) {
                    Text("Reset")
                }
            }
        )
    }
}