package com.mineralvault.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface AttributeDef {
    val key: String
    val label: String
    val filterable: Boolean
    val searchable: Boolean
    val required: Boolean

    @Serializable
    @SerialName("text")
    data class Text(
        override val key: String,
        override val label: String,
        override val filterable: Boolean = false,
        override val searchable: Boolean = true,
        override val required: Boolean = false
    ) : AttributeDef

    @Serializable
    @SerialName("number")
    data class Number(
        override val key: String,
        override val label: String,
        val min: Double? = null,
        val max: Double? = null,
        val unit: String? = null,
        override val filterable: Boolean = true,
        override val searchable: Boolean = false,
        override val required: Boolean = false
    ) : AttributeDef

    @Serializable
    @SerialName("enum_single")
    data class EnumSingle(
        override val key: String,
        override val label: String,
        val options: List<String>,
        override val filterable: Boolean = true,
        override val searchable: Boolean = true,
        override val required: Boolean = false
    ) : AttributeDef

    @Serializable
    @SerialName("enum_multi")
    data class EnumMulti(
        override val key: String,
        override val label: String,
        val options: List<String>,
        override val filterable: Boolean = true,
        override val searchable: Boolean = true,
        override val required: Boolean = false
    ) : AttributeDef

    @Serializable
    @SerialName("bool")
    data class Bool(
        override val key: String,
        override val label: String,
        override val filterable: Boolean = true,
        override val searchable: Boolean = false,
        override val required: Boolean = false
    ) : AttributeDef

    @Serializable
    @SerialName("dimensions")
    data class Dimensions(
        override val key: String,
        override val label: String,
        val unit: String = "mm",
        override val filterable: Boolean = false,
        override val searchable: Boolean = false,
        override val required: Boolean = false
    ) : AttributeDef
}

@Serializable
sealed interface AttributeValue {
    @Serializable
    @SerialName("text")
    data class TextVal(val value: String) : AttributeValue

    @Serializable
    @SerialName("number")
    data class NumVal(val value: Double) : AttributeValue

    @Serializable
    @SerialName("multi")
    data class MultiVal(val values: List<String>) : AttributeValue

    @Serializable
    @SerialName("bool")
    data class BoolVal(val value: Boolean) : AttributeValue

    @Serializable
    @SerialName("dimensions")
    data class DimVal(
        val length: Double? = null,
        val width: Double? = null,
        val height: Double? = null
    ) : AttributeValue {
        fun maxDimension(): Double? = listOfNotNull(length, width, height).maxOrNull()
        fun formatDisplay(unit: String = "mm"): String {
            val parts = listOfNotNull(
                length?.let { trimZero(it) },
                width?.let { trimZero(it) },
                height?.let { trimZero(it) }
            )
            return if (parts.isEmpty()) "" else "${parts.joinToString(" × ")} $unit"
        }

        private fun trimZero(v: Double): String =
            if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
    }
}

@Serializable
data class SpecimenTemplate(
    val id: String,
    val name: String,
    val version: Int = 1,
    val attributes: List<AttributeDef>,
    val updatedAt: Long = 0L
)

enum class LocationType(val displayName: String) {
    CABINET("Cabinet"),
    DRAWER("Drawer"),
    FLAT("Flat"),
    BOX("Box")
}

data class StorageLocation(
    val id: String,
    val parentId: String? = null,
    val name: String,
    val type: LocationType,
    val path: String,
    val updatedAt: Long = 0L
)

enum class ItemStatus(val displayName: String) {
    COMPLETE("Complete"),
    NEEDS_DETAILS("Needs Details")
}

