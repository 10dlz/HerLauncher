package com.herlauncher.app

import com.herlauncher.app.model.GlassDockSettings
import com.herlauncher.app.model.GlassStyle
import com.herlauncher.app.model.IconShape
import com.herlauncher.app.model.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassAndShapeModelTest {

    @Test
    fun `crystal liquid glass defaults preserve two-glass and chromatic settings`() {
        val defaults = GlassDockSettings()
        assertTrue(defaults.enabled)
        assertEquals(GlassStyle.LIQUID, defaults.style)
        assertTrue(defaults.twoGlassEnabled)
        assertTrue(defaults.chromaticDispersion > 0.5f)
        assertTrue(defaults.opacity < 0.35f)
        assertTrue(defaults.refractionStrength > 0.7f)
    }

    @Test
    fun `expressive scalloped shape is available in icon shapes`() {
        val names = IconShape.entries.map { it.name }
        assertTrue(names.contains("SCALLOPED"))
        assertTrue(LauncherSettings().glassDock.twoGlassEnabled)
    }
}
