package io.rudione.chatone

import android.view.InputDevice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HardwareKeysTest {
    @Test
    fun onlyAHandledPhysicalKeyboardShortcutConsumesTheEvent() {
        for (physical in listOf(false, true)) {
            for (alphabetic in listOf(false, true)) {
                for (handled in listOf(false, true)) {
                    var shortcuts = 0
                    var fallbacks = 0
                    assertTrue(routeKey(
                        virtual = !physical,
                        keyboardType = if (alphabetic) InputDevice.KEYBOARD_TYPE_ALPHABETIC else InputDevice.KEYBOARD_TYPE_NONE,
                        shortcut = { shortcuts++; handled },
                        fallback = { fallbacks++; true }
                    ))
                    assertEquals(if (physical && alphabetic) 1 else 0, shortcuts)
                    assertEquals(if (physical && alphabetic && handled) 0 else 1, fallbacks)
                }
            }
        }
        assertEquals(false, routeKey(null, null, { error("missing device") }, { false }))
    }
}
