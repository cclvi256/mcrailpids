package cc.cclvi.mcrailpids.client

import cc.cclvi.mcrailpids.Mode
import cc.cclvi.mcrailpids.Panel
import kotlin.test.*

class DisplayStateTest {
    private val first = Panel.Confirmed("Farm", "4")
    private val second = Panel.Confirmed("Park", "3")

    @Test fun briefRestartsOnUpdate() {
        val state = DisplayState()
        state.mode = Mode.BRIEF
        state.show(first, 0)
        state.show(second, 4_000_000_000)
        assertEquals(second, state.visible(8_999_999_999))
        assertNull(state.visible(9_000_000_000))
        state.mode = Mode.CONTINUOUS
        assertNull(state.visible(9_000_000_001))
    }

    @Test fun clearingAndOptOutDiscardOldPanels() {
        val state = DisplayState()
        state.show(first, 0)
        assertEquals(first, state.visible(30_000_000_000))
        state.mode = Mode.OFF
        state.show(second, 0)
        state.mode = Mode.CONTINUOUS
        assertNull(state.visible(0))
        state.show(first, 0)
        state.clear()
        assertNull(state.visible(0))
    }
}
