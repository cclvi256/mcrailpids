package cc.cclvi.mcrailpids

import kotlin.test.*

class DeliveryTest {
    @Test fun muteWinsOverEveryMode() {
        assertEquals(Pathway.BAR, pathway(false, null))
        assertEquals(Pathway.SILENT, pathway(true, null))
        for (mode in Mode.entries) {
            assertEquals(Pathway.SILENT, pathway(true, mode))
            assertEquals(if (mode == Mode.OFF) Pathway.SILENT else Pathway.PANEL, pathway(false, mode))
        }
    }

    @Test fun negotiateAndClearOnce() {
        val messages = mutableListOf<Display>()
        val connection = CompanionConnection { messages.add(it) }
        assertNull(connection.mode)
        assertTrue(connection.prefer(Mode.BRIEF))
        assertFalse(connection.prefer(Mode.BRIEF))
        val panel = Panel.Confirmed("Station", "03")
        connection.show(panel)
        connection.clear()
        connection.clear()
        assertEquals(listOf(Display.Request, Display.Show(panel), Display.Clear), messages)
    }
}
