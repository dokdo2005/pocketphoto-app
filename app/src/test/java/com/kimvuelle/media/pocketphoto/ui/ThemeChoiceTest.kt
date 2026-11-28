package com.kimvuelle.media.pocketphoto.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeChoiceTest {
    @Test fun systemThemeSelectionWinsOverManualDarkValue() {
        assertEquals(AppThemeChoice.SYSTEM, themeChoiceForToggles(useSystemTheme = true, darkTheme = true))
    }

    @Test fun manualThemeSelectsLightOrDark() {
        assertEquals(AppThemeChoice.LIGHT, themeChoiceForToggles(useSystemTheme = false, darkTheme = false))
        assertEquals(AppThemeChoice.DARK, themeChoiceForToggles(useSystemTheme = false, darkTheme = true))
    }
}
