package com.vocabforge.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class TopLevelDestinationTest {
    @Test
    fun hasFiveDestinationsWithDistinctRoutes() {
        val destinations = TopLevelDestination.entries
        assertEquals(5, destinations.size)
        assertEquals(5, destinations.map { it.route }.toSet().size)
    }

    @Test
    fun startsOnHome() {
        assertEquals("home", TopLevelDestination.startRoute)
    }
}
