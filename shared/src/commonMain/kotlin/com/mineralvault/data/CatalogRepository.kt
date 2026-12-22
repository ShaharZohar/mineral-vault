package com.mineralvault.data

import com.mineralvault.db.MineralVaultDb
import com.mineralvault.model.AttributeDef
import com.mineralvault.model.AttributeValue
import com.mineralvault.model.DefaultTemplates
import com.mineralvault.model.FacetExtractor
import com.mineralvault.model.ItemStatus
import com.mineralvault.model.LocationType
import com.mineralvault.model.MediaAsset
import com.mineralvault.model.MediaRole
import com.mineralvault.model.QrPayload
import com.mineralvault.model.QrTarget
import com.mineralvault.model.SpecimenItem
import com.mineralvault.model.SpecimenTemplate
import com.mineralvault.model.StorageLocation
import kotlinx.datetime.Clock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.random.Random

data class NumRangeFilter(
    val min: Double? = null,
    val max: Double? = null
) {
    val isActive: Boolean get() = min != null || max != null
}

data class FilterQuery(
    val searchText: String = "",
    val templateId: String? = null,
    val locationId: String? = null,
    val includeChildLocations: Boolean = true,
    val status: ItemStatus? = null,
    val textFacets: Map<String, Set<String>> = emptyMap(),
    val numRanges: Map<String, NumRangeFilter> = emptyMap(),
    val boolFacets: Map<String, Boolean> = emptyMap()
) {
    val activeFacetCount: Int
        get() = textFacets.values.sumOf { it.size } +
            numRanges.values.count { it.isActive } +
            boolFacets.size +
            (if (locationId != null) 1 else 0) +
            (if (status != null) 1 else 0) +
            (if (templateId != null) 1 else 0)
}

sealed interface QrResolution {
    data class FoundItem(val item: SpecimenItem) : QrResolution
    data class FoundLocation(val location: StorageLocation) : QrResolution
    data class UnboundExternal(val rawCode: String) : QrResolution
    data class NotFound(val target: QrTarget) : QrResolution
}

object IdGenerator {
    private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

    /** Generates a sortable 26-char Crockford Base32 ULID-like offline ID. */
    fun nextId(nowMillis: Long = Clock.System.now().toEpochMilliseconds()): String {
        val chars = CharArray(26)
        var t = nowMillis
        for (i in 9 downTo 0) {
            chars[i] = ALPHABET[(t and 31L).toInt()]
            t = t ushr 5
        }
        for (i in 10 until 26) {
            chars[i] = ALPHABET[Random.nextInt(32)]
        }
        return chars.concatToString()
    }
}

