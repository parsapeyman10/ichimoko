package com.aurum.edge.ui

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class NavigationDestinationsTest {
    @Test fun `all pages remain reachable with no duplicate destinations`() {
        assertEquals(AurumTab.entries.toSet(), (quickTabs + moreTabs).toSet())
        assertTrue(quickTabs.intersect(moreTabs.toSet()).isEmpty())
        assertEquals(AurumTab.entries.size, quickTabs.size + moreTabs.size)
        assertTrue(AurumTab.Neural in quickTabs)
        assertTrue(AurumTab.Settings in moreTabs)
        assertTrue(AurumTab.Reports in moreTabs)
    }
}
