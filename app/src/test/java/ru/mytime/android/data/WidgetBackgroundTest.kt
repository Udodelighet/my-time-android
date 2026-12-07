package ru.mytime.android.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetBackgroundTest {
    @Test
    fun previousSettingsRetainTheirIntent() {
        assertEquals(WidgetBackground.SOLID, WidgetBackground.fromStoredKey(null))
        assertEquals(WidgetBackground.SOLID, WidgetBackground.fromStoredKey("SOLID"))
        assertEquals(WidgetBackground.TINTED, WidgetBackground.fromStoredKey("GLASS"))
        assertEquals(WidgetBackground.CLEAR, WidgetBackground.fromStoredKey("TRANSLUCENT"))
        assertEquals(WidgetBackground.TINTED, WidgetBackground.fromStoredKey("TINTED"))
        assertEquals(WidgetBackground.CLEAR, WidgetBackground.fromStoredKey("CLEAR"))
    }
}
