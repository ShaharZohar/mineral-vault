package com.mineralvault

import com.mineralvault.model.AttributeValue
import com.mineralvault.model.DefaultTemplates
import com.mineralvault.model.FacetExtractor
import com.mineralvault.model.QrPayload
import com.mineralvault.model.QrTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QrAndFacetTest {

    @Test
    fun parsesAndEncodesCompactQrPayloads() {
        assertEquals("mv:i:01ABC", QrPayload.encodeItem("01ABC"))
        assertEquals("mv:l:01LOC", QrPayload.encodeLocation("01LOC"))
        assertEquals(QrTarget.Item("01ABC"), QrPayload.parse("  mv:i:01ABC  "))
        assertEquals(QrTarget.Location("01LOC"), QrPayload.parse("mv:l:01LOC"))
        assertEquals(QrTarget.External("DEALER-42"), QrPayload.parse("DEALER-42"))
        assertNull(QrPayload.parse("   "))
        assertNull(QrPayload.parse("mv:i:"))
        assertNull(QrPayload.parse("mv:l:  "))
    }

    @Test
    fun extractsTypedFacetsAndSearchableText() {
        val template = DefaultTemplates.mineralSpecimenTemplate()
        val extracted = FacetExtractor.extract(
            template = template,
            itemId = "item-1",
            attributes = mapOf(
                "species" to AttributeValue.TextVal("Fluorite"),
                "locality" to AttributeValue.TextVal("Weardale, UK"),
                "mohs" to AttributeValue.NumVal(4.0),
                "uv_response" to AttributeValue.MultiVal(listOf("LW Blue", "SW Green", "  ")),
                "dimensions_mm" to AttributeValue.DimVal(65.0, 42.0, 38.0)
            )
        )

        val uvRows = extracted.facets.filter { it.attrKey == "uv_response" }
        assertEquals(setOf("LW Blue", "SW Green"), uvRows.mapNotNull { it.valText }.toSet())
        assertEquals(4.0, extracted.facets.first { it.attrKey == "mohs" }.valNum)
        assertEquals(65.0, extracted.facets.first { it.attrKey == "dimensions_mm" }.valNum)
        assertTrue(extracted.searchableText.contains("Fluorite"))
        assertTrue(extracted.searchableText.contains("Weardale, UK"))
        assertTrue(extracted.searchableText.contains("LW Blue"))
    }
}
