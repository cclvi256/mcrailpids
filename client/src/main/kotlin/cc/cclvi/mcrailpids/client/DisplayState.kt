package cc.cclvi.mcrailpids.client

import cc.cclvi.mcrailpids.Mode
import cc.cclvi.mcrailpids.Panel

class DisplayState {
    var mode = Mode.CONTINUOUS
        set(value) {
            field = value
            if (value == Mode.OFF) clear()
        }
    private var panel: Panel? = null
    private var since = 0L

    fun show(value: Panel, now: Long) {
        if (mode == Mode.OFF) return
        panel = value
        since = now
    }

    fun clear() {
        panel = null
    }

    fun visible(now: Long): Panel? {
        if (mode == Mode.BRIEF && now - since >= 5_000_000_000L) clear()
        return panel
    }
}
