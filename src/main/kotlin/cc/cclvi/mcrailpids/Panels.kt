package cc.cclvi.mcrailpids

private fun Line.service() = Service(name, colour)

// Existing networks can contain labels or lists beyond the wire limits.
fun Snapshot.panelOrNull(): Panel? = try {
    when (screen) {
        Screen.CONFIRMED -> Panel.Confirmed(station.name, station.platform)
        Screen.DEPARTURE, Screen.ARRIVAL -> {
            require(transfers.size <= MAX_TRANSFERS)
            val header = Header(line!!.service(), destination!!.name, transfers.map { it.service() })
            if (screen == Screen.DEPARTURE) {
                Panel.Departure(header, window.map { it.name }, highlight!!)
            } else {
                Panel.Arrival(header, station.name, station.platform, remaining.firstOrNull()?.name)
            }
        }
    }
} catch (_: IllegalArgumentException) {
    null
}
