package com.mineralvault

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mineralvault.data.CatalogRepository
import com.mineralvault.data.DatabaseDriverFactory
import com.mineralvault.db.MineralVaultDb
import com.mineralvault.model.AttributeDef
import com.mineralvault.model.AttributeValue
import com.mineralvault.model.ItemStatus
import com.mineralvault.model.MediaAsset
import com.mineralvault.model.QrPayload
import com.mineralvault.model.SpecimenItem
import com.mineralvault.model.SpecimenTemplate
import com.mineralvault.platform.CameraCaptureScreen
import com.mineralvault.platform.CapturedPhotoResult
import com.mineralvault.platform.LabelShareHelper
import com.mineralvault.platform.LocalPhotoImage
import com.mineralvault.platform.QrCodeImage
import com.mineralvault.platform.QrScannerScreen
import com.mineralvault.state.CameraLaunchMode
import com.mineralvault.state.CatalogStore
import com.mineralvault.state.CatalogUiState
import com.mineralvault.theme.MineralVaultTheme

@Composable
fun MineralVaultApp(
    driverFactory: DatabaseDriverFactory,
    labelShareHelper: LabelShareHelper,
    seedDemoData: Boolean = false
) {
    val store = remember(driverFactory, seedDemoData) {
        val db = MineralVaultDb(driverFactory.createDriver())
        val repo = CatalogRepository(db)
        if (seedDemoData) repo.seedDemoCollectionIfNeeded()
        CatalogStore(repo)
    }
    MineralVaultRoot(store = store, labelShareHelper = labelShareHelper)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MineralVaultRoot(
    store: CatalogStore,
    labelShareHelper: LabelShareHelper
) {
    val state by store.state.collectAsState()
    var fullScreenPhoto by remember { mutableStateOf<MediaAsset?>(null) }

    MineralVaultTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            when {
                state.cameraMode != null -> {
                    CameraCaptureScreen(
                        onPhotosConfirmed = store::onPhotosCaptured,
                        onClose = store::closeCamera
                    )
                }
                state.isQrScannerOpen -> {
                    QrScannerScreen(
                        onQrScanned = store::onQrScanned,
                        onClose = store::closeQrScanner
                    )
                }
                fullScreenPhoto != null -> {
                    FullScreenPhotoViewer(
                        asset = fullScreenPhoto!!,
                        onClose = { fullScreenPhoto = null }
                    )
                }
                else -> {
                    val selected = state.selectedItem
                    if (selected != null) {
                        SpecimenDetailScreen(
                            item = selected,
                            media = state.selectedItemMedia,
                            template = state.templates.firstOrNull { it.id == selected.templateId },
                            locationName = state.locationName(selected.locationId),
                            onBack = { store.selectItem(null) },
                            onEdit = { store.openEditSpecimen(selected) },
                            onDelete = { store.deleteSpecimen(selected.id) },
                            onAddPhoto = { store.openCamera(CameraLaunchMode.ATTACH_TO_SELECTED) },
                            onPhotoClick = { fullScreenPhoto = it },
                            onPrintQrLabel = {
                                val locality = (selected.attributes["locality"] as? AttributeValue.TextVal)?.value
                                val sub = listOfNotNull(selected.catalogCode, locality).joinToString(" • ").ifBlank { null }
                                labelShareHelper.shareQrLabelPdf(
                                    title = selected.title,
                                    subtitle = sub,
                                    payload = QrPayload.encodeItem(selected.id)
                                )
                            }
                        )
                    } else {
                        CatalogListScreen(
                            state = state,
                            onSearchChange = store::updateSearch,
                            onOpenQrScanner = store::openQrScanner,
                            onOpenFilter = { store.setFilterSheetOpen(true) },
                            onClearFilters = store::clearFilters,
                            onDismissBanner = store::dismissQrBanner,
                            onSelectItem = store::selectItem,
                            onQuickCamera = { store.openCamera(CameraLaunchMode.NEW_SPECIMEN) },
                            onAddSpecimen = store::openNewSpecimenEditor
                        )
                    }
                }
            }

            if (state.isFilterSheetOpen) {
                val tpl = state.activeTemplate
                if (tpl != null) {
                    ModalBottomSheet(onDismissRequest = { store.setFilterSheetOpen(false) }) {
                        FilterSheetContent(
                            template = tpl,
                            state = state,
                            onToggleTextFacet = store::toggleTextFacet,
                            onUpdateNumRange = store::updateNumRange,
                            onClear = store::clearFilters,
                            onClose = { store.setFilterSheetOpen(false) }
                        )
                    }
                }
            }

            val editing = state.editingItem
            if (state.isEditorOpen && editing != null && state.cameraMode == null) {
                val tpl = state.templates.firstOrNull { it.id == editing.templateId } ?: state.activeTemplate
                if (tpl != null) {
                    ModalBottomSheet(onDismissRequest = store::closeEditor) {
                        SpecimenEditorContent(
                            initial = editing,
                            template = tpl,
                            pendingPhotos = state.pendingEditorPhotos,
                            pendingQrAlias = state.pendingQrAliasToBind,
                            onTakePhoto = { store.openCamera(CameraLaunchMode.ATTACH_TO_EDITOR) },
                            onDismiss = store::closeEditor,
                            onSave = { title, code, notes, status, attrs ->
                                store.saveSpecimen(
                                    existingId = editing.id,
                                    templateId = tpl.id,
                                    title = title,
                                    catalogCode = code,
                                    notes = notes,
                                    locationId = editing.locationId,
                                    status = status,
                                    attributes = attrs
                                )
                            }
                        )
                    }
                }
            }

            val unboundCode = state.unboundQrCodePrompt
            if (unboundCode != null) {
                AlertDialog(
                    onDismissRequest = store::dismissUnboundQrPrompt,
                    title = { Text("Unrecognized QR Sticker") },
                    text = {
                        Text("QR code \"$unboundCode\" isn't linked yet. Create a new specimen and bind this QR sticker to it?")
                    },
                    confirmButton = {
                        Button(onClick = { store.createSpecimenForExternalQr(unboundCode) }) {
                            Text("Create & Link")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = store::dismissUnboundQrPrompt) { Text("Cancel") }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CatalogListScreen(
    state: CatalogUiState,
    onSearchChange: (String) -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenFilter: () -> Unit,
    onClearFilters: () -> Unit,
    onDismissBanner: () -> Unit,
    onSelectItem: (SpecimenItem) -> Unit,
    onQuickCamera: () -> Unit,
    onAddSpecimen: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MineralVault", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = onOpenQrScanner) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan QR Code")
                    }
                    IconButton(onClick = onOpenFilter) {
                        BadgedBox(
                            badge = {
                                if (state.filter.activeFacetCount > 0) {
                                    Badge { Text(state.filter.activeFacetCount.toString()) }
                                }
                            }
                        ) {
                            Icon(Icons.Default.FilterList, contentDescription = "Filter specimens")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SmallFloatingActionButton(onClick = onAddSpecimen) {
                    Icon(Icons.Default.Add, contentDescription = "Add specimen manually")
                }
                FloatingActionButton(onClick = onQuickCamera) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = "Capture specimen with camera")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            if (state.qrBannerMessage != null) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.qrBannerMessage,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissBanner) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = state.filter.searchText,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search species, locality, code, notes...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.filter.searchText.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true
            )

            if (state.filter.activeFacetCount > 0) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    state.filter.textFacets.forEach { (key, values) ->
                        values.forEach { value ->
                            AssistChip(onClick = onOpenFilter, label = { Text("$key: $value") })
                        }
                    }
                    state.filter.numRanges.forEach { (key, range) ->
                        AssistChip(
                            onClick = onOpenFilter,
                            label = { Text("$key: ${range.min ?: "–"}..${range.max ?: "–"}") }
                        )
                    }
                    TextButton(onClick = onClearFilters) { Text("Clear all") }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (state.items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (state.filter.searchText.isNotBlank() || state.filter.activeFacetCount > 0) {
                                "No specimens match the current search or filters."
                            } else {
                                "No specimens yet. Tap the camera button to snap your first crystal!"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 140.dp)
                ) {
                    items(state.items, key = { it.id }) { item ->
                        SpecimenCard(
                            item = item,
                            thumbPath = state.coverThumbsByItemId[item.id],
                            locationName = state.locationName(item.locationId),
                            onClick = { onSelectItem(item) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpecimenCard(
    item: SpecimenItem,
    thumbPath: String?,
    locationName: String?,
    onClick: () -> Unit
) {
    val locality = (item.attributes["locality"] as? AttributeValue.TextVal)?.value
    val mohs = (item.attributes["mohs"] as? AttributeValue.NumVal)?.value
    val system = (item.attributes["crystal_system"] as? AttributeValue.TextVal)?.value
    val uv = (item.attributes["uv_response"] as? AttributeValue.MultiVal)?.values.orEmpty()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (thumbPath != null) {
                LocalPhotoImage(
                    path = thumbPath,
                    contentDescription = item.title,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (!item.catalogCode.isNullOrBlank()) {
                        Text(
                            text = item.catalogCode,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (!locality.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = locality,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!system.isNullOrBlank()) {
                        AssistChip(onClick = onClick, label = { Text(system) })
                    }
                    if (mohs != null) {
                        AssistChip(onClick = onClick, label = { Text("Mohs $mohs") })
                    }
                    uv.filter { it != "None" }.take(2).forEach { tag ->
                        AssistChip(onClick = onClick, label = { Text("UV: $tag") })
                    }
                    if (!locationName.isNullOrBlank()) {
                        AssistChip(onClick = onClick, label = { Text(locationName) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpecimenDetailScreen(
    item: SpecimenItem,
    media: List<MediaAsset>,
    template: SpecimenTemplate?,
    locationName: String?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddPhoto: () -> Unit,
    onPhotoClick: (MediaAsset) -> Unit,
    onPrintQrLabel: () -> Unit
) {
    val qrPayload = QrPayload.encodeItem(item.id)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item.catalogCode ?: "Specimen") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onAddPhoto) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = "Add Photo")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (!locationName.isNullOrBlank()) {
                Text("Storage: $locationName", style = MaterialTheme.typography.bodyMedium)
            }

            // Photo Gallery Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Photos (${media.size})", style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = onAddPhoto) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Photo")
                }
            }
            if (media.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(media, key = { it.id }) { asset ->
                        Box(
                            modifier = Modifier
                                .size(130.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPhotoClick(asset) }
                        ) {
                            LocalPhotoImage(
                                path = asset.localThumb,
                                contentDescription = asset.role.displayName,
                                modifier = Modifier.fillMaxSize()
                            )
                            Text(
                                text = asset.role.displayName,
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(topEnd = 8.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Visual Scannable QR Code Card + PDF Label Export
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    QrCodeImage(
                        payload = qrPayload,
                        modifier = Modifier.size(120.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Specimen QR Label", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = qrPayload,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                        Button(
                            onClick = onPrintQrLabel,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Print / Share PDF")
                        }
                    }
                }
            }

            HorizontalDivider()

            template?.attributes.orEmpty().forEach { def ->
                val value = item.attributes[def.key] ?: return@forEach
                val display = formatAttributeValue(def, value)
                if (display.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = def.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = display,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (item.notes.isNotBlank()) {
                HorizontalDivider()
                Text("Notes", style = MaterialTheme.typography.titleSmall)
                Text(item.notes, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun FullScreenPhotoViewer(
    asset: MediaAsset,
    onClose: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        LocalPhotoImage(
            path = asset.localPrev,
            contentDescription = asset.role.displayName,
            modifier = Modifier.fillMaxSize()
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(top = 40.dp, bottom = 10.dp, start = 12.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
            }
            Text(asset.role.displayName, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSheetContent(
    template: SpecimenTemplate,
    state: CatalogUiState,
    onToggleTextFacet: (String, String) -> Unit,
    onUpdateNumRange: (String, Double?, Double?) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Multi-Facet Filters", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = onClear) { Text("Reset") }
        }

        template.attributes.filter { it.filterable }.forEach { def ->
            when (def) {
                is AttributeDef.EnumSingle -> {
                    Text(def.label, style = MaterialTheme.typography.titleSmall)
                    val selected = state.filter.textFacets[def.key].orEmpty()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        def.options.forEach { opt ->
                            FilterChip(
                                selected = opt in selected,
                                onClick = { onToggleTextFacet(def.key, opt) },
                                label = { Text(opt) }
                            )
                        }
                    }
                }
                is AttributeDef.EnumMulti -> {
                    Text(def.label, style = MaterialTheme.typography.titleSmall)
                    val selected = state.filter.textFacets[def.key].orEmpty()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        def.options.forEach { opt ->
                            FilterChip(
                                selected = opt in selected,
                                onClick = { onToggleTextFacet(def.key, opt) },
                                label = { Text(opt) }
                            )
                        }
                    }
                }
                is AttributeDef.Number -> {
                    val current = state.filter.numRanges[def.key]
                    var minText by remember(def.key, current?.min) {
                        mutableStateOf(current?.min?.toString().orEmpty())
                    }
                    var maxText by remember(def.key, current?.max) {
                        mutableStateOf(current?.max?.toString().orEmpty())
                    }
                    Text(
                        text = def.label + (def.unit?.let { " ($it)" }.orEmpty()),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = minText,
                            onValueChange = {
                                minText = it
                                onUpdateNumRange(def.key, it.toDoubleOrNull(), maxText.toDoubleOrNull())
                            },
                            label = { Text("Min") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = maxText,
                            onValueChange = {
                                maxText = it
                                onUpdateNumRange(def.key, minText.toDoubleOrNull(), it.toDoubleOrNull())
                            },
                            label = { Text("Max") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
                else -> Unit
            }
        }

        Button(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Show ${state.items.size} Specimens")
        }
        Spacer(Modifier.height(20.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpecimenEditorContent(
    initial: SpecimenItem,
    template: SpecimenTemplate,
    pendingPhotos: List<CapturedPhotoResult>,
    pendingQrAlias: String?,
    onTakePhoto: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String?, String, ItemStatus, Map<String, AttributeValue>) -> Unit
) {
    var title by remember(initial.id) { mutableStateOf(initial.title) }
    var catalogCode by remember(initial.id) { mutableStateOf(initial.catalogCode.orEmpty()) }
    var notes by remember(initial.id) { mutableStateOf(initial.notes) }
    val attrs = remember(initial.id) {
        mutableStateMapOf<String, AttributeValue>().apply { putAll(initial.attributes) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (initial.id.isBlank()) "New ${template.name}" else "Edit Specimen",
            style = MaterialTheme.typography.titleLarge
        )

        if (!pendingQrAlias.isNullOrBlank()) {
            Text(
                text = "Linking QR sticker: $pendingQrAlias",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Camera Photos Row inside Editor
        OutlinedButton(onClick = onTakePhoto, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.PhotoCamera, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                if (pendingPhotos.isEmpty()) "Add Photos with Camera"
                else "Add More Photos (${pendingPhotos.size} ready)"
            )
        }

        if (pendingPhotos.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(pendingPhotos, key = { it.id }) { shot ->
                    LocalPhotoImage(
                        path = shot.localThumb,
                        contentDescription = shot.role.displayName,
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp))
                    )
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title *") },
            placeholder = { Text("e.g., Fluorite on Quartz – Rogerley Mine") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = catalogCode,
            onValueChange = { catalogCode = it },
            label = { Text("Catalog Code") },
            placeholder = { Text("e.g., MIN-0042") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        template.attributes.forEach { def ->
            when (def) {
                is AttributeDef.Text -> {
                    val current = (attrs[def.key] as? AttributeValue.TextVal)?.value.orEmpty()
                    OutlinedTextField(
                        value = current,
                        onValueChange = { attrs[def.key] = AttributeValue.TextVal(it) },
                        label = { Text(def.label) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                is AttributeDef.Number -> {
                    val currentNum = (attrs[def.key] as? AttributeValue.NumVal)?.value
                    var raw by remember(def.key, initial.id) {
                        mutableStateOf(currentNum?.toString().orEmpty())
                    }
                    OutlinedTextField(
                        value = raw,
                        onValueChange = { text ->
                            raw = text
                            val parsed = text.toDoubleOrNull()
                            if (parsed != null) attrs[def.key] = AttributeValue.NumVal(parsed)
                            else attrs.remove(def.key)
                        },
                        label = { Text(def.label + (def.unit?.let { " ($it)" }.orEmpty())) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                is AttributeDef.EnumSingle -> {
                    val current = (attrs[def.key] as? AttributeValue.TextVal)?.value
                    Text(def.label, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        def.options.forEach { option ->
                            FilterChip(
                                selected = current == option,
                                onClick = {
                                    if (current == option) attrs.remove(def.key)
                                    else attrs[def.key] = AttributeValue.TextVal(option)
                                },
                                label = { Text(option) }
                            )
                        }
                    }
                }
                is AttributeDef.EnumMulti -> {
                    val selected = (attrs[def.key] as? AttributeValue.MultiVal)?.values?.toSet().orEmpty()
                    Text(def.label, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        def.options.forEach { option ->
                            FilterChip(
                                selected = option in selected,
                                onClick = {
                                    val next = selected.toMutableSet()
                                    if (!next.add(option)) next.remove(option)
                                    if (next.isEmpty()) attrs.remove(def.key)
                                    else attrs[def.key] = AttributeValue.MultiVal(next.toList())
                                },
                                label = { Text(option) }
                            )
                        }
                    }
                }
                is AttributeDef.Bool -> {
                    val checked = (attrs[def.key] as? AttributeValue.BoolVal)?.value ?: false
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(def.label, style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = checked,
                            onCheckedChange = { attrs[def.key] = AttributeValue.BoolVal(it) }
                        )
                    }
                }
                is AttributeDef.Dimensions -> {
                    val current = attrs[def.key] as? AttributeValue.DimVal
                    var l by remember(def.key, initial.id) { mutableStateOf(current?.length?.toString().orEmpty()) }
                    var w by remember(def.key, initial.id) { mutableStateOf(current?.width?.toString().orEmpty()) }
                    var h by remember(def.key, initial.id) { mutableStateOf(current?.height?.toString().orEmpty()) }
                    Text("${def.label} (${def.unit})", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = l,
                            onValueChange = {
                                l = it
                                attrs[def.key] = AttributeValue.DimVal(it.toDoubleOrNull(), w.toDoubleOrNull(), h.toDoubleOrNull())
                            },
                            label = { Text("L") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = w,
                            onValueChange = {
                                w = it
                                attrs[def.key] = AttributeValue.DimVal(l.toDoubleOrNull(), it.toDoubleOrNull(), h.toDoubleOrNull())
                            },
                            label = { Text("W") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = h,
                            onValueChange = {
                                h = it
                                attrs[def.key] = AttributeValue.DimVal(l.toDoubleOrNull(), w.toDoubleOrNull(), it.toDoubleOrNull())
                            },
                            label = { Text("H") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val missingRequired = template.attributes.any { it.required && it.key !in attrs }
                    val status = if (missingRequired) ItemStatus.NEEDS_DETAILS else ItemStatus.COMPLETE
                    onSave(title, catalogCode.ifBlank { null }, notes, status, attrs.toMap())
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Save")
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

private fun formatAttributeValue(def: AttributeDef, value: AttributeValue): String = when (value) {
    is AttributeValue.TextVal -> value.value
    is AttributeValue.NumVal -> {
        val unit = (def as? AttributeDef.Number)?.unit
        if (unit.isNullOrBlank()) value.value.toString() else "${value.value} $unit"
    }
    is AttributeValue.MultiVal -> value.values.joinToString(", ")
    is AttributeValue.BoolVal -> if (value.value) "Yes" else "No"
    is AttributeValue.DimVal -> value.formatDisplay((def as? AttributeDef.Dimensions)?.unit ?: "mm")
}
