package com.mineralvault

import com.mineralvault.data.CatalogRepository
import com.mineralvault.data.DatabaseDriverFactory
import com.mineralvault.db.MineralVaultDb
import com.mineralvault.i18n.AppLanguage
import com.mineralvault.i18n.stringsFor
import com.mineralvault.model.MediaRole
import com.mineralvault.platform.CapturedPhotoResult
import com.mineralvault.state.CameraLaunchMode
import com.mineralvault.state.CatalogStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocalizationAndGalleryTest {

    @Test
    fun hebrewAndEnglishStringsAndToggleWork() {
        val db = MineralVaultDb(DatabaseDriverFactory().createDriver())
        val repo = CatalogRepository(db)
        val store = CatalogStore(repo)

        assertEquals(AppLanguage.EN, store.state.value.language)
        assertFalse(store.state.value.language.isRtl)
        assertEquals("MineralVault", stringsFor(AppLanguage.EN).appName)

        store.toggleLanguage()
        assertEquals(AppLanguage.HE, store.state.value.language)
        assertTrue(store.state.value.language.isRtl)
        val he = stringsFor(AppLanguage.HE)
        assertEquals("מינרל וואלט", he.appName)
        assertEquals("גלריה", he.gallery)
        assertEquals("אור יום", he.mediaRoleLabel(MediaRole.DAYLIGHT))
        assertEquals("קשיות מוהס", he.attributeLabel("mohs", "Mohs"))

        store.toggleLanguage()
        assertEquals(AppLanguage.EN, store.state.value.language)
    }

    @Test
    fun galleryPhotosAttachToEditorAndSelectedSpecimen() {
        val db = MineralVaultDb(DatabaseDriverFactory().createDriver())
        val repo = CatalogRepository(db)
        repo.seedDemoCollectionIfNeeded()
        val store = CatalogStore(repo)

        val galleryShot = CapturedPhotoResult(
            id = "img-gallery-1",
            role = MediaRole.DAYLIGHT,
            localOrig = "/tmp/orig.jpg",
            localThumb = "/tmp/thumb.jpg",
            localPrev = "/tmp/prev.jpg",
            sha256 = "abc123"
        )

        // Attach to editor
        store.openNewSpecimenEditor()
        store.onGalleryPhotosPicked(CameraLaunchMode.ATTACH_TO_EDITOR, listOf(galleryShot))
        assertEquals(1, store.state.value.pendingEditorPhotos.size)
        assertEquals("img-gallery-1", store.state.value.pendingEditorPhotos.first().id)
        store.closeEditor()

        // Attach to selected specimen
        val existing = store.state.value.items.first()
        store.selectItem(existing)
        val beforeCount = store.state.value.selectedItemMedia.size
        store.onGalleryPhotosPicked(
            CameraLaunchMode.ATTACH_TO_SELECTED,
            listOf(galleryShot.copy(id = "img-gallery-2"))
        )
        assertEquals(beforeCount + 1, store.state.value.selectedItemMedia.size)
        assertTrue(store.state.value.selectedItemMedia.any { it.id == "img-gallery-2" })
    }
}
