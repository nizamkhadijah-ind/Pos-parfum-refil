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
    fun lightAndDarkColorSchemesMatchClassicAndImperialJadeTokensAndPreserveSemanticColors() {
        // Header & menu Jade tokens (docs/04-UI-UX-DESIGN.md Section 2.1, 2.6, 2.7)
        assertEquals(Color(0xFF00A86B), PosHeaderJadeDark)
        assertEquals(Color(0xFF00A878), PosHeaderJadeLight)
        assertEquals(Color(0xFFFFFFFF), PosHeaderMenuContent)
        assertEquals(Color(0xFFD7E9E1), PosHeaderMenuDisabled)
        assertEquals(PosHeaderJadeLight, LightPosColorScheme.surfaceContainer)
        assertEquals(PosHeaderJadeDark, DarkPosColorScheme.surfaceContainer)

        // Buttons & selection highlight tokens
        assertEquals(Color(0xFF047857), PosPrimaryAction)
        assertEquals(Color(0xFFFFFFFF), PosPrimaryActionText)
        assertEquals(Color(0xFFA8E6CF), PosSelectionAccent)
        assertEquals(Color(0xFF123D2D), PosSelectionText)

        // Light content area
        assertEquals(Color(0xFFF3F7F1), LightPosColorScheme.background)
        assertEquals(Color(0xFFE1EEE5), LightPosColorScheme.surface)
        assertEquals(Color(0xFFFFFFFF), PosElevatedSurfaceLight)
        assertEquals(Color(0xFFFFFFFF), LightPosColorScheme.surfaceContainerHigh)
        assertEquals(Color(0xFFD9EADF), LightPosColorScheme.primaryContainer)
        assertEquals(Color(0xFF123D2D), LightPosColorScheme.onPrimaryContainer)
        assertEquals(Color(0xFF047857), LightPosColorScheme.primary)
        assertEquals(Color.White, LightPosColorScheme.onPrimary)
        assertEquals(Color(0xFFA8E6CF), LightPosColorScheme.secondary)
        assertEquals(Color(0xFF123D2D), LightPosColorScheme.onSecondary)
        assertEquals(Color(0xFF00A878), LightPosColorScheme.tertiary)
        assertEquals(Color(0xFFFFFFFF), LightPosColorScheme.onTertiary)
        assertEquals(Color(0xFF252525), LightPosColorScheme.onBackground)
        assertEquals(Color(0xFF666666), LightPosColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFFC4D9CA), LightPosColorScheme.outline)

        // Dark content area
        assertEquals(Color(0xFF102A24), DarkPosColorScheme.background)
        assertEquals(Color(0xFF193A30), DarkPosColorScheme.surface)
        assertEquals(Color(0xFF285344), PosElevatedSurfaceDark)
        assertEquals(Color(0xFF285344), DarkPosColorScheme.surfaceContainerHigh)
        assertEquals(Color(0xFF285344), DarkPosColorScheme.primaryContainer)
        assertEquals(Color(0xFFF5F5F5), DarkPosColorScheme.onPrimaryContainer)
        assertEquals(Color(0xFFA8E6CF), DarkPosColorScheme.primary)
        assertEquals(Color(0xFF123D2D), DarkPosColorScheme.onPrimary)
        assertEquals(Color(0xFF047857), DarkPosColorScheme.secondary)
        assertEquals(Color.White, DarkPosColorScheme.onSecondary)
        assertEquals(Color(0xFF00A86B), DarkPosColorScheme.tertiary)
        assertEquals(Color(0xFFFFFFFF), DarkPosColorScheme.onTertiary)
        assertEquals(Color(0xFFF5F5F5), DarkPosColorScheme.onBackground)
        assertEquals(Color(0xFFC4D0CA), DarkPosColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFF386B57), DarkPosColorScheme.outline)

        // Selected nav surface tokens
        assertEquals(PosSelectedNavLight, Color(0xFFD9EADF))
        assertEquals(PosSelectedNavDark, Color(0xFF285344))

        // Semantic colors preserved distinct from brand
        assertEquals(Color(0xFF16865B), PosSuccess)
        assertEquals(Color(0xFFB7791F), PosWarning)
        assertEquals(Color(0xFFC93636), PosError)
        assertNotEquals(PosHeaderJadeDark, PosSuccess)
        assertNotEquals(PosHeaderJadeDark, PosWarning)
        assertNotEquals(PosHeaderJadeDark, PosError)
        assertNotEquals(PosHeaderJadeLight, PosSuccess)
        assertNotEquals(PosHeaderJadeLight, PosWarning)
        assertNotEquals(PosHeaderJadeLight, PosError)
        assertNotEquals(PosPrimaryAction, PosSuccess)
        assertNotEquals(PosPrimaryAction, PosWarning)
        assertNotEquals(PosPrimaryAction, PosError)
        assertNotEquals(PosSelectionAccent, PosSuccess)
        assertNotEquals(PosSelectionAccent, PosWarning)
        assertNotEquals(PosSelectionAccent, PosError)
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
