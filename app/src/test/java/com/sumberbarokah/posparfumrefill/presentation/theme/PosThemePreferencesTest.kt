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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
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
    fun lightAndDarkColorSchemesMatchElegantGreenTokensAndPreserveSemanticColors() {
        // Brand & Identity tokens (Elegant Green Design System)
        assertEquals(Color(0xFF0B5E3B), PosPrimary)
        assertEquals(Color(0xFF084B32), PosPrimaryDark)
        assertEquals(Color(0xFF063B2B), PosPrimaryDeep)
        assertEquals(Color(0xFFE4F3EA), PosPrimaryLight)
        assertEquals(Color(0xFFF0F7F2), PosPrimarySoft)
        assertEquals(Color(0xFF22C55E), PosAccentGreen)
        assertEquals(Color(0xFF86E5AA), PosAccentLight)

        // Shell Chrome & Navigation
        assertEquals(PosPrimaryDeep, LightPosColorScheme.surfaceContainer)
        assertEquals(PosPrimaryDeep, DarkPosColorScheme.surfaceContainer)
        assertEquals(Color(0xFFFFFFFF), PosTextOnPrimary)

        // Light content area
        assertEquals(Color(0xFFF5F6F2), LightPosColorScheme.background)
        assertEquals(Color(0xFFFFFFFF), LightPosColorScheme.surface)
        assertEquals(Color(0xFFF8FAF8), LightPosColorScheme.surfaceVariant)
        assertEquals(Color(0xFFE4F3EA), LightPosColorScheme.primaryContainer)
        assertEquals(Color(0xFF17251D), LightPosColorScheme.onPrimaryContainer)
        assertEquals(Color(0xFF0B5E3B), LightPosColorScheme.primary)
        assertEquals(Color.White, LightPosColorScheme.onPrimary)
        assertEquals(Color(0xFF86E5AA), LightPosColorScheme.secondary)
        assertEquals(Color(0xFF17251D), LightPosColorScheme.onSecondary)
        assertEquals(Color(0xFF084B32), LightPosColorScheme.tertiary)
        assertEquals(Color(0xFFFFFFFF), LightPosColorScheme.onTertiary)
        assertEquals(Color(0xFF17251D), LightPosColorScheme.onBackground)
        assertEquals(Color(0xFF68766D), LightPosColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFFE7ECE8), LightPosColorScheme.outline)
        assertEquals(Color(0xFFE9EEEA), LightPosColorScheme.outlineVariant)
        assertEquals(Color(0xFF98A39B), PosTextMuted)
        assertEquals(Color(0xFFEAF5EE), PosSurfaceSelected)

        // Dark content area
        assertEquals(Color(0xFF0D1B15), DarkPosColorScheme.background)
        assertEquals(Color(0xFF14281F), DarkPosColorScheme.surface)
        assertEquals(Color(0xFF1B3328), PosElevatedSurfaceDark)
        assertEquals(Color(0xFF1B3328), DarkPosColorScheme.surfaceContainerHigh)
        assertEquals(Color(0xFF1F3D2F), DarkPosColorScheme.primaryContainer)
        assertEquals(Color(0xFFF1F5F2), DarkPosColorScheme.onPrimaryContainer)
        assertEquals(Color(0xFF86E5AA), DarkPosColorScheme.primary)
        assertEquals(Color(0xFF17251D), DarkPosColorScheme.onPrimary)
        assertEquals(Color(0xFF0B5E3B), DarkPosColorScheme.secondary)
        assertEquals(Color.White, DarkPosColorScheme.onSecondary)
        assertEquals(Color(0xFF084B32), DarkPosColorScheme.tertiary)
        assertEquals(Color(0xFFFFFFFF), DarkPosColorScheme.onTertiary)
        assertEquals(Color(0xFFF1F5F2), DarkPosColorScheme.onBackground)
        assertEquals(Color(0xFFB5C4BA), DarkPosColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFF29493A), DarkPosColorScheme.outline)

        // Semantic colors preserved distinct from brand
        assertEquals(Color(0xFF16A34A), PosSuccess)
        assertEquals(Color(0xFFF59E0B), PosWarning)
        assertEquals(Color(0xFFDC2626), PosError)
        assertEquals(Color(0xFF2563EB), PosInfo)
        assertNotEquals(PosPrimary, PosSuccess)
        assertNotEquals(PosPrimary, PosWarning)
        assertNotEquals(PosPrimary, PosError)
        assertNotEquals(PosPrimaryDark, PosSuccess)
        assertNotEquals(PosPrimaryDeep, PosSuccess)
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