class CatalogRepository(
    private val db: MineralVaultDb,
    private val nowProvider: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val q = db.catalogQueries

    fun seedDefaultsIfEmpty() {
        val existing = q.selectAllTemplates().executeAsList()
        if (existing.isEmpty()) {
            upsertTemplate(DefaultTemplates.mineralSpecimenTemplate(nowProvider()))
        }
    }

    fun seedDemoCollectionIfNeeded() {
        seedDefaultsIfEmpty()
        val cabinet = upsertLocation("Cabinet A", LocationType.CABINET, id = "loc-cab-a")
        val drawer1 = upsertLocation("Drawer 1 – Fluorescent", LocationType.DRAWER, parentId = cabinet.id, id = "loc-drw-1")
        val flat2 = upsertLocation("Flat B – Quartz & Silicates", LocationType.FLAT, parentId = cabinet.id, id = "loc-flt-2")

        val existingIds = q.selectAllActiveItems().executeAsList().map { it.id }.toSet()
        if ("01DEMOCELESTINE" !in existingIds) {
            upsertItem(
                SpecimenItem(
                    id = "01DEMOCELESTINE",
                    templateId = DefaultTemplates.MINERAL_TEMPLATE_ID,
                    catalogCode = "MIN-0042",
                    title = "Celestine Crystal Cluster",
                    notes = "Sky-blue orthorhombic terminations with vitreous luster from Madagascar geode.",
                    locationId = drawer1.id,
                    attributes = mapOf(
                        "species" to AttributeValue.TextVal("Celestine"),
                        "locality" to AttributeValue.TextVal("Sakoany, Mahajanga, Madagascar"),
                        "crystal_system" to AttributeValue.TextVal("Orthorhombic"),
                        "mohs" to AttributeValue.NumVal(3.5),
                        "luster" to AttributeValue.TextVal("Vitreous"),
                        "uv_response" to AttributeValue.MultiVal(listOf("LW Blue")),
                        "dimensions_mm" to AttributeValue.DimVal(68.0, 54.0, 49.0),
                        "weight_g" to AttributeValue.NumVal(245.0),
                        "provenance" to AttributeValue.TextVal("Tucson Gem Show 2025")
                    )
                )
            )
        }
        if ("01DEMOFLUORITE" !in existingIds) {
            upsertItem(
                SpecimenItem(
                    id = "01DEMOFLUORITE",
                    templateId = DefaultTemplates.MINERAL_TEMPLATE_ID,
                    catalogCode = "MIN-0043",
                    title = "Green Fluorite on Quartz",
                    notes = "Strong daylight fluorescence turning electric blue in sunlight.",
                    locationId = drawer1.id,
                    attributes = mapOf(
                        "species" to AttributeValue.TextVal("Fluorite"),
                        "locality" to AttributeValue.TextVal("Rogerley Mine, Durham, UK"),
                        "crystal_system" to AttributeValue.TextVal("Cubic"),
                        "mohs" to AttributeValue.NumVal(4.0),
                        "luster" to AttributeValue.TextVal("Vitreous"),
                        "uv_response" to AttributeValue.MultiVal(listOf("LW Blue", "Phosphorescent")),
                        "dimensions_mm" to AttributeValue.DimVal(52.0, 41.0, 34.0),
                        "weight_g" to AttributeValue.NumVal(118.0)
                    )
                )
            )
        }
        if ("01DEMOAMETHYST" !in existingIds) {
            upsertItem(
                SpecimenItem(
                    id = "01DEMOAMETHYST",
                    templateId = DefaultTemplates.MINERAL_TEMPLATE_ID,
                    catalogCode = "MIN-0044",
                    title = "Amethyst Scepter",
                    notes = "Double-terminated smoky-amethyst phantoms with enhydro bubble.",
                    locationId = flat2.id,
                    attributes = mapOf(
                        "species" to AttributeValue.TextVal("Quartz"),
                        "locality" to AttributeValue.TextVal("Brandberg, Erongo, Namibia"),
                        "crystal_system" to AttributeValue.TextVal("Trigonal"),
                        "mohs" to AttributeValue.NumVal(7.0),
                        "luster" to AttributeValue.TextVal("Vitreous"),
                        "uv_response" to AttributeValue.MultiVal(listOf("None")),
                        "dimensions_mm" to AttributeValue.DimVal(74.0, 29.0, 26.0),
                        "weight_g" to AttributeValue.NumVal(64.0)
                    )
                )
            )
        }
    }

    // ==========================================
    // Templates
    // ==========================================

    fun getAllTemplates(): List<SpecimenTemplate> =
        q.selectAllTemplates().executeAsList().map { row ->
            SpecimenTemplate(
                id = row.id,
                name = row.name,
                version = row.version.toInt(),
                attributes = json.decodeFromString<List<AttributeDef>>(row.schema_json),
                updatedAt = row.updated_at
            )
        }

    fun getTemplateById(id: String): SpecimenTemplate? =
        q.selectTemplateById(id).executeAsOneOrNull()?.let { row ->
            SpecimenTemplate(
                id = row.id,
                name = row.name,
                version = row.version.toInt(),
                attributes = json.decodeFromString<List<AttributeDef>>(row.schema_json),
                updatedAt = row.updated_at
            )
        }

    fun upsertTemplate(template: SpecimenTemplate) {
        val now = if (template.updatedAt > 0L) template.updatedAt else nowProvider()
        q.upsertTemplate(
            id = template.id,
            name = template.name,
            version = template.version.toLong(),
            schema_json = json.encodeToString(template.attributes),
            updated_at = now
        )
    }

    // ==========================================
    // Locations (Hierarchical with Materialized Path)
    // ==========================================

    fun getAllLocations(): List<StorageLocation> =
        q.selectAllLocations().executeAsList().map { it.toModel() }

    fun getLocationById(id: String): StorageLocation? =
        q.selectLocationById(id).executeAsOneOrNull()?.toModel()

    fun upsertLocation(
        name: String,
        type: LocationType,
        parentId: String? = null,
        id: String = IdGenerator.nextId(nowProvider())
    ): StorageLocation {
        val now = nowProvider()
        val parentPath = parentId?.let { getLocationById(it)?.path }.orEmpty()
        val path = "$parentPath/$id"
        val loc = StorageLocation(
            id = id,
            parentId = parentId,
            name = name.trim(),
            type = type,
            path = path,
            updatedAt = now
        )
        q.upsertLocation(
            id = loc.id,
            parent_id = loc.parentId,
            name = loc.name,
            location_type = loc.type.name,
            path = loc.path,
            updated_at = loc.updatedAt
        )
        return loc
    }

    fun getLocationSubtreeIds(locationId: String): List<String> {
        val loc = getLocationById(locationId) ?: return listOf(locationId)
        return q.selectLocationsByPrefix(loc.path).executeAsList().map { it.id }
    }

    // ==========================================
    // Items (Transactional Facet + FTS5 Indexing)
    // ==========================================

    fun upsertItem(item: SpecimenItem): SpecimenItem {
        val now = nowProvider()
        val template = getTemplateById(item.templateId)
            ?: error("Unknown templateId: ${item.templateId}")

        val finalId = item.id.ifBlank { IdGenerator.nextId(now) }
        val finalItem = item.copy(
            id = finalId,
            templateVersion = template.version,
            createdAt = if (item.createdAt > 0L) item.createdAt else now,
            updatedAt = now
        )
        val extracted = FacetExtractor.extract(template, finalItem.id, finalItem.attributes)
        val attrsJson = json.encodeToString(finalItem.attributes)

        db.transaction {
            q.upsertItem(
                id = finalItem.id,
                template_id = finalItem.templateId,
                template_version = finalItem.templateVersion.toLong(),
                catalog_code = finalItem.catalogCode?.trim()?.ifEmpty { null },
                title = finalItem.title.trim(),
                notes = finalItem.notes,
                location_id = finalItem.locationId,
                cover_media_id = finalItem.coverMediaId,
                status = finalItem.status.name,
                attributes_json = attrsJson,
                created_at = finalItem.createdAt,
                updated_at = finalItem.updatedAt,
                deleted_at = null
            )

            q.deleteFacetsForItem(finalItem.id)
            for (facet in extracted.facets) {
                q.insertFacet(
                    item_id = facet.itemId,
                    attr_key = facet.attrKey,
                    val_text = facet.valText,
                    val_num = facet.valNum,
                    val_bool = facet.valBool?.let { if (it) 1L else 0L }
                )
            }

            q.deleteFtsForItem(finalItem.id)
            q.insertFts(
                item_id = finalItem.id,
                title = finalItem.title.trim(),
                catalog_code = finalItem.catalogCode.orEmpty(),
                notes = finalItem.notes,
                searchable_attrs = extracted.searchableText
            )
        }
        return finalItem
    }

    fun softDeleteItem(itemId: String) {
        val now = nowProvider()
        db.transaction {
            q.softDeleteItem(deleted_at = now, id = itemId)
            q.deleteFacetsForItem(itemId)
            q.deleteFtsForItem(itemId)
        }
    }

    fun getItemById(id: String): SpecimenItem? =
        q.selectItemById(id).executeAsOneOrNull()?.toModel()

    fun getDistinctFacetValues(attrKey: String): List<String> =
        q.distinctTextValuesForFacet(attrKey).executeAsList().filterNotNull()

    /**
     * Multi-facet + FTS5 offline query engine.
     * Each active facet executes an index-backed lookup on `item_facets` (or `items_fts`)
     * and intersects candidate ID sets before hydrating matching `items` in one query.
     */
    fun searchAndFilter(query: FilterQuery): List<SpecimenItem> {
        var candidateIds: MutableSet<String>? = null

        fun intersectWith(ids: Collection<String>) {
            candidateIds = if (candidateIds == null) {
                ids.toMutableSet()
            } else {
                candidateIds!!.apply { retainAll(ids.toSet()) }
            }
        }

        // 1. FTS5 Full-Text Search
        val ftsQuery = buildFtsQuery(query.searchText)
        if (ftsQuery != null) {
            intersectWith(q.searchItemIdsByFts(ftsQuery).executeAsList())
            if (candidateIds?.isEmpty() == true) return emptyList()
        }

        // 2. Text / Enum / Multi-Enum Facets (OR within same facet key, AND across different keys)
        for ((key, values) in query.textFacets) {
            val cleaned = values.map { it.trim() }.filter { it.isNotEmpty() }
            if (cleaned.isEmpty()) continue
            val matched = q.findItemIdsByTextValues(attr_key = key, values = cleaned).executeAsList()
            intersectWith(matched)
            if (candidateIds?.isEmpty() == true) return emptyList()
        }

        // 3. Numeric Range Facets (e.g., Mohs hardness 3.5..5.0, weight_g >= 100)
        for ((key, range) in query.numRanges) {
            if (!range.isActive) continue
            val matched = q.findItemIdsByNumRange(
                attr_key = key,
                min_val = range.min,
                max_val = range.max
            ).executeAsList()
            intersectWith(matched)
            if (candidateIds?.isEmpty() == true) return emptyList()
        }

        // 4. Boolean Facets
        for ((key, boolVal) in query.boolFacets) {
            val matched = q.findItemIdsByBoolFacet(
                attr_key = key,
                val_bool = if (boolVal) 1L else 0L
            ).executeAsList()
            intersectWith(matched)
            if (candidateIds?.isEmpty() == true) return emptyList()
        }

        // 5. Hydrate base items (either from intersected IDs or all active)
        val rawItems = if (candidateIds != null) {
            if (candidateIds!!.isEmpty()) emptyList()
            else q.selectItemsByIds(candidateIds!!.toList()).executeAsList().map { it.toModel() }
        } else {
            q.selectAllActiveItems().executeAsList().map { it.toModel() }
        }

        // 6. Apply fixed-column filters (template, location subtree, status)
        val allowedLocationIds = query.locationId?.let { locId ->
            if (query.includeChildLocations) getLocationSubtreeIds(locId).toSet()
            else setOf(locId)
        }

        return rawItems.filter { item ->
            (query.templateId == null || item.templateId == query.templateId) &&
                (query.status == null || item.status == query.status) &&
                (allowedLocationIds == null || item.locationId in allowedLocationIds)
        }
    }

    // ==========================================
    // Media Assets (3-Tier Local Offline Photos)
    // ==========================================

    fun getMediaForItem(itemId: String): List<MediaAsset> =
        q.selectMediaForItem(itemId).executeAsList().map { row ->
            MediaAsset(
                id = row.id,
                itemId = row.item_id,
                role = runCatching { MediaRole.valueOf(row.role) }.getOrDefault(MediaRole.DAYLIGHT),
                sortOrder = row.sort_order.toInt(),
                localOrig = row.local_orig,
                localThumb = row.local_thumb,
                localPrev = row.local_prev,
                sha256 = row.sha256,
                createdAt = row.created_at
            )
        }

    fun addMediaAsset(asset: MediaAsset): MediaAsset {
        val now = if (asset.createdAt > 0L) asset.createdAt else nowProvider()
        val finalId = asset.id.ifBlank { IdGenerator.nextId(now) }
        val finalAsset = asset.copy(id = finalId, createdAt = now)
        db.transaction {
            q.insertMediaAsset(
                id = finalAsset.id,
                item_id = finalAsset.itemId,
                role = finalAsset.role.name,
                sort_order = finalAsset.sortOrder.toLong(),
                local_orig = finalAsset.localOrig,
                local_thumb = finalAsset.localThumb,
                local_prev = finalAsset.localPrev,
                sha256 = finalAsset.sha256,
                created_at = finalAsset.createdAt
            )
            val item = getItemById(finalAsset.itemId)
            if (item != null && item.coverMediaId == null) {
                q.upsertItem(
                    id = item.id,
                    template_id = item.templateId,
                    template_version = item.templateVersion.toLong(),
                    catalog_code = item.catalogCode,
                    title = item.title,
                    notes = item.notes,
                    location_id = item.locationId,
                    cover_media_id = finalAsset.id,
                    status = item.status.name,
                    attributes_json = json.encodeToString(item.attributes),
                    created_at = item.createdAt,
                    updated_at = now,
                    deleted_at = null
                )
            }
        }
        return finalAsset
    }

    fun deleteMediaAsset(mediaId: String) {
        q.deleteMediaAsset(mediaId)
    }

    // ==========================================
    // QR Code Resolution & External Aliases
    // ==========================================

    fun bindQrAlias(rawCode: String, targetType: String, targetId: String) {
        q.upsertQrAlias(
            code = rawCode.trim(),
            target_type = targetType,
            target_id = targetId,
            created_at = nowProvider()
        )
    }

    fun resolveQr(rawCode: String): QrResolution {
        val parsed = QrPayload.parse(rawCode) ?: return QrResolution.UnboundExternal(rawCode)
        return when (parsed) {
            is QrTarget.Item -> {
                val item = getItemById(parsed.id)
                if (item != null) QrResolution.FoundItem(item) else QrResolution.NotFound(parsed)
            }
            is QrTarget.Location -> {
                val loc = getLocationById(parsed.id)
                if (loc != null) QrResolution.FoundLocation(loc) else QrResolution.NotFound(parsed)
            }
            is QrTarget.External -> {
                val alias = q.selectQrAlias(parsed.rawCode).executeAsOneOrNull()
                    ?: return QrResolution.UnboundExternal(parsed.rawCode)
                when (alias.target_type) {
                    "ITEM" -> getItemById(alias.target_id)?.let { QrResolution.FoundItem(it) }
                        ?: QrResolution.NotFound(QrTarget.Item(alias.target_id))
                    "LOCATION" -> getLocationById(alias.target_id)?.let { QrResolution.FoundLocation(it) }
                        ?: QrResolution.NotFound(QrTarget.Location(alias.target_id))
                    else -> QrResolution.UnboundExternal(parsed.rawCode)
                }
            }
        }
    }

    private fun buildFtsQuery(raw: String): String? {
        val tokens = raw.trim()
            .split(Regex("\\s+"))
            .map { it.replace(Regex("[^\\p{L}\\p{N}_]"), "") }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { "$it*" }
    }

    private fun com.mineralvault.db.Locations.toModel(): StorageLocation = StorageLocation(
        id = id,
        parentId = parent_id,
        name = name,
        type = runCatching { LocationType.valueOf(location_type) }.getOrDefault(LocationType.BOX),
        path = path,
        updatedAt = updated_at
    )

    private fun com.mineralvault.db.Items.toModel(): SpecimenItem = SpecimenItem(
        id = id,
        templateId = template_id,
        templateVersion = template_version.toInt(),
        catalogCode = catalog_code,
        title = title,
        notes = notes,
        locationId = location_id,
        coverMediaId = cover_media_id,
        status = runCatching { ItemStatus.valueOf(status) }.getOrDefault(ItemStatus.COMPLETE),
        attributes = runCatching {
            json.decodeFromString<Map<String, AttributeValue>>(attributes_json)
        }.getOrDefault(emptyMap()),
        createdAt = created_at,
        updatedAt = updated_at
    )
}
