package com.mineralvault.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mineralvault.i18n.LocalAppLanguage
import com.mineralvault.i18n.LocalAppStrings
import com.mineralvault.model.AttributeValue
import com.mineralvault.model.SpecimenItem
import com.mineralvault.state.CatalogUiState

private enum class QuickFilter {
    ALL,
    FLUORESCENT,
    WITH_PHOTOS
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CatalogListScreen(
    state: CatalogUiState,
    onSearchChange: (String) -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenFilter: () -> Unit,
    onClearFilters: () -> Unit,
    onDismissBanner: () -> Unit,
    onSelectItem: (SpecimenItem) -> Unit,
    onQuickCamera: () -> Unit,
    onAddSpecimen: () -> Unit,
    onToggleLanguage: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    var isGridView by rememberSaveable { mutableStateOf(false) }
    var quickFilter by rememberSaveable { mutableStateOf(QuickFilter.ALL) }

    val displayedItems = remember(state.items, state.coverThumbsByItemId, quickFilter) {
        when (quickFilter) {
            QuickFilter.ALL -> state.items
            QuickFilter.FLUORESCENT -> state.items.filter { item ->
                val uv = (item.attributes["uv_response"] as? AttributeValue.MultiVal)?.values.orEmpty()
                uv.any { it.isNotBlank() && !it.equals("None", ignoreCase = true) }
            }
            QuickFilter.WITH_PHOTOS -> state.items.filter { item ->
                state.coverThumbsByItemId[item.id] != null
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Column {
                        Text(
                            text = strings.appName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.specimenCount(displayedItems.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Surface(
                        onClick = onToggleLanguage,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = language.toggleLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(onClick = { isGridView = !isGridView }) {
                        Icon(
                            imageVector = if (isGridView) Icons.Default.ViewAgenda else Icons.Default.GridView,
                            contentDescription = if (isGridView) strings.switchToListView else strings.switchToGridView
                        )
                    }
                    IconButton(onClick = onOpenQrScanner) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanQrCode)
                    }
                    IconButton(onClick = onOpenFilter) {
                        BadgedBox(
                            badge = {
                                if (state.filter.activeFacetCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text(state.filter.activeFacetCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.FilterList, contentDescription = strings.filterSpecimens)
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = onAddSpecimen,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = strings.addSpecimenManually)
                }
                ExtendedFloatingActionButton(
                    onClick = onQuickCamera,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    icon = { Icon(Icons.Default.PhotoCamera, contentDescription = null) },
                    text = { Text(strings.capture, fontWeight = FontWeight.SemiBold) }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (state.qrBannerMessage != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.qrBannerMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissBanner) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = strings.dismiss,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Sleek Pill Search Field
            OutlinedTextField(
                value = state.filter.searchText,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                placeholder = {
                    Text(
                        text = strings.searchPlaceholder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (state.filter.searchText.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                Icons.Default.Clear,
                                contentDescription = strings.clearSearch,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent
                )
            )

            // Quick Filter Pills + Active Multi-Facet Chips
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(QuickFilter.entries) { option ->
                    val selected = quickFilter == option
                    val optionLabel = when (option) {
                        QuickFilter.ALL -> strings.quickFilterAll
                        QuickFilter.FLUORESCENT -> strings.quickFilterFluorescent
                        QuickFilter.WITH_PHOTOS -> strings.quickFilterWithPhotos
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { quickFilter = option },
                        label = {
                            Text(
                                text = optionLabel,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = when (option) {
                            QuickFilter.FLUORESCENT -> {
                                {
                                    Icon(
                                        Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            QuickFilter.WITH_PHOTOS -> {
                                {
                                    Icon(
                                        Icons.Default.PhotoLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            QuickFilter.ALL -> null
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = Color.Transparent
                        )
                    )
                }

                if (state.filter.activeFacetCount > 0) {
                    state.filter.textFacets.forEach { (key, values) ->
                        values.forEach { value ->
                            item(key = "facet-$key-$value") {
                                FilterChip(
                                    selected = true,
                                    onClick = onOpenFilter,
                                    label = { Text(value, style = MaterialTheme.typography.labelMedium) },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    border = null
                                )
                            }
                        }
                    }
                    state.filter.numRanges.forEach { (key, range) ->
                        item(key = "range-$key") {
                            FilterChip(
                                selected = true,
                                onClick = onOpenFilter,
                                label = {
                                    Text(
                                        "$key: ${range.min ?: "–"}..${range.max ?: "–"}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                shape = RoundedCornerShape(20.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                border = null
                            )
                        }
                    }
                    item(key = "clear-facets") {
                        TextButton(onClick = onClearFilters) {
                            Text(strings.reset, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Specimen List or Grid
            if (displayedItems.isEmpty()) {
                CatalogEmptyState(
                    hasActiveQuery = state.filter.searchText.isNotBlank() ||
                        state.filter.activeFacetCount > 0 ||
                        quickFilter != QuickFilter.ALL,
                    onReset = {
                        quickFilter = QuickFilter.ALL
                        onSearchChange("")
                        onClearFilters()
                    }
                )
            } else if (isGridView) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 144.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(displayedItems, key = { it.id }) { item ->
                        SpecimenGridCard(
                            item = item,
                            thumbPath = state.coverThumbsByItemId[item.id],
                            locationName = state.locationName(item.locationId),
                            onClick = { onSelectItem(item) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 144.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(displayedItems, key = { it.id }) { item ->
                        SpecimenListCard(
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

@Composable
private fun SpecimenListCard(
    item: SpecimenItem,
    thumbPath: String?,
    locationName: String?,
    onClick: () -> Unit
) {
    val locality = (item.attributes["locality"] as? AttributeValue.TextVal)?.value
    val mohs = (item.attributes["mohs"] as? AttributeValue.NumVal)?.value
    val system = (item.attributes["crystal_system"] as? AttributeValue.TextVal)?.value
    val uv = (item.attributes["uv_response"] as? AttributeValue.MultiVal)?.values
        .orEmpty()
        .filter { it.isNotBlank() && !it.equals("None", ignoreCase = true) }

    CleanCardSurface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpecimenThumbnail(
                thumbPath = thumbPath,
                title = item.title,
                crystalSystem = system,
                modifier = Modifier.size(80.dp),
                cornerRadius = 12.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!item.catalogCode.isNullOrBlank()) {
                        Spacer(Modifier.width(8.dp))
                        CatalogCodeBadge(code = item.catalogCode)
                    }
                }

                if (!locality.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = locality,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Compact single-row metadata pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!system.isNullOrBlank()) {
                        MetaPill(text = system)
                    }
                    if (mohs != null) {
                        MetaPill(text = "${LocalAppStrings.current.mohsPrefix} $mohs")
                    }
                    uv.firstOrNull()?.let { firstUv ->
                        UvFluorescencePill(tag = firstUv)
                    }
                }

                if (!locationName.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = locationName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecimenGridCard(
    item: SpecimenItem,
    thumbPath: String?,
    locationName: String?,
    onClick: () -> Unit
) {
    val locality = (item.attributes["locality"] as? AttributeValue.TextVal)?.value
    val mohs = (item.attributes["mohs"] as? AttributeValue.NumVal)?.value
    val system = (item.attributes["crystal_system"] as? AttributeValue.TextVal)?.value
    val uv = (item.attributes["uv_response"] as? AttributeValue.MultiVal)?.values
        .orEmpty()
        .filter { it.isNotBlank() && !it.equals("None", ignoreCase = true) }

    CleanCardSurface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .padding(6.dp)
            ) {
                SpecimenThumbnail(
                    thumbPath = thumbPath,
                    title = item.title,
                    crystalSystem = system,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 11.dp,
                    iconSize = 34.dp
                )
                if (!item.catalogCode.isNullOrBlank()) {
                    CatalogCodeBadge(
                        code = item.catalogCode,
                        containerColor = Color.Black.copy(alpha = 0.65f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    )
                }
                if (uv.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = LocalAppStrings.current.fluorescent,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(13.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!locality.isNullOrBlank()) {
                    Text(
                        text = locality,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val metaLine = listOfNotNull(
                    system,
                    mohs?.let { "${LocalAppStrings.current.mohsPrefix} $it" }
                ).joinToString(" • ")
                if (metaLine.isNotBlank()) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (!locationName.isNullOrBlank()) {
                    Text(
                        text = locationName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogEmptyState(
    hasActiveQuery: Boolean,
    onReset: () -> Unit
) {
    val strings = LocalAppStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Diamond,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Text(
                text = if (hasActiveQuery) strings.noMatchingSpecimens else strings.vaultEmpty,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasActiveQuery) {
                    strings.emptyQueryHint
                } else {
                    strings.emptyVaultHint
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (hasActiveQuery) {
                TextButton(onClick = onReset) {
                    Text(strings.clearFilters)
                }
            }
        }
    }
}
