
package com.example.auroracampsites.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.auroracampsites.data.models.UploadedImage
import com.example.auroracampsites.data.repository.ImageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@Composable
fun AdminBrowseImagesScreen(navController: NavController) {

    val repository = remember { ImageRepository() }
    val coroutineScope = rememberCoroutineScope()

    var images by remember {
        mutableStateOf<List<UploadedImage>>(emptyList())
    }

    var searchText by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var showFilterMenu by remember { mutableStateOf(false) }

    var selectedImage by remember {
        mutableStateOf<UploadedImage?>(null)
    }

    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf("") }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            images = repository.fetchImages()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = "Unable to load images."
        } finally {
            loading = false
        }
    }

    BackHandler(enabled = selectedImage != null) {
        if (!isDeleting) {
            selectedImage = null
            deleteError = ""
        }
    }

    val filteredImages = images.filter { image ->

        val matchesFilter =
            selectedFilter == "All" ||
                    image.sourceType.equals(
                        selectedFilter,
                        ignoreCase = true
                    )

        val matchesSearch =
            image.sourceType.contains(searchText, true) ||
                    image.sourceId.contains(searchText, true) ||
                    image.id.contains(searchText, true)

        matchesFilter && matchesSearch
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .then(
                if (selectedImage != null) {
                    Modifier.verticalScroll(rememberScrollState())
                } else {
                    Modifier
                }
            )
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
                if (selectedImage != null) {
                    selectedImage = null
                    deleteError = ""
                } else {
                    navController.popBackStack()
                }
            },
            enabled = !isDeleting,
            modifier = Modifier.align(Alignment.Start)
        ) {
            Text("Back")
        }

        Spacer(Modifier.height(12.dp))

        if (selectedImage == null) {

            Text(
                text = "Campsite Images",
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
                    placeholder = { Text("Search Images") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )

                Box {

                    IconButton(
                        onClick = { showFilterMenu = true }
                    ) {
                        Icon(
                            imageVector = Icons.Default.List,
                            contentDescription = "Filter Images"
                        )
                    }

                    DropdownMenu(
                        expanded = showFilterMenu,
                        onDismissRequest = {
                            showFilterMenu = false
                        }
                    ) {

                        DropdownMenuItem(
                            text = { Text("All") },
                            onClick = {
                                selectedFilter = "All"
                                showFilterMenu = false
                            }
                        )

                        DropdownMenuItem(
                            text = { Text("Campsites") },
                            onClick = {
                                selectedFilter = "CAMPSITE"
                                showFilterMenu = false
                            }
                        )

                        DropdownMenuItem(
                            text = { Text("Profiles") },
                            onClick = {
                                selectedFilter = "PROFILE"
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

            } else if (filteredImages.isEmpty()) {

                Text("No images found.")

            } else {

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f),
                    horizontalArrangement =
                        Arrangement.spacedBy(12.dp),
                    verticalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {

                    items(filteredImages, key = { it.id }) { image ->

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedImage = image
                                    deleteError = ""
                                }
                        ) {

                            UploadedImageView(
                                image = image,
                                repository = repository,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                                contentScale = ContentScale.Crop
                            )

                            Text(
                                text = image.sourceType,
                                modifier = Modifier.padding(8.dp),
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

        } else {

            val image = selectedImage!!

            Text(
                text = "Image Details",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(16.dp))

            UploadedImageView(
                image = image,
                repository = repository,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentScale = ContentScale.Fit
            )

            Spacer(Modifier.height(12.dp))

            Text("Source: ${image.sourceType}")

            Spacer(Modifier.height(8.dp))

            Text("Source ID: ${image.sourceId}")

            Spacer(Modifier.height(16.dp))

            OutlinedButton(
                onClick = {
                    showDeleteDialog = true
                },
                enabled = !isDeleting,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (isDeleting) "Removing..."
                    else "Remove Image"
                )
            }

            if (deleteError.isNotEmpty()) {

                Spacer(Modifier.height(12.dp))

                Text(
                    text = deleteError,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (showDeleteDialog) {

                AlertDialog(
                    onDismissRequest = {
                        showDeleteDialog = false
                    },
                    title = {
                        Text("Remove Image")
                    },
                    text = {
                        Text(
                            "Are you sure you want to remove this image? "

                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showDeleteDialog = false
                                isDeleting = true
                                deleteError = ""

                                coroutineScope.launch {
                                    try {
                                        repository.deleteImage(image)

                                        images = images.filter {
                                            it.id != image.id
                                        }

                                        selectedImage = null

                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        deleteError =
                                            "Unable to remove image. Please try again."
                                    } finally {
                                        isDeleting = false
                                    }
                                }
                            }
                        ) {
                            Text(
                                text = "Remove",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                showDeleteDialog = false
                            }
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun UploadedImageView(
    image: UploadedImage,
    repository: ImageRepository,
    modifier: Modifier,
    contentScale: ContentScale
) {

    val bitmap by produceState<android.graphics.Bitmap?>(
        initialValue = null,
        key1 = image.imageData
    ) {
        value = withContext(Dispatchers.Default) {
            repository.decodeImage(image.imageData)
        }
    }

    if (bitmap != null) {

        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = image.sourceType,
            modifier = modifier,
            contentScale = contentScale
        )

    } else {

        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Text("Image unavailable")
        }
    }
}
