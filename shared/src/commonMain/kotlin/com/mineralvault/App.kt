package com.mineralvault

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.mineralvault.data.CatalogRepository
import com.mineralvault.data.DatabaseDriverFactory
import com.mineralvault.db.MineralVaultDb
import com.mineralvault.i18n.LocalAppLanguage
import com.mineralvault.i18n.LocalAppStrings
import com.mineralvault.i18n.stringsFor
import com.mineralvault.model.AttributeValue
import com.mineralvault.model.MediaAsset
import com.mineralvault.model.QrPayload
import com.mineralvault.platform.CameraCaptureScreen
import com.mineralvault.platform.LabelShareHelper
import com.mineralvault.platform.QrScannerScreen
import com.mineralvault.platform.rememberGalleryPhotoPicker
import com.mineralvault.state.CameraLaunchMode
import com.mineralvault.state.CatalogStore
import com.mineralvault.theme.MineralVaultTheme
import com.mineralvault.ui.CatalogListScreen
import com.mineralvault.ui.FilterSheetContent
import com.mineralvault.ui.FullScreenPhotoViewer
import com.mineralvault.ui.SpecimenDetailScreen
import com.mineralvault.ui.SpecimenEditorContent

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
    var pendingGalleryMode by remember { mutableStateOf<CameraLaunchMode?>(null) }
    val launchGalleryPicker = rememberGalleryPhotoPicker { pickedPhotos ->
        val mode = pendingGalleryMode
        pendingGalleryMode = null
        if (mode != null) {
            store.onGalleryPhotosPicked(mode, pickedPhotos)
        }
    }
    val openGallery: (CameraLaunchMode) -> Unit = { mode ->
        pendingGalleryMode = mode
        launchGalleryPicker()
    }

    val strings = stringsFor(state.language)
    val layoutDirection = if (state.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalAppLanguage provides state.language,
        LocalLayoutDirection provides layoutDirection
    ) {
    MineralVaultTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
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
                        media = state.selectedItemMedia,
                        initialAsset = fullScreenPhoto!!,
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
                            onPickFromGallery = { openGallery(CameraLaunchMode.ATTACH_TO_SELECTED) },
                            onPhotoClick = { fullScreenPhoto = it },
                            onPrintQrLabel = {
                                val locality = (selected.attributes["locality"] as? AttributeValue.TextVal)?.value
                                val sub = listOfNotNull(selected.catalogCode, locality)
                                    .joinToString(" • ")
                                    .ifBlank { null }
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
                            onAddSpecimen = store::openNewSpecimenEditor,
                            onToggleLanguage = store::toggleLanguage
                        )
                    }
                }
            }

            if (state.isFilterSheetOpen) {
                val tpl = state.activeTemplate
                if (tpl != null) {
                    ModalBottomSheet(
                        onDismissRequest = { store.setFilterSheetOpen(false) },
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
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
                    ModalBottomSheet(
                        onDismissRequest = store::closeEditor,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        SpecimenEditorContent(
                            initial = editing,
                            template = tpl,
                            locations = state.locations,
                            pendingPhotos = state.pendingEditorPhotos,
                            pendingQrAlias = state.pendingQrAliasToBind,
                            onTakePhoto = { store.openCamera(CameraLaunchMode.ATTACH_TO_EDITOR) },
                            onPickFromGallery = { openGallery(CameraLaunchMode.ATTACH_TO_EDITOR) },
                            onDismiss = store::closeEditor,
                            onSave = { title, code, notes, locationId, status, attrs ->
                                store.saveSpecimen(
                                    existingId = editing.id,
                                    templateId = tpl.id,
                                    title = title,
                                    catalogCode = code,
                                    notes = notes,
                                    locationId = locationId,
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
                    title = { Text(strings.unrecognizedQrTitle) },
                    text = {
                        Text(strings.unrecognizedQrMessage(unboundCode))
                    },
                    confirmButton = {
                        Button(onClick = { store.createSpecimenForExternalQr(unboundCode) }) {
                            Text(strings.createAndLink)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = store::dismissUnboundQrPrompt) { Text(strings.cancel) }
                    }
                )
            }
        }
    }
    }
}
