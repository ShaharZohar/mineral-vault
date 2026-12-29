package com.mineralvault.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mineralvault.i18n.LocalAppStrings
import com.mineralvault.model.AttributeDef
import com.mineralvault.model.AttributeValue
import com.mineralvault.model.ItemStatus
import com.mineralvault.model.SpecimenItem
import com.mineralvault.model.SpecimenTemplate
import com.mineralvault.model.StorageLocation
import com.mineralvault.platform.CapturedPhotoResult
import com.mineralvault.platform.LocalPhotoImage
import com.mineralvault.state.CatalogUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterSheetContent(
    template: SpecimenTemplate,
    state: CatalogUiState,
    onToggleTextFacet: (String, String) -> Unit,
    onUpdateNumRange: (String, Double?, Double?) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.filters,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (state.filter.activeFacetCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = strings.activeFiltersCount(state.filter.activeFacetCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            TextButton(
                onClick = onClear,
                enabled = state.filter.activeFacetCount > 0
            ) {
                Text(strings.reset)
            }
        }

        template.attributes.filter { it.filterable }.forEach { def ->
            val attrLabel = strings.attributeLabel(def.key, def.label)
            when (def) {
                is AttributeDef.EnumSingle -> {
                    FilterFacetChipGroup(
                        label = attrLabel,
                        options = def.options,
                        selected = state.filter.textFacets[def.key].orEmpty(),
                        onToggle = { onToggleTextFacet(def.key, it) }
                    )
                }
                is AttributeDef.EnumMulti -> {
                    FilterFacetChipGroup(
                        label = attrLabel,
                        options = def.options,
                        selected = state.filter.textFacets[def.key].orEmpty(),
                        onToggle = { onToggleTextFacet(def.key, it) }
                    )
                }
                is AttributeDef.Number -> {
                    val current = state.filter.numRanges[def.key]
                    val minBound = def.min
                    val maxBound = def.max
                    if (minBound != null && maxBound != null && maxBound > minBound) {
                        // Bounded numeric attribute (e.g., Mohs Hardness 1.0..10.0) -> clean RangeSlider
                        val low = (current?.min ?: minBound).toFloat().coerceIn(minBound.toFloat(), maxBound.toFloat())
                        val high = (current?.max ?: maxBound).toFloat().coerceIn(low, maxBound.toFloat())
                        var sliderRange by remember(def.key, current?.min, current?.max) {
                            mutableStateOf(low..high)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = attrLabel,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                val unitSuffix = def.unit?.let { " $it" }.orEmpty()
                                val loFmt = ((sliderRange.start * 2f).roundToInt() / 2.0)
                                val hiFmt = ((sliderRange.endInclusive * 2f).roundToInt() / 2.0)
                                Text(
                                    text = "$loFmt – $hiFmt$unitSuffix",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            RangeSlider(
                                value = sliderRange,
                                onValueChange = { sliderRange = it },
                                valueRange = minBound.toFloat()..maxBound.toFloat(),
                                steps = ((maxBound - minBound) * 2).toInt().coerceAtLeast(1) - 1,
                                onValueChangeFinished = {
                                    val snappedLo = (sliderRange.start * 2f).roundToInt() / 2.0
                                    val snappedHi = (sliderRange.endInclusive * 2f).roundToInt() / 2.0
                                    val effectiveLo = if (snappedLo <= minBound) null else snappedLo
                                    val effectiveHi = if (snappedHi >= maxBound) null else snappedHi
                                    onUpdateNumRange(def.key, effectiveLo, effectiveHi)
                                }
                            )
                        }
                    } else {
                        var minText by remember(def.key, current?.min) {
                            mutableStateOf(current?.min?.toString().orEmpty())
                        }
                        var maxText by remember(def.key, current?.max) {
                            mutableStateOf(current?.max?.toString().orEmpty())
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = attrLabel + (def.unit?.let { " ($it)" }.orEmpty()),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = minText,
                                    onValueChange = {
                                        minText = it
                                        onUpdateNumRange(def.key, it.toDoubleOrNull(), maxText.toDoubleOrNull())
                                    },
                                    label = { Text(strings.min) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = maxText,
                                    onValueChange = {
                                        maxText = it
                                        onUpdateNumRange(def.key, minText.toDoubleOrNull(), it.toDoubleOrNull())
                                    },
                                    label = { Text(strings.max) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true
                                )
                            }
                        }
                    }
                }
                else -> Unit
            }
        }

        Button(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = strings.showSpecimensCount(state.items.size),
                style = MaterialTheme.typography.titleSmall
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterFacetChipGroup(
    label: String,
    options: List<String>,
    selected: Set<String>,
    onToggle: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { opt ->
                val isSelected = opt in selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggle(opt) },
                    label = { Text(opt, style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        selectedBorderColor = Color.Transparent
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpecimenEditorContent(
    initial: SpecimenItem,
    template: SpecimenTemplate,
    locations: List<StorageLocation>,
    pendingPhotos: List<CapturedPhotoResult>,
    pendingQrAlias: String?,
    onTakePhoto: () -> Unit,
    onPickFromGallery: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String?, String, String?, ItemStatus, Map<String, AttributeValue>) -> Unit
) {
    val strings = LocalAppStrings.current
    var title by remember(initial.id) { mutableStateOf(initial.title) }
    var catalogCode by remember(initial.id) { mutableStateOf(initial.catalogCode.orEmpty()) }
    var notes by remember(initial.id) { mutableStateOf(initial.notes) }
    var selectedLocationId by remember(initial.id) { mutableStateOf(initial.locationId) }
    val attrs = remember(initial.id) {
        mutableStateMapOf<String, AttributeValue>().apply { putAll(initial.attributes) }
    }

    val fieldShape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = if (initial.id.isBlank()) strings.newSpecimen else strings.editSpecimen,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        if (!pendingQrAlias.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.QrCode2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.linkingQrSticker(pendingQrAlias),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Photos Section (Camera + Gallery)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = onTakePhoto,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Default.PhotoCamera,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (pendingPhotos.isEmpty()) strings.addPhotosWithCamera
                        else strings.addMorePhotos(pendingPhotos.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Surface(
                onClick = onPickFromGallery,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.addFromGallery,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (pendingPhotos.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(pendingPhotos, key = { it.id }) { shot ->
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(10.dp))
                    ) {
                        LocalPhotoImage(
                            path = shot.localThumb,
                            contentDescription = strings.mediaRoleLabel(shot.role),
                            modifier = Modifier.size(68.dp)
                        )
                        Text(
                            text = strings.mediaRoleLabel(shot.role),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.6f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }

        // Identity Section
        Text(
            text = strings.specimenIdentity,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(strings.titleRequired) },
            placeholder = { Text(strings.titlePlaceholder) },
            modifier = Modifier.fillMaxWidth(),
            shape = fieldShape,
            singleLine = true
        )

        OutlinedTextField(
            value = catalogCode,
            onValueChange = { catalogCode = it },
            label = { Text(strings.catalogCode) },
            placeholder = { Text(strings.catalogCodePlaceholder) },
            modifier = Modifier.fillMaxWidth(),
            shape = fieldShape,
            singleLine = true
        )

        // Storage Location Selector
        if (locations.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.Inventory2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = strings.storageLocation,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    locations.forEach { loc ->
                        val isSelected = selectedLocationId == loc.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedLocationId = if (isSelected) null else loc.id
                            },
                            label = { Text(loc.name, style = MaterialTheme.typography.labelMedium) },
                            shape = RoundedCornerShape(10.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = Color.Transparent
                            )
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Text(
            text = strings.mineralogyAndProperties,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        template.attributes.forEach { def ->
            val attrLabel = strings.attributeLabel(def.key, def.label)
            when (def) {
                is AttributeDef.Text -> {
                    val current = (attrs[def.key] as? AttributeValue.TextVal)?.value.orEmpty()
                    OutlinedTextField(
                        value = current,
                        onValueChange = { attrs[def.key] = AttributeValue.TextVal(it) },
                        label = { Text(attrLabel) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = fieldShape,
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
                        label = { Text(attrLabel + (def.unit?.let { " ($it)" }.orEmpty())) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = fieldShape,
                        singleLine = true
                    )
                }
                is AttributeDef.EnumSingle -> {
                    val current = (attrs[def.key] as? AttributeValue.TextVal)?.value
                    FilterFacetChipGroup(
                        label = attrLabel,
                        options = def.options,
                        selected = setOfNotNull(current),
                        onToggle = { option ->
                            if (current == option) attrs.remove(def.key)
                            else attrs[def.key] = AttributeValue.TextVal(option)
                        }
                    )
                }
                is AttributeDef.EnumMulti -> {
                    val selected = (attrs[def.key] as? AttributeValue.MultiVal)?.values?.toSet().orEmpty()
                    FilterFacetChipGroup(
                        label = attrLabel,
                        options = def.options,
                        selected = selected,
                        onToggle = { option ->
                            val next = selected.toMutableSet()
                            if (!next.add(option)) next.remove(option)
                            if (next.isEmpty()) attrs.remove(def.key)
                            else attrs[def.key] = AttributeValue.MultiVal(next.toList())
                        }
                    )
                }
                is AttributeDef.Bool -> {
                    val checked = (attrs[def.key] as? AttributeValue.BoolVal)?.value ?: false
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(attrLabel, style = MaterialTheme.typography.bodyLarge)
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
                    Text("$attrLabel (${def.unit})", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = l,
                            onValueChange = {
                                l = it
                                attrs[def.key] = AttributeValue.DimVal(it.toDoubleOrNull(), w.toDoubleOrNull(), h.toDoubleOrNull())
                            },
                            label = { Text(strings.dimLength) },
                            modifier = Modifier.weight(1f),
                            shape = fieldShape,
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = w,
                            onValueChange = {
                                w = it
                                attrs[def.key] = AttributeValue.DimVal(l.toDoubleOrNull(), it.toDoubleOrNull(), h.toDoubleOrNull())
                            },
                            label = { Text(strings.dimWidth) },
                            modifier = Modifier.weight(1f),
                            shape = fieldShape,
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = h,
                            onValueChange = {
                                h = it
                                attrs[def.key] = AttributeValue.DimVal(l.toDoubleOrNull(), w.toDoubleOrNull(), it.toDoubleOrNull())
                            },
                            label = { Text(strings.dimHeight) },
                            modifier = Modifier.weight(1f),
                            shape = fieldShape,
                            singleLine = true
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(strings.notes) },
            modifier = Modifier.fillMaxWidth(),
            shape = fieldShape,
            minLines = 3
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(strings.cancel)
            }
            Button(
                onClick = {
                    val missingRequired = template.attributes.any { it.required && it.key !in attrs }
                    val status = if (missingRequired) ItemStatus.NEEDS_DETAILS else ItemStatus.COMPLETE
                    onSave(title, catalogCode.ifBlank { null }, notes, selectedLocationId, status, attrs.toMap())
                },
                enabled = title.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(strings.saveSpecimen)
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
