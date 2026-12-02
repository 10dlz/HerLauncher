package com.herlauncher.app

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.herlauncher.app.model.MonetPresets
import com.herlauncher.app.model.PaletteStyle
import com.herlauncher.app.theme.MonetColorEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MonetColorEngineTest {

    @Test
    fun `light and dark schemes preserve proper surface luminance separation`() {
        for (preset in MonetPresets.list) {
            for (style in PaletteStyle.entries) {
                val light = MonetColorEngine.generateFromSeed(preset.seedArgb, style, isDark = false)
                val dark = MonetColorEngine.generateFromSeed(preset.seedArgb, style, isDark = true)

                assertTrue(
                    "Light background should be bright for ${preset.id}/$style",
                    light.background.luminance() > 0.75f
                )
                assertTrue(
                    "Dark background should be dark for ${preset.id}/$style",
                    dark.background.luminance() < 0.08f
                )
                assertTrue(
                    "Light onPrimaryContainer should be darker than primaryContainer",
                    light.onPrimaryContainer.luminance() < light.primaryContainer.luminance()
                )
                assertTrue(
                    "Dark onPrimaryContainer should be brighter than primaryContainer",
                    dark.onPrimaryContainer.luminance() > dark.primaryContainer.luminance()
                )
            }
        }
    }

    @Test
    fun `monochrome palette produces neutral gray RGB channels`() {
        val scheme = MonetColorEngine.generateFromSeed(
            seedArgb = 0xFFD88C9A.toInt(),
            style = PaletteStyle.MONOCHROME,
            isDark = false
        )
        val primary = scheme.primary
        assertTrue(abs(primary.red - primary.green) < 0.02f)
        assertTrue(abs(primary.green - primary.blue) < 0.02f)
    }

    @Test
    fun `different seed colors produce distinct primary containers`() {
        val rose = MonetColorEngine.generateFromSeed(0xFFD88C9A.toInt(), PaletteStyle.PASTEL, isDark = false)
        val lime = MonetColorEngine.generateFromSeed(0xFFA7C957.toInt(), PaletteStyle.PASTEL, isDark = false)
        assertNotEquals(rose.primaryContainer.toArgb(), lime.primaryContainer.toArgb())
        assertEquals(
            MonetColorEngine.schemeSignature(rose, isDark = false),
            MonetColorEngine.schemeSignature(rose, isDark = false)
        )
    }
}
