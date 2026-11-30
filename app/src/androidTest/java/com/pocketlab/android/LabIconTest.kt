package com.pocketlab.android

import androidx.compose.ui.graphics.vector.PathParser
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pocketlab.domain.Instrument
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LabIconTest {
    @Test fun allSymbolsParseAndFitViewport() {
        for (symbol in LabSymbol.entries) {
            val bounds = PathParser().parsePathString(symbol.path).toPath().getBounds()
            assertTrue(symbol.name, bounds.width > 0f && bounds.height > 0f)
            assertTrue(symbol.name, bounds.left >= -0.1f && bounds.top >= -0.1f &&
                bounds.right <= 24.1f && bounds.bottom <= 24.1f)
        }
    }

    @Test fun scientificToolsAndSensorsHaveDistinctSymbols() {
        val science = scienceToolLabels.indices.map(::scienceSymbol)
        assertEquals(science.size, science.toSet().size)
        val instruments = Instrument.entries.map { it.labSymbol() }
        assertEquals(instruments.size, instruments.toSet().size)
    }
}
