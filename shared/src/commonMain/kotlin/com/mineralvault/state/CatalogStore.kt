package com.mineralvault.state

import com.mineralvault.data.CatalogRepository
import com.mineralvault.data.FilterQuery
import com.mineralvault.data.NumRangeFilter
import com.mineralvault.data.QrResolution
import com.mineralvault.i18n.AppLanguage
import com.mineralvault.model.AttributeValue
import com.mineralvault.model.ItemStatus
import com.mineralvault.model.LocationType
import com.mineralvault.model.MediaAsset
import com.mineralvault.model.SpecimenItem
import com.mineralvault.model.SpecimenTemplate
import com.mineralvault.model.StorageLocation
import com.mineralvault.platform.CapturedPhotoResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class CameraLaunchMode {
    NEW_SPECIMEN,
    ATTACH_TO_EDITOR,
    ATTACH_TO_SELECTED
}

data class CatalogUiState(
    val templates: List<SpecimenTemplate> = emptyList(),
    val locations: List<StorageLocation> = emptyList(),
    val items: List<SpecimenItem> = emptyList(),
    val coverThumbsByItemId: Map<String, String> = emptyMap(),
    val selectedItemMedia: List<MediaAsset> = emptyList(),
    val filter: FilterQuery = FilterQuery(),
    val selectedItem: SpecimenItem? = null,
    val editingItem: SpecimenItem? = null,
    val pendingEditorPhotos: List<CapturedPhotoResult> = emptyList(),
    val pendingQrAliasToBind: String? = null,
    val isEditorOpen: Boolean = false,
    val isFilterSheetOpen: Boolean = false,
    val cameraMode: CameraLaunchMode? = null,
    val isQrScannerOpen: Boolean = false,
    val qrBannerMessage: String? = null,
    val unboundQrCodePrompt: String? = null,
    val language: AppLanguage = AppLanguage.EN
) {
    val activeTemplate: SpecimenTemplate?
        get() = templates.firstOrNull { it.id == filter.templateId } ?: templates.firstOrNull()

    fun locationName(locationId: String?): String? =
        locations.firstOrNull { it.id == locationId }?.name
}

