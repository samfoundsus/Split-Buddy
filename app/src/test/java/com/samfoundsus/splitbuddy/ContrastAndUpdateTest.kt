package com.samfoundsus.splitbuddy

import com.samfoundsus.splitbuddy.data.UpdateCheckResult
import com.samfoundsus.splitbuddy.data.UpdateChecker
import com.samfoundsus.splitbuddy.ui.theme.ContrastLevel
import com.samfoundsus.splitbuddy.ui.theme.buildFallbackColorScheme
import com.samfoundsus.splitbuddy.ui.theme.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ContrastAndUpdateTest {

    @Test
    fun `fallback schemes meet WCAG text and outline ratios across all modes and levels`() {
        for (dark in listOf(false, true)) {
            for (level in ContrastLevel.entries) {
                val scheme = buildFallbackColorScheme(darkTheme = dark, contrastLevel = level)
                val label = "${if (dark) "dark" else "light"}/${level.name}"

                assertTrue(
                    "$label onSurface vs surface",
                    contrastRatio(scheme.onSurface, scheme.surface) >= 4.5
                )
                assertTrue(
                    "$label onSurface vs surfaceContainerLow",
                    contrastRatio(scheme.onSurface, scheme.surfaceContainerLow) >= 4.5
                )
                assertTrue(
                    "$label onSurfaceVariant vs surfaceContainerLow",
                    contrastRatio(scheme.onSurfaceVariant, scheme.surfaceContainerLow) >= 4.5
                )
                assertTrue(
                    "$label onPrimary vs primary",
                    contrastRatio(scheme.onPrimary, scheme.primary) >= 4.5
                )
                assertTrue(
                    "$label primary vs surface",
                    contrastRatio(scheme.primary, scheme.surface) >= 4.5
                )
                assertTrue(
                    "$label onPrimaryContainer vs primaryContainer",
                    contrastRatio(scheme.onPrimaryContainer, scheme.primaryContainer) >= 4.5
                )
                assertTrue(
                    "$label onError vs error",
                    contrastRatio(scheme.onError, scheme.error) >= 4.5
                )
                assertTrue(
                    "$label outline vs surface",
                    contrastRatio(scheme.outline, scheme.surface) >= 3.0
                )
                assertTrue(
                    "$label outline vs surfaceContainerLow",
                    contrastRatio(scheme.outline, scheme.surfaceContainerLow) >= 3.0
                )
            }
        }
    }

    @Test
    fun `medium and high contrast progressively raise contrast in light and dark`() {
        for (dark in listOf(false, true)) {
            val def = buildFallbackColorScheme(dark, ContrastLevel.DEFAULT)
            val med = buildFallbackColorScheme(dark, ContrastLevel.MEDIUM)
            val high = buildFallbackColorScheme(dark, ContrastLevel.HIGH)
            val mode = if (dark) "dark" else "light"

            val defText = contrastRatio(def.onSurfaceVariant, def.surfaceContainerLow)
            val medText = contrastRatio(med.onSurfaceVariant, med.surfaceContainerLow)
            val highText = contrastRatio(high.onSurfaceVariant, high.surfaceContainerLow)
            assertTrue("$mode muted text medium > default", medText >= defText)
            assertTrue("$mode muted text high > medium", highText >= medText)

            val defOutline = contrastRatio(def.outline, def.surfaceContainerLow)
            val medOutline = contrastRatio(med.outline, med.surfaceContainerLow)
            val highOutline = contrastRatio(high.outline, high.surfaceContainerLow)
            assertTrue("$mode outline medium > default", medOutline >= defOutline)
            assertTrue("$mode outline high > medium", highOutline >= medOutline)
        }
    }

    @Test
    fun `update checker compares semver tags accurately`() {
        assertTrue(UpdateChecker.isNewerVersion("v1.2.3", "1.2.2"))
        assertTrue(UpdateChecker.isNewerVersion("2.0.0", "1.9.9"))
        assertTrue(UpdateChecker.isNewerVersion("1.1.0", "1.0.9"))
        assertFalse(UpdateChecker.isNewerVersion("v1.2.3", "1.2.3"))
        assertFalse(UpdateChecker.isNewerVersion("1.0.0", "1.0.1"))
        assertFalse(UpdateChecker.isNewerVersion("invalid", "1.0.0"))
    }

    @Test
    fun `update checker parses latest release JSON with apk asset`() {
        val json = """
            {
              "tag_name": "v1.4.0",
              "assets": [
                {
                  "name": "split-buddy-1.4.0.apk",
                  "browser_download_url": "https://example.com/split-buddy-1.4.0.apk"
                }
              ]
            }
        """.trimIndent()

        val newer = UpdateChecker.parseLatestRelease(json, "1.3.9")
        assertEquals(
            UpdateCheckResult.Available(
                version = "1.4.0",
                downloadUrl = "https://example.com/split-buddy-1.4.0.apk"
            ),
            newer
        )

        val same = UpdateChecker.parseLatestRelease(json, "1.4.0")
        assertEquals(UpdateCheckResult.UpToDate, same)
    }

    @Test
    fun `update checker ignores release without apk asset`() {
        val json = """
            {
              "tag_name": "v2.0.0",
              "assets": [
                { "name": "checksums.txt", "browser_download_url": "https://example.com/checksums.txt" }
              ]
            }
        """.trimIndent()
        assertEquals(UpdateCheckResult.UpToDate, UpdateChecker.parseLatestRelease(json, "1.0.0"))
    }
}
