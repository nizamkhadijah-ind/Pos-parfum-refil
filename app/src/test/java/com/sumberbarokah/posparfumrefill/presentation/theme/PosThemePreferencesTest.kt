package com.sumberbarokah.posparfumrefill.presentation.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.presentation.t05.MainWorkspaceDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PosThemePreferencesTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("pos_parfum_ui_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun freshInstallDefaultsToSystemThemeMode() {
        val prefs = ThemePreferences(context)
        assertEquals(PosThemeMode.SYSTEM, prefs.loadThemeMode())
    }

    @Test
    fun themePreferencePersistsAcrossFreshInstances() {
        val writer = ThemePreferences(context)

        writer.saveThemeMode(PosThemeMode.DARK)
        assertEquals(PosThemeMode.DARK, ThemePreferences(context).loadThemeMode())

        writer.saveThemeMode(PosThemeMode.LIGHT)
        assertEquals(PosThemeMode.LIGHT, ThemePreferences(context).loadThemeMode())

        writer.saveThemeMode(PosThemeMode.SYSTEM)
        assertEquals(PosThemeMode.SYSTEM, ThemePreferences(context).loadThemeMode())
    }

    @Test
    fun lightAndDarkColorSchemesMatchSsotBrandTokensAndPreserveSemanticColors() {
        assertEquals(Color(0xFFF7F5EF), LightPosColorScheme.background)
        assertEquals(Color(0xFFFFFFFF), LightPosColorScheme.surface)
        assertEquals(Color(0xFFF0E9DC), LightPosColorScheme.surfaceContainer)
        assertEquals(Color(0xFFF2E6C8), LightPosColorScheme.primaryContainer)
        assertEquals(Color(0xFF111111), LightPosColorScheme.primary)
        assertEquals(Color(0xFFD99A00), LightPosColorScheme.secondary)
        assertEquals(Color(0xFFFFC928), LightPosColorScheme.tertiary)
        assertEquals(Color(0xFF171717), LightPosColorScheme.onBackground)
        assertEquals(Color(0xFF68645C), LightPosColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFFE6E1D6), LightPosColorScheme.outline)

        assertEquals(Color(0xFF111111), DarkPosColorScheme.background)
        assertEquals(Color(0xFF1B1B1B), DarkPosColorScheme.surface)
        assertEquals(Color(0xFF211E17), DarkPosColorScheme.surfaceContainer)
        assertEquals(Color(0xFF3A301C), DarkPosColorScheme.primaryContainer)
        assertEquals(Color(0xFFFFC928), DarkPosColorScheme.primary)
        assertEquals(Color(0xFFD99A00), DarkPosColorScheme.secondary)
        assertEquals(Color(0xFFF5F2EA), DarkPosColorScheme.onBackground)
        assertEquals(Color(0xFFB9B3A6), DarkPosColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFF39352D), DarkPosColorScheme.outline)

        assertEquals(PosShellChromeLight, LightPosColorScheme.surfaceContainer)
        assertEquals(PosShellChromeDark, DarkPosColorScheme.surfaceContainer)
        assertEquals(BrandGoldSoftLight, Color(0xFFF2E6C8))
        assertEquals(BrandGoldSoftDark, Color(0xFF3A301C))

        assertEquals(Color(0xFF16865B), PosSuccess)
        assertEquals(Color(0xFFB7791F), PosWarning)
        assertEquals(Color(0xFFC93636), PosError)
        assertNotEquals(BrandGold, PosSuccess)
        assertNotEquals(BrandGold, PosWarning)
        assertNotEquals(BrandGold, PosError)
    }

    @Test
    fun workspaceBottomNavigationMaintainsExactFiveDestinationsOrder() {
        assertEquals(
            listOf(
                MainWorkspaceDestination.BERANDA,
                MainWorkspaceDestination.TRANSAKSI,
                MainWorkspaceDestination.RIWAYAT,
                MainWorkspaceDestination.PELANGGAN,
                MainWorkspaceDestination.LAINNYA
            ),
            MainWorkspaceDestination.entries
        )
    }
}