class CatalogStore(
    private val repository: CatalogRepository
) {
    private val _state = MutableStateFlow(CatalogUiState())
    val state: StateFlow<CatalogUiState> = _state.asStateFlow()

    init {
        repository.seedDefaultsIfEmpty()
        refresh()
    }

    fun refresh() {
        val currentFilter = _state.value.filter
        val templates = repository.getAllTemplates()
        val locations = repository.getAllLocations()
        val items = repository.searchAndFilter(currentFilter)
        val thumbs = buildMap {
            for (item in items) {
                val media = repository.getMediaForItem(item.id)
                val cover = media.firstOrNull { it.id == item.coverMediaId } ?: media.firstOrNull()
                if (cover != null) put(item.id, cover.localThumb)
            }
        }
        val refreshedSelected = _state.value.selectedItem?.id?.let { id ->
            repository.getItemById(id)
        }
        val selectedMedia = refreshedSelected?.id?.let { repository.getMediaForItem(it) }.orEmpty()
        _state.update {
            it.copy(
                templates = templates,
                locations = locations,
                items = items,
                coverThumbsByItemId = thumbs,
                selectedItem = refreshedSelected,
                selectedItemMedia = selectedMedia
            )
        }
    }

    fun updateSearch(text: String) {
        _state.update { it.copy(filter = it.filter.copy(searchText = text)) }
        refresh()
    }

    fun toggleTextFacet(key: String, value: String) {
        _state.update { current ->
            val map = current.filter.textFacets.toMutableMap()
            val set = (map[key] ?: emptySet()).toMutableSet()
            if (!set.add(value)) set.remove(value)
            if (set.isEmpty()) map.remove(key) else map[key] = set
            current.copy(filter = current.filter.copy(textFacets = map))
        }
        refresh()
    }

    fun updateNumRange(key: String, min: Double?, max: Double?) {
        _state.update { current ->
            val map = current.filter.numRanges.toMutableMap()
            val range = NumRangeFilter(min, max)
            if (range.isActive) map[key] = range else map.remove(key)
            current.copy(filter = current.filter.copy(numRanges = map))
        }
        refresh()
    }

    fun clearFilters() {
        _state.update { it.copy(filter = FilterQuery(searchText = it.filter.searchText)) }
        refresh()
    }

    fun setFilterSheetOpen(open: Boolean) {
        _state.update { it.copy(isFilterSheetOpen = open) }
    }

    fun toggleLanguage() {
        _state.update {
            val next = if (it.language == AppLanguage.EN) AppLanguage.HE else AppLanguage.EN
            it.copy(language = next)
        }
    }

    fun setLanguage(language: AppLanguage) {
        _state.update { it.copy(language = language) }
    }

    fun selectItem(item: SpecimenItem?) {
        val media = item?.id?.let { repository.getMediaForItem(it) }.orEmpty()
        _state.update { it.copy(selectedItem = item, selectedItemMedia = media) }
    }

    // ==========================================
    // Camera Capture Flows
    // ==========================================

    fun openCamera(mode: CameraLaunchMode) {
        _state.update { it.copy(cameraMode = mode) }
    }

    fun closeCamera() {
        _state.update { it.copy(cameraMode = null) }
    }

    fun onPhotosCaptured(photos: List<CapturedPhotoResult>) {
        val mode = _state.value.cameraMode
        if (photos.isEmpty()) {
            closeCamera()
            return
        }
        applyCapturedPhotos(mode, photos)
    }

    fun onGalleryPhotosPicked(mode: CameraLaunchMode, photos: List<CapturedPhotoResult>) {
        if (photos.isEmpty()) return
        applyCapturedPhotos(mode, photos)
    }

    private fun applyCapturedPhotos(mode: CameraLaunchMode?, photos: List<CapturedPhotoResult>) {
        when (mode) {
            CameraLaunchMode.NEW_SPECIMEN -> {
                val tpl = _state.value.activeTemplate ?: return
                _state.update {
                    it.copy(
                        cameraMode = null,
                        editingItem = SpecimenItem(
                            id = "",
                            templateId = tpl.id,
                            templateVersion = tpl.version,
                            title = ""
                        ),
                        pendingEditorPhotos = photos,
                        isEditorOpen = true
                    )
                }
            }
            CameraLaunchMode.ATTACH_TO_EDITOR -> {
                _state.update {
                    it.copy(
                        cameraMode = null,
                        pendingEditorPhotos = it.pendingEditorPhotos + photos
                    )
                }
            }
            CameraLaunchMode.ATTACH_TO_SELECTED -> {
                val selected = _state.value.selectedItem
                if (selected != null) {
                    val baseOrder = repository.getMediaForItem(selected.id).size
                    photos.forEachIndexed { idx, shot ->
                        repository.addMediaAsset(
                            MediaAsset(
                                id = shot.id,
                                itemId = selected.id,
                                role = shot.role,
                                sortOrder = baseOrder + idx,
                                localOrig = shot.localOrig,
                                localThumb = shot.localThumb,
                                localPrev = shot.localPrev,
                                sha256 = shot.sha256
                            )
                        )
                    }
                }
                _state.update { it.copy(cameraMode = null) }
                refresh()
            }
            null -> closeCamera()
        }
    }

    // ==========================================
    // QR Scanner Flows
    // ==========================================

    fun openQrScanner() {
        _state.update { it.copy(isQrScannerOpen = true, qrBannerMessage = null) }
    }

    fun closeQrScanner() {
        _state.update { it.copy(isQrScannerOpen = false) }
    }

    fun dismissQrBanner() {
        _state.update { it.copy(qrBannerMessage = null) }
    }

    fun dismissUnboundQrPrompt() {
        _state.update { it.copy(unboundQrCodePrompt = null) }
    }

    fun onQrScanned(rawCode: String) {
        val resolution = repository.resolveQr(rawCode)
        when (resolution) {
            is QrResolution.FoundItem -> {
                val media = repository.getMediaForItem(resolution.item.id)
                _state.update {
                    it.copy(
                        isQrScannerOpen = false,
                        selectedItem = resolution.item,
                        selectedItemMedia = media,
                        qrBannerMessage = null
                    )
                }
            }
            is QrResolution.FoundLocation -> {
                _state.update {
                    it.copy(
                        isQrScannerOpen = false,
                        selectedItem = null,
                        filter = it.filter.copy(locationId = resolution.location.id),
                        qrBannerMessage = "Filtered to storage: ${resolution.location.name}"
                    )
                }
                refresh()
            }
            is QrResolution.UnboundExternal -> {
                _state.update {
                    it.copy(
                        isQrScannerOpen = false,
                        unboundQrCodePrompt = resolution.rawCode
                    )
                }
            }
            is QrResolution.NotFound -> {
                _state.update {
                    it.copy(
                        isQrScannerOpen = false,
                        qrBannerMessage = "QR code not found in local catalog: $rawCode"
                    )
                }
            }
        }
    }

    fun createSpecimenForExternalQr(rawCode: String) {
        val tpl = _state.value.activeTemplate ?: return
        _state.update {
            it.copy(
                unboundQrCodePrompt = null,
                pendingQrAliasToBind = rawCode,
                editingItem = SpecimenItem(
                    id = "",
                    templateId = tpl.id,
                    templateVersion = tpl.version,
                    title = ""
                ),
                pendingEditorPhotos = emptyList(),
                isEditorOpen = true
            )
        }
    }

    // ==========================================
    // Specimen Editor
    // ==========================================

    fun openNewSpecimenEditor() {
        val tpl = _state.value.activeTemplate ?: return
        _state.update {
            it.copy(
                editingItem = SpecimenItem(
                    id = "",
                    templateId = tpl.id,
                    templateVersion = tpl.version,
                    title = ""
                ),
                pendingEditorPhotos = emptyList(),
                pendingQrAliasToBind = null,
                isEditorOpen = true
            )
        }
    }

    fun openEditSpecimen(item: SpecimenItem) {
        _state.update {
            it.copy(
                editingItem = item,
                pendingEditorPhotos = emptyList(),
                pendingQrAliasToBind = null,
                isEditorOpen = true
            )
        }
    }

    fun closeEditor() {
        _state.update {
            it.copy(
                editingItem = null,
                pendingEditorPhotos = emptyList(),
                pendingQrAliasToBind = null,
                isEditorOpen = false
            )
        }
    }

    fun saveSpecimen(
        existingId: String,
        templateId: String,
        title: String,
        catalogCode: String?,
        notes: String,
        locationId: String?,
        status: ItemStatus,
        attributes: Map<String, AttributeValue>
    ) {
        if (title.isBlank()) return
        val pendingPhotos = _state.value.pendingEditorPhotos
        val pendingAlias = _state.value.pendingQrAliasToBind
        val saved = repository.upsertItem(
            SpecimenItem(
                id = existingId,
                templateId = templateId,
                catalogCode = catalogCode,
                title = title,
                notes = notes,
                locationId = locationId,
                status = status,
                attributes = attributes
            )
        )
        if (pendingPhotos.isNotEmpty()) {
            val baseOrder = repository.getMediaForItem(saved.id).size
            pendingPhotos.forEachIndexed { idx, shot ->
                repository.addMediaAsset(
                    MediaAsset(
                        id = shot.id,
                        itemId = saved.id,
                        role = shot.role,
                        sortOrder = baseOrder + idx,
                        localOrig = shot.localOrig,
                        localThumb = shot.localThumb,
                        localPrev = shot.localPrev,
                        sha256 = shot.sha256
                    )
                )
            }
        }
        if (!pendingAlias.isNullOrBlank()) {
            repository.bindQrAlias(pendingAlias, "ITEM", saved.id)
        }
        _state.update {
            it.copy(
                editingItem = null,
                pendingEditorPhotos = emptyList(),
                pendingQrAliasToBind = null,
                isEditorOpen = false,
                selectedItem = saved
            )
        }
        refresh()
    }

    fun deleteSpecimen(itemId: String) {
        repository.softDeleteItem(itemId)
        _state.update {
            it.copy(
                selectedItem = if (it.selectedItem?.id == itemId) null else it.selectedItem
            )
        }
        refresh()
    }

    fun addLocation(name: String, type: LocationType, parentId: String? = null) {
        if (name.isBlank()) return
        repository.upsertLocation(name = name, type = type, parentId = parentId)
        refresh()
    }
}
