package cc.cclvi.mcrailpids

import io.netty.buffer.Unpooled
import net.minecraft.network.FriendlyByteBuf
import kotlin.test.*

class PanelTest {
    private val network = compileNetwork(sample)
    private val ride = Journey()
    private val departure = ride.cross(network, redstone)!!
    private val panel = departure.panelOrNull() as Panel.Departure

    @Test fun travelOrder() {
        assertEquals(2, panel.highlight)
        assertEquals("Zombified Piglin Farm", panel.station)
        assertEquals("Fortress Portal", panel.header.destination)
        for (h in 1..4) {
            val clipped = panel.copy(highlight = h).narrow()
            assertEquals(3, clipped.stops.size)
            assertEquals(panel.stops[h], clipped.station)
            assertEquals(panel.stops[h - 1], clipped.stops[clipped.highlight - 1])
        }
        val pair = panel.copy(stops = panel.stops.take(2), highlight = 1)
        assertEquals(pair, pair.narrow())
        val arrival = ride.cross(network, farm)!!.panelOrNull() as Panel.Arrival
        assertEquals("4", arrival.platform)
        assertEquals("Central Railway Station", arrival.following)
        assertEquals(Panel.Confirmed("Fortress Portal", "1"), ride.cross(network, fortress)!!.panelOrNull())
        ride.cross(network, Key("mansion", "4", Role.D))
        assertNull((ride.cross(network, fortress)!!.panelOrNull() as Panel.Arrival).following)
    }

    @Test fun limits() {
        assertFails { panel.copy(highlight = 0) }
        assertFails { panel.copy(highlight = 5) }
        assertFails { panel.copy(stops = panel.stops + "Extra") }
        assertNull(departure.copy(transfers = setOf(Line("a", "a", "x".repeat(129)))).panelOrNull())
        assertNull(departure.copy(transfers = (1..17).map { Line("$it", "a", "a") }.toSet()).panelOrNull())
    }

    @Test fun wire() {
        val buf = FriendlyByteBuf(Unpooled.buffer())
        try {
            val header = panel.header.copy(transfers = listOf(Service("Other", 0xabcdef)))
            for (msg in listOf(Display.Request, Display.Clear, Display.Show(panel),
                Display.Show(Panel.Arrival(header, "Farm", "03", "Next")),
                Display.Show(Panel.Arrival(header, "End", "A", null)),
                Display.Show(Panel.Confirmed("Station", "A")))) {
                Display.CODEC.encode(buf, msg)
                assertEquals(msg, Display.CODEC.decode(buf))
                assertFalse(buf.isReadable)
            }
            for (mode in Mode.entries) {
                Preference.CODEC.encode(buf, Preference(mode))
                assertEquals(mode, Preference.CODEC.decode(buf).mode)
            }
            buf.writeByte(3)
            assertFails { Preference.CODEC.decode(buf) }
            buf.writeByte(5)
            assertFails { Display.CODEC.decode(buf) }
        } finally {
            buf.release()
        }
    }
}
