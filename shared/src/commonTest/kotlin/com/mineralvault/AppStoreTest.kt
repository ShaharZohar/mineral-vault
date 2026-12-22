package com.mineralvault

import com.mineralvault.state.AppStore
import kotlin.test.Test
import kotlin.test.assertEquals

class AppStoreTest {
    @Test
    fun counterIncrementsAndResets() {
        val store = AppStore()
        assertEquals(0, store.state.value.count)

        store.increment()
        assertEquals(1, store.state.value.count)

        store.reset()
        assertEquals(0, store.state.value.count)
    }
}
