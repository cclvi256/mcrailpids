package io.github.cclvi256.mcrailpids

import kotlin.test.*

class JourneyTest {
    private val network = compileNetwork(sample)
    private val journey = Journey()
    private fun cross(key: Key) = journey.cross(network, key)

    @Test fun pilot() {
        assertNull(cross(farm))
        val next = cross(redstone)!!
        assertEquals("Zombified Piglin Farm", next.station.name)
        assertEquals("Fortress Portal", next.destination!!.name)
        assertEquals(next.station, next.window[next.highlight!!])
        assertEquals(5, next.window.size)
        assertNull(cross(redstone))
        val arrival = cross(farm)!!
        assertEquals("4", arrival.station.platform)
        assertEquals("Central Railway Station", arrival.remaining.first().name)
        assertNull(cross(farm))
        assertSame(arrival, journey.snapshot)
        assertEquals("Central Railway Station", cross(farm.copy(role = Role.D))!!.station.name)
    }

    @Test fun missedAndUnexpectedArrival() {
        cross(redstone)
        assertEquals("Paper Factory", cross(redstone.copy(platform = "2"))!!.station.name)
        assertEquals(Snapshot(Screen.CONFIRMED, network.calls.getValue(farm).stop), cross(farm))
        assertNull(cross(fortress))
        assertNotNull(cross(redstone))
        cross(farm)
        assertEquals(Screen.CONFIRMED, cross(fortress)!!.screen)
    }

    @Test fun turnaround() {
        cross(Key("mansion", "4", Role.D))
        assertTrue(cross(fortress)!!.terminus)
        assertEquals("Iron Town", cross(fortress.copy(platform = "4", role = Role.D))!!.destination!!.name)
    }
}
