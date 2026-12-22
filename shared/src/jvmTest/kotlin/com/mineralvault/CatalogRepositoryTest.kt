package com.mineralvault

import com.mineralvault.data.CatalogRepository
import com.mineralvault.data.DatabaseDriverFactory
import com.mineralvault.data.FilterQuery
import com.mineralvault.data.NumRangeFilter
import com.mineralvault.data.QrResolution
import com.mineralvault.db.MineralVaultDb
import com.mineralvault.model.AttributeValue
import com.mineralvault.model.DefaultTemplates
import com.mineralvault.model.LocationType
import com.mineralvault.model.QrPayload
import com.mineralvault.model.SpecimenItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CatalogRepositoryTest {

    private fun createRepo(): CatalogRepository {
        val driver = DatabaseDriverFactory().createDriver()
        val repo = CatalogRepository(MineralVaultDb(driver), nowProvider = { 1_700_000_000_000L })
        repo.seedDefaultsIfEmpty()
        return repo
    }

    @Test
    fun seedsDefaultMineralTemplate() {
        val repo = createRepo()
        val templates = repo.getAllTemplates()
        assertEquals(1, templates.size)
        assertEquals(DefaultTemplates.MINERAL_TEMPLATE_ID, templates.first().id)
        assertTrue(templates.first().attributes.any { it.key == "mohs" })
        assertTrue(templates.first().attributes.any { it.key == "uv_response" })
    }

    @Test
    fun multiFacetIntersectionAndFts5SearchWorkOffline() {
        val repo = createRepo()
        val cabinet = repo.upsertLocation("Cabinet A", LocationType.CABINET)
        val drawer = repo.upsertLocation("Drawer 1", LocationType.DRAWER, parentId = cabinet.id)

        val fluorite = repo.upsertItem(
            SpecimenItem(
                id = "01SPECFLUORITE",
                templateId = DefaultTemplates.MINERAL_TEMPLATE_ID,
                catalogCode = "MIN-0001",
                title = "Green Fluorite on Quartz",
                notes = "Daylight fluorescent cubes",
                locationId = drawer.id,
                attributes = mapOf(
                    "species" to AttributeValue.TextVal("Fluorite"),
                    "locality" to AttributeValue.TextVal("Rogerley Mine, Durham, UK"),
                    "crystal_system" to AttributeValue.TextVal("Cubic"),
                    "mohs" to AttributeValue.NumVal(4.0),
                    "uv_response" to AttributeValue.MultiVal(listOf("LW Blue", "Phosphorescent"))
                )
            )
        )

        repo.upsertItem(
            SpecimenItem(
                id = "01SPECQUARTZ",
                templateId = DefaultTemplates.MINERAL_TEMPLATE_ID,
                catalogCode = "MIN-0002",
                title = "Smoky Quartz Point",
                notes = "Alpine fissure specimen",
                locationId = cabinet.id,
                attributes = mapOf(
                    "species" to AttributeValue.TextVal("Quartz"),
                    "locality" to AttributeValue.TextVal("Valais, Switzerland"),
                    "crystal_system" to AttributeValue.TextVal("Trigonal"),
                    "mohs" to AttributeValue.NumVal(7.0),
                    "uv_response" to AttributeValue.MultiVal(listOf("None"))
                )
            )
        )

        // Multi-facet AND query: Cubic + LW Blue + Mohs 3.5..5.0 + parent Cabinet subtree
        val filtered = repo.searchAndFilter(
            FilterQuery(
                locationId = cabinet.id,
                includeChildLocations = true,
                textFacets = mapOf(
                    "crystal_system" to setOf("Cubic"),
                    "uv_response" to setOf("LW Blue")
                ),
                numRanges = mapOf("mohs" to NumRangeFilter(min = 3.5, max = 5.0))
            )
        )
        assertEquals(listOf(fluorite.id), filtered.map { it.id })

        // FTS5 search matching locality + special chars safely
        val searched = repo.searchAndFilter(FilterQuery(searchText = "Rogerley! Durh"))
        assertEquals(listOf(fluorite.id), searched.map { it.id })
    }

    @Test
    fun qrPayloadAndExternalAliasResolveCorrectly() {
        val repo = createRepo()
        val box = repo.upsertLocation("Flat 3", LocationType.FLAT)
        val item = repo.upsertItem(
            SpecimenItem(
                id = "01SPECCALCITE",
                templateId = DefaultTemplates.MINERAL_TEMPLATE_ID,
                title = "Mangano Calcite",
                locationId = box.id
            )
        )

        val itemRes = repo.resolveQr(QrPayload.encodeItem(item.id))
        assertIs<QrResolution.FoundItem>(itemRes)
        assertEquals(item.id, itemRes.item.id)

        val locRes = repo.resolveQr(QrPayload.encodeLocation(box.id))
        assertIs<QrResolution.FoundLocation>(locRes)
        assertEquals(box.id, locRes.location.id)

        // Pre-printed blank sticker alias
        assertIs<QrResolution.UnboundExternal>(repo.resolveQr("STICKER-9921"))
        repo.bindQrAlias("STICKER-9921", "ITEM", item.id)
        val boundRes = repo.resolveQr("STICKER-9921")
        assertIs<QrResolution.FoundItem>(boundRes)
        assertEquals(item.id, boundRes.item.id)
    }
}
