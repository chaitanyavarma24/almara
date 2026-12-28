package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai.GarmentAiAnalysis
import com.example.data.local.CategoryEntity
import com.example.data.media.CropAspect
import com.example.data.media.MediaStorageService
import com.example.data.media.UrlImportResult
import com.example.data.model.AddGarmentDraft
import com.example.data.model.CategoryGroup
import com.example.data.model.FormalityLevel
import com.example.data.model.WardrobeColorPalette
import com.example.ui.AiUiState
import com.example.ui.components.FabricWeave
import com.example.ui.components.GarmentRackVisual
import com.example.ui.components.GlassSurfaceCard
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AddItemScreen(
    categories: List<CategoryEntity>,
    mediaService: MediaStorageService,
    editingDraft: AddGarmentDraft?,
    sharedUrl: String?,
    sharedImageUri: Uri?,
    initialMode: Int,
    urlImportState: UrlImportResult?,
    isImportingUrl: Boolean,
    garmentAiState: AiUiState<GarmentAiAnalysis>,
    onImportUrl: (String) -> Unit,
    onClearUrlResult: () -> Unit,
    onAnalyzeWithAi: (Bitmap?, String) -> Unit,
    onResetAiState: () -> Unit,
    onSaveGarment: (AddGarmentDraft) -> Unit,
    onSaveMultipleGallery: (List<Uri>, String, String, Float, CropAspect, Boolean) -> Unit,
    onClearSharedInput: () -> Unit,
    onNavigateBack: () -> Unit,
) {
    BackHandler { onNavigateBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember {
        mutableIntStateOf(
            when {
                editingDraft != null -> 3
                !sharedUrl.isNullOrBlank() -> 2
                sharedImageUri != null -> 1
                else -> initialMode.coerceIn(0, 3)
            },
        )
    }

    // Form fields
    var name by remember(editingDraft) { mutableStateOf(editingDraft?.name.orEmpty()) }
    var categoryGroup by remember(editingDraft) { mutableStateOf(editingDraft?.categoryGroup ?: CategoryGroup.TOPS.name) }
    var subcategory by remember(editingDraft) { mutableStateOf(editingDraft?.subcategory ?: "Shirts") }
    var quantityText by remember(editingDraft) { mutableStateOf((editingDraft?.quantity ?: 1).toString()) }
    var color by remember(editingDraft) { mutableStateOf(editingDraft?.color.orEmpty()) }
    var brand by remember(editingDraft) { mutableStateOf(editingDraft?.brand.orEmpty()) }
    var size by remember(editingDraft) { mutableStateOf(editingDraft?.size.orEmpty()) }
    var fabric by remember(editingDraft) { mutableStateOf(editingDraft?.fabric.orEmpty()) }
    var priceText by remember(editingDraft) { mutableStateOf(editingDraft?.price?.toString().orEmpty()) }
    var storageLocation by remember(editingDraft) { mutableStateOf(editingDraft?.storageLocation.orEmpty()) }
    var careInstructions by remember(editingDraft) { mutableStateOf(editingDraft?.careInstructions.orEmpty()) }
    var notes by remember(editingDraft) { mutableStateOf(editingDraft?.notes.orEmpty()) }
    var formality by remember(editingDraft) { mutableStateOf(editingDraft?.formality ?: FormalityLevel.CASUAL.name) }
    var sourceUrl by remember(editingDraft) { mutableStateOf(editingDraft?.sourceUrl.orEmpty()) }

    // Image state
    var rawBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var existingImagePath by remember(editingDraft) { mutableStateOf(editingDraft?.imagePath) }
    var rotationDegrees by remember { mutableFloatStateOf(0f) }
    var cropAspect by remember { mutableStateOf(CropAspect.PORTRAIT_4_5) }
    var isolateBackground by remember { mutableStateOf(false) }
    var show3DPreview by remember { mutableStateOf(true) }
    var drapePhotoIn3D by remember { mutableStateOf(true) }
    var multiGalleryUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var urlInput by remember(sharedUrl) { mutableStateOf(sharedUrl.orEmpty()) }
    var formError by remember { mutableStateOf<String?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Load existing image when editing
    LaunchedEffect(editingDraft?.imagePath) {
        val path = editingDraft?.imagePath
        if (!path.isNullOrBlank()) {
            rawBitmap = mediaService.loadBitmapFromFile(path)
        }
    }

    // Ingest shared image URI
    LaunchedEffect(sharedImageUri) {
        if (sharedImageUri != null) {
            rawBitmap = mediaService.loadBitmapFromUri(sharedImageUri)
            onClearSharedInput()
        }
    }

    // Recompute transformed preview whenever editing controls change
    LaunchedEffect(rawBitmap, rotationDegrees, cropAspect, isolateBackground) {
        val src = rawBitmap
        previewBitmap = if (src != null) {
            mediaService.transformBitmap(src, rotationDegrees, cropAspect, isolateBackground)
        } else {
            null
        }
    }

    // Apply Gemini AI analysis results automatically into editable fields
    LaunchedEffect(garmentAiState) {
        if (garmentAiState is AiUiState.Success) {
            val a = garmentAiState.data
            if (a.name.isNotBlank()) name = a.name
            if (a.categoryGroup.isNotBlank()) categoryGroup = a.categoryGroup
            if (a.subcategory.isNotBlank()) subcategory = a.subcategory
            if (a.color.isNotBlank()) color = a.color
            if (a.fabric.isNotBlank()) fabric = a.fabric
            if (a.formality.isNotBlank()) formality = a.formality
            if (a.careInstructions.isNotBlank()) careInstructions = a.careInstructions
            onResetAiState()
        }
    }

    // Apply URL extraction results into editable fields
    LaunchedEffect(urlImportState) {
        when (val res = urlImportState) {
            is UrlImportResult.DirectImage -> {
                existingImagePath = res.localImagePath
                sourceUrl = res.sourceUrl
                rawBitmap = mediaService.loadBitmapFromFile(res.localImagePath)
                onClearUrlResult()
            }
            is UrlImportResult.ProductPage -> {
                val info = res.info
                sourceUrl = info.sourceUrl
                if (!info.title.isNullOrBlank() && name.isBlank()) name = info.title
                if (!info.brand.isNullOrBlank() && brand.isBlank()) brand = info.brand
                if (info.price != null && priceText.isBlank()) priceText = info.price.toString()
                if (!info.colorHint.isNullOrBlank() && color.isBlank()) color = info.colorHint
                if (!info.fabricHint.isNullOrBlank() && fabric.isBlank()) fabric = info.fabricHint
                if (!info.categoryGroupHint.isNullOrBlank()) categoryGroup = info.categoryGroupHint
                if (!info.subcategoryHint.isNullOrBlank()) subcategory = info.subcategoryHint
                if (!info.localImagePath.isNullOrBlank()) {
                    existingImagePath = info.localImagePath
                    rawBitmap = mediaService.loadBitmapFromFile(info.localImagePath)
                    show3DPreview = true
                }
            }
            else -> Unit
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null && file.exists()) {
            scope.launch {
                val bmp = mediaService.loadBitmapFromFile(file.absolutePath)
                rawBitmap = bmp
                rotationDegrees = 0f
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val (file, uri) = mediaService.createCameraCaptureTarget()
            pendingCameraFile = file
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            formError = "Camera permission is required to photograph garments. You can also upload from gallery or add manually."
        }
    }

    val galleryMultiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10),
    ) { uris ->
        if (uris.size == 1) {
            multiGalleryUris = emptyList()
            scope.launch {
                rawBitmap = mediaService.loadBitmapFromUri(uris.first())
                rotationDegrees = 0f
            }
        } else if (uris.size > 1) {
            multiGalleryUris = uris
        }
    }

    val groupSubcategories = remember(categories, categoryGroup) {
        categories.filter { it.groupName == categoryGroup }.map { it.subcategoryName }.distinct()
            .ifEmpty { listOf("Other") }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("add_item_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = if (editingDraft == null) "Add Clothing" else "Edit Garment",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isBlank()) {
                        formError = "Please enter a garment name."
                        return@Button
                    }
                    val qty = quantityText.toIntOrNull()?.coerceIn(1, 999) ?: 1
                    val price = priceText.toDoubleOrNull()
                    scope.launch {
                        val finalPath = previewBitmap?.let { mediaService.saveBitmapPrivately(it) }
                            ?: existingImagePath
                        onSaveGarment(
                            AddGarmentDraft(
                                id = editingDraft?.id,
                                name = trimmedName,
                                categoryGroup = categoryGroup,
                                subcategory = subcategory,
                                quantity = qty,
                                color = color,
                                brand = brand,
                                size = size,
                                fabric = fabric,
                                purchaseDateEpochMillis = editingDraft?.purchaseDateEpochMillis ?: System.currentTimeMillis(),
                                price = price,
                                storageLocation = storageLocation,
                                careInstructions = careInstructions,
                                notes = notes,
                                imagePath = finalPath,
                                sourceUrl = sourceUrl.takeIf { it.isNotBlank() },
                                formality = formality,
                                isFavorite = editingDraft?.isFavorite ?: false,
                            ),
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.padding(end = 8.dp).testTag("save_garment_button"),
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save")
            }
        }

        if (editingDraft == null) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Camera", maxLines = 1) },
                    icon = { Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Gallery", maxLines = 1) },
                    icon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("URL", maxLines = 1) },
                    icon = { Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Manual", maxLines = 1) },
                    icon = { Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (formError != null) {
                item {
                    GlassSurfaceCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text(
                            text = formError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            // Capture mode panel
            when (selectedTab) {
                0 -> item {
                    GlassSurfaceCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Photograph Garment", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Capture a clean photo on a neutral surface, then crop, rotate, or auto-tag with Gemini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = {
                                    formError = null
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        val (file, uri) = mediaService.createCameraCaptureTarget()
                                        pendingCameraFile = file
                                        pendingCameraUri = uri
                                        takePictureLauncher.launch(uri)
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("launch_camera_button"),
                            ) {
                                Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (previewBitmap == null) "Open Camera" else "Retake Photo")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        categoryGroup = CategoryGroup.TOPS.name
                                        subcategory = "Shirts"
                                        formError = null
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) {
                                            val (file, uri) = mediaService.createCameraCaptureTarget()
                                            pendingCameraFile = file
                                            pendingCameraUri = uri
                                            takePictureLauncher.launch(uri)
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("camera_shirt_shortcut"),
                                ) { Text("Snap Shirt", maxLines = 1) }
                                OutlinedButton(
                                    onClick = {
                                        categoryGroup = CategoryGroup.BOTTOMS.name
                                        subcategory = "Trousers"
                                        formError = null
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) {
                                            val (file, uri) = mediaService.createCameraCaptureTarget()
                                            pendingCameraFile = file
                                            pendingCameraUri = uri
                                            takePictureLauncher.launch(uri)
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("camera_pants_shortcut"),
                                ) { Text("Snap Pants", maxLines = 1) }
                            }
                        }
                    }
                }
                1 -> item {
                    GlassSurfaceCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Upload Shirt or Pants Photo", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Uses Android Photo Picker with zero broad storage permissions. Pick one shirt/pants photo to drape onto the 3D hanger or up to 10 for batch import.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        categoryGroup = CategoryGroup.TOPS.name
                                        subcategory = "Shirts"
                                        galleryMultiLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("gallery_shirt_shortcut"),
                                ) { Text("Shirt Photo", maxLines = 1) }
                                Button(
                                    onClick = {
                                        categoryGroup = CategoryGroup.BOTTOMS.name
                                        subcategory = "Trousers"
                                        galleryMultiLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("gallery_pants_shortcut"),
                                ) { Text("Pants Photo", maxLines = 1) }
                            }
                            OutlinedButton(
                                onClick = {
                                    galleryMultiLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("launch_gallery_picker"),
                            ) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Choose Any Photo(s)")
                            }
                            if (multiGalleryUris.size > 1) {
                                Text(
                                    "${multiGalleryUris.size} images selected for individual garment records.",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Button(
                                    onClick = {
                                        onSaveMultipleGallery(
                                            multiGalleryUris,
                                            categoryGroup,
                                            subcategory,
                                            rotationDegrees,
                                            cropAspect,
                                            isolateBackground,
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Import ${multiGalleryUris.size} Garments")
                                }
                            }
                        }
                    }
                }
                2 -> item {
                    GlassSurfaceCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Import Image or Product URL", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Paste a direct https:// image URL or a shopping product link. If a website restricts automated reading, you can upload a photo or fill details manually below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                placeholder = { Text("https://example.com/shirt.jpg") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("url_import_input"),
                            )
                            Button(
                                onClick = {
                                    if (urlInput.isBlank()) {
                                        formError = "Paste an https:// image or product link first."
                                    } else {
                                        formError = null
                                        onImportUrl(urlInput)
                                    }
                                },
                                enabled = !isImportingUrl,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("fetch_url_button"),
                            ) {
                                if (isImportingUrl) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Fetching...")
                                } else {
                                    Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Fetch & Preview")
                                }
                            }
                            if (urlImportState is UrlImportResult.Error) {
                                Text(
                                    text = urlImportState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            } else if (urlImportState is UrlImportResult.ProductPage) {
                                Text(
                                    text = "Product details extracted into the editable form below. Verify before saving.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            // Live 3D Texture & Hanger Preview (always available — updates live as you upload a photo or pick color/fabric!)
            item {
                GlassSurfaceCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (previewBitmap != null && !show3DPreview) "Crop & Adjust Photo" else "Live 3D Rack Preview",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (previewBitmap != null) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = show3DPreview && drapePhotoIn3D,
                                        onClick = {
                                            show3DPreview = true
                                            drapePhotoIn3D = true
                                        },
                                        label = { Text("3D Drape", maxLines = 1) },
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = show3DPreview && !drapePhotoIn3D,
                                        onClick = {
                                            show3DPreview = true
                                            drapePhotoIn3D = false
                                        },
                                        label = { Text("On Hanger", maxLines = 1) },
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = !show3DPreview,
                                        onClick = { show3DPreview = false },
                                        label = { Text("Crop", maxLines = 1) },
                                    )
                                }
                            }
                        }

                        if (previewBitmap != null && !show3DPreview) {
                            Image(
                                bitmap = previewBitmap!!.asImageBitmap(),
                                contentDescription = "Garment preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                GarmentRackVisual(
                                    imagePath = existingImagePath,
                                    categoryGroup = categoryGroup,
                                    subcategory = subcategory,
                                    colorName = color,
                                    contentDescription = name.ifBlank { subcategory },
                                    fabric = fabric,
                                    itemName = name,
                                    previewBitmap = previewBitmap,
                                    drapePhotoIn3D = drapePhotoIn3D,
                                    modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
                                )
                            }
                        }

                        if (previewBitmap != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = { rotationDegrees = (rotationDegrees + 90f) % 360f },
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(Icons.Outlined.RotateRight, contentDescription = "Rotate 90 degrees", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Rotate")
                                }
                                CropAspect.entries.forEach { aspect ->
                                    FilterChip(
                                        selected = cropAspect == aspect,
                                        onClick = { cropAspect = aspect },
                                        label = { Text(aspect.label.substringBefore(" ")) },
                                        leadingIcon = if (cropAspect == aspect) {
                                            { Icon(Icons.Outlined.Crop, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                        } else null,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("Remove flat background (cutout PNG)", style = MaterialTheme.typography.bodyMedium)
                                }
                                Switch(checked = isolateBackground, onCheckedChange = { isolateBackground = it })
                            }
                            Button(
                                onClick = { onAnalyzeWithAi(previewBitmap, name) },
                                enabled = garmentAiState !is AiUiState.Loading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("ai_auto_tag_button"),
                            ) {
                                if (garmentAiState is AiUiState.Loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(garmentAiState.status)
                                } else {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Auto-Tag with Gemini AI")
                                }
                            }
                            if (garmentAiState is AiUiState.Error) {
                                Text(
                                    text = garmentAiState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        } else {
                            Text(
                                text = "Preview updates live with your fabric texture, color, or uploaded shirt/pants photo.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Editable Details Form (supports manual no-photo entry for essentials!)
            item {
                GlassSurfaceCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = if (selectedTab == 3) "Manual Garment Details" else "Confirm Details",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                formError = null
                            },
                            label = { Text("Item name *") },
                            placeholder = { Text("e.g. Oxford White Shirt, Merino Socks") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("garment_name_input"),
                        )

                        Text("Category Group", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CategoryGroup.entries) { group ->
                                FilterChip(
                                    selected = categoryGroup == group.name,
                                    onClick = {
                                        categoryGroup = group.name
                                        val firstSub = categories.firstOrNull { it.groupName == group.name }?.subcategoryName
                                        if (firstSub != null) subcategory = firstSub
                                    },
                                    label = { Text(group.label) },
                                )
                            }
                        }

                        Text("Subcategory", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(groupSubcategories) { sub ->
                                FilterChip(
                                    selected = subcategory == sub,
                                    onClick = { subcategory = sub },
                                    label = { Text(sub) },
                                )
                            }
                        }

                        if (categoryGroup == CategoryGroup.INNERWEAR.name || categoryGroup == CategoryGroup.ESSENTIALS.name) {
                            Text(
                                "Privacy note: Photos are optional for innerwear and personal essentials.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = quantityText,
                                onValueChange = { quantityText = it.filter(Char::isDigit).take(3) },
                                label = { Text("Quantity") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = size,
                                onValueChange = { size = it },
                                label = { Text("Size") },
                                placeholder = { Text("M / 32 / 10") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Text("Color", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(WardrobeColorPalette.swatches) { swatch ->
                                val selected = color.equals(swatch.name, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { color = swatch.name },
                                    label = { Text(swatch.name) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(androidx.compose.ui.graphics.Color(swatch.hex)),
                                        )
                                    },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = color,
                            onValueChange = { color = it },
                            label = { Text("Color (custom optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Text("Formality", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(FormalityLevel.entries) { level ->
                                FilterChip(
                                    selected = formality == level.name,
                                    onClick = { formality = level.name },
                                    label = { Text(level.label) },
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = brand,
                                onValueChange = { brand = it },
                                label = { Text("Brand") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = fabric,
                                onValueChange = { fabric = it },
                                label = { Text("Fabric / Texture") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Text("Fabric Texture Finish", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(FabricWeave.entries) { weave ->
                                val selected = fabric.equals(weave.label, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { fabric = weave.label },
                                    label = { Text(weave.label, maxLines = 1) },
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = priceText,
                                onValueChange = { priceText = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("Price") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = storageLocation,
                                onValueChange = { storageLocation = it },
                                label = { Text("Location") },
                                placeholder = { Text("Top drawer") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        OutlinedTextField(
                            value = careInstructions,
                            onValueChange = { careInstructions = it },
                            label = { Text("Care instructions") },
                            placeholder = { Text("Cold wash, hang dry") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Personal notes") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}
