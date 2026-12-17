package io.github.cclvi256.mcrailpids

import kotlin.test.*

class AnnouncementsTest {
    @Test fun pilotMessages() {
        val n = compileNetwork(sample)
        val rider = Journey()
        val departure = rider.cross(n, redstone)!!
        assertEquals("7 · Next Zombified Piglin Farm", departure.actionBar())
        assertContains(departure.recap(), "[Zombified Piglin Farm]")
        assertContains(departure.recap(), "Line 7 → Fortress Portal")
        val arrival = rider.cross(n, farm)!!
        assertEquals("Zombified Piglin Farm · P4", arrival.actionBar())
        assertContains(arrival.recap(), "Next Central Railway Station")
        assertTrue(arrival.routeText().startsWith("Central Railway Station"))
        assertEquals("Fortress Portal · P1", rider.cross(n, fortress)!!.recap())
        rider.cross(n, Key("mansion", "4", Role.D))
        assertEquals("Fortress Portal · P1 · Terminus", rider.cross(n, fortress)!!.actionBar())
    }
}