data class SpecimenItem(
    val id: String,
    val templateId: String,
    val templateVersion: Int = 1,
    val catalogCode: String? = null,
    val title: String,
    val notes: String = "",
    val locationId: String? = null,
    val coverMediaId: String? = null,
    val status: ItemStatus = ItemStatus.COMPLETE,
    val attributes: Map<String, AttributeValue> = emptyMap(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

enum class MediaRole(val displayName: String) {
    DAYLIGHT("Daylight"),
    UV_LW("UV-LW"),
    UV_SW("UV-SW"),
    MACRO("Macro"),
    LABEL("Label")
}

data class MediaAsset(
    val id: String,
    val itemId: String,
    val role: MediaRole = MediaRole.DAYLIGHT,
    val sortOrder: Int = 0,
    val localOrig: String,
    val localThumb: String,
    val localPrev: String,
    val sha256: String,
    val createdAt: Long = 0L
)

data class FacetRow(
    val itemId: String,
    val attrKey: String,
    val valText: String? = null,
    val valNum: Double? = null,
    val valBool: Boolean? = null
)

data class ExtractedIndex(
    val facets: List<FacetRow>,
    val searchableText: String
)

sealed interface QrTarget {
    data class Item(val id: String) : QrTarget
    data class Location(val id: String) : QrTarget
    data class External(val rawCode: String) : QrTarget
}

object QrPayload {
    const val ITEM_PREFIX = "mv:i:"
    const val LOCATION_PREFIX = "mv:l:"

    fun encodeItem(id: String): String = "$ITEM_PREFIX$id"

    fun encodeLocation(id: String): String = "$LOCATION_PREFIX$id"

    fun parse(raw: String): QrTarget? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return when {
            trimmed.startsWith(ITEM_PREFIX) -> {
                val id = trimmed.removePrefix(ITEM_PREFIX).trim()
                if (id.isEmpty()) null else QrTarget.Item(id)
            }
            trimmed.startsWith(LOCATION_PREFIX) -> {
                val id = trimmed.removePrefix(LOCATION_PREFIX).trim()
                if (id.isEmpty()) null else QrTarget.Location(id)
            }
            else -> QrTarget.External(trimmed)
        }
    }
}

object DefaultTemplates {
    const val MINERAL_TEMPLATE_ID = "tpl-mineral-v1"

    fun mineralSpecimenTemplate(nowMillis: Long = 0L): SpecimenTemplate = SpecimenTemplate(
        id = MINERAL_TEMPLATE_ID,
        name = "Mineral & Crystal Specimen",
        version = 1,
        updatedAt = nowMillis,
        attributes = listOf(
            AttributeDef.Text(
                key = "species",
                label = "Mineral Species",
                filterable = true,
                searchable = true,
                required = true
            ),
            AttributeDef.Text(
                key = "locality",
                label = "Locality",
                filterable = true,
                searchable = true
            ),
            AttributeDef.EnumSingle(
                key = "crystal_system",
                label = "Crystal System",
                options = listOf(
                    "Cubic",
                    "Hexagonal",
                    "Trigonal",
                    "Tetragonal",
                    "Orthorhombic",
                    "Monoclinic",
                    "Triclinic",
                    "Amorphous"
                ),
                filterable = true,
                searchable = true
            ),
            AttributeDef.Number(
                key = "mohs",
                label = "Mohs Hardness",
                min = 1.0,
                max = 10.0,
                unit = "Mohs",
                filterable = true,
                searchable = false
            ),
            AttributeDef.EnumSingle(
                key = "luster",
                label = "Luster",
                options = listOf(
                    "Vitreous",
                    "Adamantine",
                    "Metallic",
                    "Submetallic",
                    "Pearly",
                    "Silky",
                    "Resinous",
                    "Waxy",
                    "Earthy"
                ),
                filterable = true,
                searchable = true
            ),
            AttributeDef.EnumMulti(
                key = "uv_response",
                label = "UV Fluorescence",
                options = listOf(
                    "None",
                    "LW Blue",
                    "LW Green",
                    "LW Red",
                    "LW Yellow",
                    "SW Green",
                    "SW Red",
                    "Phosphorescent"
                ),
                filterable = true,
                searchable = true
            ),
            AttributeDef.Dimensions(
                key = "dimensions_mm",
                label = "Dimensions",
                unit = "mm",
                filterable = true,
                searchable = false
            ),
            AttributeDef.Number(
                key = "weight_g",
                label = "Weight",
                min = 0.0,
                max = null,
                unit = "g",
                filterable = true,
                searchable = false
            ),
            AttributeDef.Text(
                key = "provenance",
                label = "Provenance / Dealer",
                filterable = false,
                searchable = true
            ),
            AttributeDef.Number(
                key = "acquisition_cost",
                label = "Acquisition Cost",
                min = 0.0,
                max = null,
                unit = "USD",
                filterable = true,
                searchable = false
            )
        )
    )
}

object FacetExtractor {
    fun extract(
        template: SpecimenTemplate,
        itemId: String,
        attributes: Map<String, AttributeValue>
    ): ExtractedIndex {
        val facets = mutableListOf<FacetRow>()
        val searchableTokens = mutableListOf<String>()

        for (def in template.attributes) {
            val value = attributes[def.key] ?: continue
            when (def) {
                is AttributeDef.Text -> {
                    val v = (value as? AttributeValue.TextVal)?.value?.trim().orEmpty()
                    if (v.isNotEmpty()) {
                        if (def.filterable) facets.add(FacetRow(itemId, def.key, valText = v))
                        if (def.searchable) searchableTokens.add(v)
                    }
                }
                is AttributeDef.Number -> {
                    val v = (value as? AttributeValue.NumVal)?.value
                    if (v != null && v.isFinite()) {
                        if (def.filterable) facets.add(FacetRow(itemId, def.key, valNum = v))
                        if (def.searchable) searchableTokens.add(v.toString())
                    }
                }
                is AttributeDef.EnumSingle -> {
                    val v = (value as? AttributeValue.TextVal)?.value?.trim().orEmpty()
                    if (v.isNotEmpty()) {
                        if (def.filterable) facets.add(FacetRow(itemId, def.key, valText = v))
                        if (def.searchable) searchableTokens.add(v)
                    }
                }
                is AttributeDef.EnumMulti -> {
                    val values = (value as? AttributeValue.MultiVal)?.values
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        ?.distinct()
                        .orEmpty()
                    for (v in values) {
                        if (def.filterable) facets.add(FacetRow(itemId, def.key, valText = v))
                        if (def.searchable) searchableTokens.add(v)
                    }
                }
                is AttributeDef.Bool -> {
                    val v = (value as? AttributeValue.BoolVal)?.value
                    if (v != null) {
                        if (def.filterable) facets.add(FacetRow(itemId, def.key, valBool = v))
                    }
                }
                is AttributeDef.Dimensions -> {
                    val dim = value as? AttributeValue.DimVal
                    if (dim != null) {
                        val maxDim = dim.maxDimension()
                        if (def.filterable && maxDim != null && maxDim.isFinite()) {
                            facets.add(FacetRow(itemId, def.key, valNum = maxDim))
                        }
                        if (def.searchable) {
                            val formatted = dim.formatDisplay(def.unit)
                            if (formatted.isNotEmpty()) searchableTokens.add(formatted)
                        }
                    }
                }
            }
        }

        return ExtractedIndex(
            facets = facets,
            searchableText = searchableTokens.joinToString(" ")
        )
    }
}
