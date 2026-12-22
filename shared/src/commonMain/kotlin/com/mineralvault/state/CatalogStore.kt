package com.mineralvault.state

import com.mineralvault.data.CatalogRepository
import com.mineralvault.data.FilterQuery
import com.mineralvault.data.NumRangeFilter
import com.mineralvault.model.AttributeValue
import com.mineralvault.model.ItemStatus
import com.mineralvault.model.LocationType
import com.mineralvault.model.SpecimenItem
import com.mineralvault.model.SpecimenTemplate
import com.mineralvault.model.StorageLocation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CatalogUiState(
    val templates: List<SpecimenTemplate> = emptyList(),
    val locations: List<StorageLocation> = emptyList(),
    val items: List<SpecimenItem> = emptyList(),
    val filter: FilterQuery = FilterQuery(),
    val selectedItem: SpecimenItem? = null,
    val editingItem: SpecimenItem? = null,
    val isEditorOpen: Boolean = false,
    val isFilterSheetOpen: Boolean = false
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
        val refreshedSelected = _state.value.selectedItem?.id?.let { id ->
            repository.getItemById(id)
        }
        _state.update {
            it.copy(
                templates = templates,
                locations = locations,
                items = items,
                selectedItem = refreshedSelected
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

    fun setLocationFilter(locationId: String?) {
        _state.update { it.copy(filter = it.filter.copy(locationId = locationId)) }
        refresh()
    }

    fun clearFilters() {
        _state.update { it.copy(filter = FilterQuery(searchText = it.filter.searchText)) }
        refresh()
    }

    fun setFilterSheetOpen(open: Boolean) {
        _state.update { it.copy(isFilterSheetOpen = open) }
    }

    fun selectItem(item: SpecimenItem?) {
        _state.update { it.copy(selectedItem = item) }
    }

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
                isEditorOpen = true
            )
        }
    }

    fun openEditSpecimen(item: SpecimenItem) {
        _state.update { it.copy(editingItem = item, isEditorOpen = true) }
    }

    fun closeEditor() {
        _state.update { it.copy(editingItem = null, isEditorOpen = false) }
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
        _state.update {
            it.copy(
                editingItem = null,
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
