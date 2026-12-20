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
    fun lightAndDarkColorSchemesMatchRoyalPlumTokensAndPreserveSemanticColors() {
        assertEquals(Color(0xFFF7F4F8), LightPosColorScheme.background)
        assertEquals(Color(0xFFFFFFFF), LightPosColorScheme.surface)
        assertEquals(Color(0xFFEFE8F2), LightPosColorScheme.surfaceContainer)
        assertEquals(Color(0xFFE5D8ED), LightPosColorScheme.primaryContainer)
        assertEquals(Color(0xFF402344), LightPosColorScheme.primary)
        assertEquals(Color(0xFF9A6AC2), LightPosColorScheme.secondary)
        assertEquals(Color(0xFF2B1832), LightPosColorScheme.tertiary)
        assertEquals(Color(0xFF241D27), LightPosColorScheme.onBackground)
        assertEquals(Color(0xFF6E6572), LightPosColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFFE4DCE8), LightPosColorScheme.outline)

        assertEquals(Color(0xFF17131B), DarkPosColorScheme.background)
        assertEquals(Color(0xFF211B27), DarkPosColorScheme.surface)
        assertEquals(Color(0xFF292131), DarkPosColorScheme.surfaceContainer)
        assertEquals(Color(0xFF40304D), DarkPosColorScheme.primaryContainer)
        assertEquals(Color(0xFF9A6AC2), DarkPosColorScheme.primary)
        assertEquals(Color(0xFF402344), DarkPosColorScheme.secondary)
        assertEquals(Color(0xFFF7F1FA), DarkPosColorScheme.onBackground)
        assertEquals(Color(0xFFC4B8CC), DarkPosColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFF44394B), DarkPosColorScheme.outline)

        assertEquals(PosShellChromeLight, LightPosColorScheme.surfaceContainer)
        assertEquals(PosShellChromeDark, DarkPosColorScheme.surfaceContainer)
        assertEquals(PosSelectedNavLight, Color(0xFFE5D8ED))
        assertEquals(PosSelectedNavDark, Color(0xFF40304D))
        assertEquals(BrandOrchidSoft, Color(0xFFE9DDF2))

        assertEquals(Color(0xFF16865B), PosSuccess)
        assertEquals(Color(0xFFB7791F), PosWarning)
        assertEquals(Color(0xFFC93636), PosError)
        assertNotEquals(BrandPlum, PosSuccess)
        assertNotEquals(BrandPlum, PosWarning)
        assertNotEquals(BrandPlum, PosError)
        assertNotEquals(BrandOrchid, PosSuccess)
        assertNotEquals(BrandOrchid, PosWarning)
        assertNotEquals(BrandOrchid, PosError)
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
