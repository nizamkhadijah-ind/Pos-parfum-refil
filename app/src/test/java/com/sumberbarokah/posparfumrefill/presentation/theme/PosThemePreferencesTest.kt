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
    fun lightAndDarkColorSchemesMatchEmeraldLuxeTokensAndPreserveSemanticColors() {
        assertEquals(Color(0xFFF3F3EA), LightPosColorScheme.background)
        assertEquals(Color(0xFFFFFFFF), LightPosColorScheme.surface)
        assertEquals(Color(0xFFE5EDE7), LightPosColorScheme.surfaceContainer)
        assertEquals(Color(0xFFD4E5DA), LightPosColorScheme.primaryContainer)
        assertEquals(Color(0xFF176B58), LightPosColorScheme.primary)
        assertEquals(Color.White, LightPosColorScheme.onPrimary)
        assertEquals(Color(0xFF123F36), LightPosColorScheme.onPrimaryContainer)
        assertEquals(Color(0xFFA8C9B7), LightPosColorScheme.secondary)
        assertEquals(Color(0xFF123F36), LightPosColorScheme.tertiary)
        assertEquals(Color(0xFF1B2822), LightPosColorScheme.onBackground)
        assertEquals(Color(0xFF627168), LightPosColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFFDCE5DE), LightPosColorScheme.outline)

        assertEquals(Color(0xFF141B18), DarkPosColorScheme.background)
        assertEquals(Color(0xFF1D2822), DarkPosColorScheme.surface)
        assertEquals(Color(0xFF202D26), DarkPosColorScheme.surfaceContainer)
        assertEquals(Color(0xFF30483A), DarkPosColorScheme.primaryContainer)
        assertEquals(Color(0xFFA8C9B7), DarkPosColorScheme.primary)
        assertEquals(Color(0xFF141B18), DarkPosColorScheme.onPrimary)
        assertEquals(Color(0xFF176B58), DarkPosColorScheme.secondary)
        assertEquals(Color.White, DarkPosColorScheme.onSecondary)
        assertEquals(Color(0xFF123F36), DarkPosColorScheme.tertiary)
        assertEquals(Color(0xFFF1F5F1), DarkPosColorScheme.onBackground)
        assertEquals(Color(0xFFB8C7BD), DarkPosColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFF3A4B40), DarkPosColorScheme.outline)

        assertEquals(PosShellChromeLight, LightPosColorScheme.surfaceContainer)
        assertEquals(PosShellChromeDark, DarkPosColorScheme.surfaceContainer)
        assertEquals(PosSelectedNavLight, Color(0xFFD4E5DA))
        assertEquals(PosSelectedNavDark, Color(0xFF30483A))
        assertEquals(BrandEmeraldDeep, Color(0xFF123F36))
        assertEquals(BrandEmerald, Color(0xFF176B58))
        assertEquals(BrandSage, Color(0xFFA8C9B7))

        assertEquals(Color(0xFF16865B), PosSuccess)
        assertEquals(Color(0xFFB7791F), PosWarning)
        assertEquals(Color(0xFFC93636), PosError)
        assertNotEquals(BrandEmeraldDeep, PosSuccess)
        assertNotEquals(BrandEmeraldDeep, PosWarning)
        assertNotEquals(BrandEmeraldDeep, PosError)
        assertNotEquals(BrandEmerald, PosSuccess)
        assertNotEquals(BrandEmerald, PosWarning)
        assertNotEquals(BrandEmerald, PosError)
        assertNotEquals(BrandSage, PosSuccess)
        assertNotEquals(BrandSage, PosWarning)
        assertNotEquals(BrandSage, PosError)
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
