package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.CatalogItem
import com.example.data.ImageCompressor
import com.example.data.PortfolioItem
import com.example.data.TradeCategory
import kotlinx.coroutines.launch

@Composable
fun PortfolioManagementCard(
    items: List<PortfolioItem>,
    availableTrades: List<TradeCategory>,
    isMutating: Boolean,
    onSave: (
        existingId: String?,
        title: String,
        trade: TradeCategory,
        description: String,
        completedDate: String,
        duration: String,
        location: String,
        photoData: List<String>,
        onComplete: (Boolean) -> Unit,
    ) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editorOpen by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<PortfolioItem?>(null) }
    var previewPhoto by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Previous Jobs & Photos",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (items.isEmpty()) "Showcase your completed work" else "${items.size} job${if (items.size == 1) "" else "s"} added",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = {
                        editingItem = null
                        editorOpen = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_portfolio_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }

            Spacer(Modifier.height(14.dp))

            if (items.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Text(
                        text = "Upload before/after photos, dates, and details from past jobs so homeowners trust your work.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items.forEachIndexed { index, item ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    TradeIconChip(trade = item.tradeCategory)
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingItem = item
                                            editorOpen = true
                                        },
                                        enabled = !isMutating,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit previous job",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDelete(item.id) },
                                        enabled = !isMutating,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete previous job",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }

                            if (item.photoData.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(item.photoData) { rawPhoto ->
                                        val model = remember(rawPhoto) { ImageCompressor.toCoilModel(rawPhoto) }
                                        AsyncImage(
                                            model = model,
                                            contentDescription = "${item.title} photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(92.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                                .clickable { previewPhoto = rawPhoto },
                                        )
                                    }
                                }
                            }

                            if (item.description.isNotBlank()) {
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            val meta = listOfNotNull(
                                item.completedDate.takeIf { it.isNotBlank() },
                                item.duration.takeIf { it.isNotBlank() },
                                item.location.takeIf { it.isNotBlank() },
                            ).joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (editorOpen) {
        PortfolioEditorSheet(
            existing = editingItem,
            availableTrades = availableTrades.ifEmpty { TradeCategory.entries },
            isMutating = isMutating,
            onDismiss = { editorOpen = false },
            onSave = { title, trade, desc, date, duration, location, photos ->
                onSave(editingItem?.id, title, trade, desc, date, duration, location, photos) { ok ->
                    if (ok) editorOpen = false
                }
            },
        )
    }

    previewPhoto?.let { raw ->
        PhotoViewerDialog(photoData = raw, onDismiss = { previewPhoto = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PortfolioEditorSheet(
    existing: PortfolioItem?,
    availableTrades: List<TradeCategory>,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        trade: TradeCategory,
        description: String,
        completedDate: String,
        duration: String,
        location: String,
        photoData: List<String>,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var selectedTrade by remember(existing) {
        mutableStateOf(existing?.tradeCategory ?: availableTrades.first())
    }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
    var completedDate by remember(existing) { mutableStateOf(existing?.completedDate.orEmpty()) }
    var duration by remember(existing) { mutableStateOf(existing?.duration.orEmpty()) }
    var location by remember(existing) { mutableStateOf(existing?.location.orEmpty()) }
    var photos by remember(existing) { mutableStateOf(existing?.photoData ?: emptyList()) }
    var isCompressing by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 3)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isCompressing = true
            formError = null
            val remaining = (3 - photos.size).coerceAtLeast(0)
            val newEncoded = mutableListOf<String>()
            for (uri in uris.take(remaining)) {
                ImageCompressor.compressToDataUri(
                    context = context,
                    uri = uri,
                    maxDimension = 720,
                    maxBytes = ImageCompressor.MAX_PORTFOLIO_PHOTO_BYTES,
                ).onSuccess { encoded ->
                    newEncoded.add(encoded)
                }.onFailure { err ->
                    formError = err.message ?: "Could not load selected photo."
                }
            }
            if (newEncoded.isNotEmpty()) {
                photos = (photos + newEncoded).take(3)
            }
            isCompressing = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (existing == null) "Add Previous Job" else "Edit Previous Job",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Zero-permission Photo Picker section
            Text(
                text = "Job photos (up to 3)",
                style = MaterialTheme.typography.labelLarge,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(photos) { raw ->
                    val model = remember(raw) { ImageCompressor.toCoilModel(raw) }
                    Box(modifier = Modifier.size(92.dp)) {
                        AsyncImage(
                            model = model,
                            contentDescription = "Selected job photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                        IconButton(
                            onClick = { photos = photos - raw },
                            modifier = Modifier.align(Alignment.TopEnd),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xCC111111),
                            ) {
                                Box(
                                    modifier = Modifier.size(26.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remove photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                if (photos.size < 3) {
                    item {
                        OutlinedButton(
                            onClick = {
                                multiPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isCompressing && !isMutating,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .size(92.dp)
                                .testTag("pick_portfolio_photo_button"),
                        ) {
                            if (isCompressing) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                                    Text("${photos.size}/3", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80); formError = null },
                label = { Text("Job title *") },
                placeholder = { Text("e.g., Custom oak wardrobe assembly") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("portfolio_title_input"),
            )

            Text("Service category", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TradeCategory.entries.forEach { trade ->
                    FilterChip(
                        selected = selectedTrade == trade,
                        onClick = { selectedTrade = trade },
                        label = { Text(trade.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(500) },
                label = { Text("Work details (optional)") },
                placeholder = { Text("Materials used, what was repaired or installed, results…") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = completedDate,
                    onValueChange = { completedDate = it.take(40) },
                    label = { Text("Completed") },
                    placeholder = { Text("Dec 2026") },
                    leadingIcon = { Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = duration,
                    onValueChange = { duration = it.take(40) },
                    label = { Text("Time taken") },
                    placeholder = { Text("4 hours") },
                    leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = location,
                onValueChange = { location = it.take(80) },
                label = { Text("Area / neighborhood (optional)") },
                placeholder = { Text("e.g., Oakwood") },
                leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            AnimatedVisibility(visible = formError != null) {
                Text(
                    text = formError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = {
                    if (title.trim().length < 2) {
                        formError = "Enter a job title (at least 2 characters)."
                    } else {
                        formError = null
                        onSave(title, selectedTrade, description, completedDate, duration, location, photos)
                    }
                },
                enabled = !isMutating && !isCompressing,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_portfolio_button"),
            ) {
                if (isMutating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (existing == null) "Save Previous Job" else "Update Previous Job")
                }
            }
        }
    }
}

@Composable
fun CatalogManagementCard(
    items: List<CatalogItem>,
    availableTrades: List<TradeCategory>,
    isMutating: Boolean,
    onSave: (
        existingId: String?,
        name: String,
        trade: TradeCategory,
        description: String,
        estimatedDuration: String,
        priceNote: String,
        photoData: String,
        onComplete: (Boolean) -> Unit,
    ) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editorOpen by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<CatalogItem?>(null) }
    var previewPhoto by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Service Catalog",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (items.isEmpty()) "List specific services with photos" else "${items.size} service${if (items.size == 1) "" else "s"} in catalog",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = {
                        editingItem = null
                        editorOpen = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_catalog_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }

            Spacer(Modifier.height(14.dp))

            if (items.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Text(
                        text = "Add items to your service catalog (e.g., Ceiling Fan Fitting, Pipe Leak Repair) with a photo and typical time needed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items.forEachIndexed { index, item ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            if (item.photoData.isNotBlank()) {
                                val model = remember(item.photoData) { ImageCompressor.toCoilModel(item.photoData) }
                                AsyncImage(
                                    model = model,
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .clickable { previewPhoto = item.photoData },
                                )
                            } else {
                                Surface(
                                    modifier = Modifier.size(68.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = item.tradeCategory.icon(),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = listOfNotNull(
                                        item.tradeCategory.label,
                                        item.estimatedDuration.takeIf { it.isNotBlank() },
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (item.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = item.priceNote.ifBlank { "Price depends on work & time" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            Column {
                                IconButton(
                                    onClick = {
                                        editingItem = item
                                        editorOpen = true
                                    },
                                    enabled = !isMutating,
                                ) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "Edit catalog service",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onDelete(item.id) },
                                    enabled = !isMutating,
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete catalog service",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editorOpen) {
        CatalogEditorSheet(
            existing = editingItem,
            availableTrades = availableTrades.ifEmpty { TradeCategory.entries },
            isMutating = isMutating,
            onDismiss = { editorOpen = false },
            onSave = { name, trade, desc, duration, priceNote, photo ->
                onSave(editingItem?.id, name, trade, desc, duration, priceNote, photo) { ok ->
                    if (ok) editorOpen = false
                }
            },
        )
    }

    previewPhoto?.let { raw ->
        PhotoViewerDialog(photoData = raw, onDismiss = { previewPhoto = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CatalogEditorSheet(
    existing: CatalogItem?,
    availableTrades: List<TradeCategory>,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        trade: TradeCategory,
        description: String,
        estimatedDuration: String,
        priceNote: String,
        photoData: String,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var selectedTrade by remember(existing) {
        mutableStateOf(existing?.tradeCategory ?: availableTrades.first())
    }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
    var estimatedDuration by remember(existing) { mutableStateOf(existing?.estimatedDuration.orEmpty()) }
    var priceNote by remember(existing) { mutableStateOf(existing?.priceNote.orEmpty()) }
    var photoData by remember(existing) { mutableStateOf(existing?.photoData.orEmpty()) }
    var isCompressing by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val singlePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isCompressing = true
            formError = null
            ImageCompressor.compressToDataUri(
                context = context,
                uri = uri,
                maxDimension = 800,
                maxBytes = ImageCompressor.MAX_CATALOG_PHOTO_BYTES,
            ).onSuccess { encoded ->
                photoData = encoded
            }.onFailure { err ->
                formError = err.message ?: "Could not load selected photo."
            }
            isCompressing = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (existing == null) "Add Catalog Service" else "Edit Catalog Service",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (photoData.isNotBlank()) {
                    val model = remember(photoData) { ImageCompressor.toCoilModel(photoData) }
                    Box(modifier = Modifier.size(88.dp)) {
                        AsyncImage(
                            model = model,
                            contentDescription = "Catalog service photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                        IconButton(
                            onClick = { photoData = "" },
                            modifier = Modifier.align(Alignment.TopEnd),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xCC111111),
                            ) {
                                Box(
                                    modifier = Modifier.size(26.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remove photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        singlePhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isCompressing && !isMutating,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("pick_catalog_photo_button"),
                ) {
                    if (isCompressing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Processing…")
                    } else {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (photoData.isBlank()) "Upload Photo" else "Change Photo")
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(80); formError = null },
                label = { Text("Service name *") },
                placeholder = { Text("e.g., Ceiling fan installation") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("catalog_name_input"),
            )

            Text("Category", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TradeCategory.entries.forEach { trade ->
                    FilterChip(
                        selected = selectedTrade == trade,
                        onClick = { selectedTrade = trade },
                        label = { Text(trade.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(400) },
                label = { Text("What's included (optional)") },
                placeholder = { Text("Tools, inspection, finishing details…") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = estimatedDuration,
                onValueChange = { estimatedDuration = it.take(40) },
                label = { Text("Estimated time (optional)") },
                placeholder = { Text("e.g., 1–2 hours") },
                leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = priceNote,
                onValueChange = { priceNote = it.take(80) },
                label = { Text("Pricing note (optional)") },
                placeholder = { Text("Depends on nature of work & time") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            AnimatedVisibility(visible = formError != null) {
                Text(
                    text = formError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = {
                    if (name.trim().length < 2) {
                        formError = "Enter a service name (at least 2 characters)."
                    } else {
                        formError = null
                        onSave(name, selectedTrade, description, estimatedDuration, priceNote, photoData)
                    }
                },
                enabled = !isMutating && !isCompressing,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_catalog_button"),
            ) {
                if (isMutating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (existing == null) "Save Catalog Service" else "Update Catalog Service")
                }
            }
        }
    }
}

@Composable
fun PhotoViewerDialog(
    photoData: String,
    onDismiss: () -> Unit,
) {
    val model = remember(photoData) { ImageCompressor.toCoilModel(photoData) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xEE000000))
                .clickable(onClick = onDismiss),
        ) {
            AsyncImage(
                model = model,
                contentDescription = "Full size work photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(20.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0x99000000),
                ) {
                    Box(
                        modifier = Modifier.size(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close photo",
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }
}
