package cc.cclvi.mcrailpids

enum class Mode { CONTINUOUS, BRIEF, OFF }

const val MAX_LABEL = 128
const val MAX_TRANSFERS = 16

private fun String.checkLabel() {
    require(length <= MAX_LABEL && isNotBlank() && none { it.isISOControl() || it == '§' })
}

data class Service(val name: String, val colour: Int) {
    init {
        name.checkLabel()
        require(colour in 0..0xffffff)
    }
}

data class Header(val line: Service, val destination: String, val transfers: List<Service>) {
    init {
        destination.checkLabel()
        require(transfers.size <= MAX_TRANSFERS)
    }
}

sealed interface Panel {
    val station: String

    data class Departure(val header: Header, val stops: List<String>, val highlight: Int) : Panel {
        init {
            require(stops.size in 2..5 && highlight in 1..stops.lastIndex)
            stops.forEach { it.checkLabel() }
        }

        override val station get() = stops[highlight]

        fun narrow(): Departure {
            if (stops.size <= 3) return this
            val start = (highlight - 1).coerceIn(0, stops.size - 3)
            return copy(stops = stops.subList(start, start + 3), highlight = highlight - start)
        }
    }

    data class Arrival(
        val header: Header, override val station: String, val platform: String,
        val following: String?, // null explicitly denotes the terminus
    ) : Panel {
        init {
            station.checkLabel()
            platform.checkLabel()
            following?.checkLabel()
        }
    }

    data class Confirmed(override val station: String, val platform: String) : Panel {
        init {
            station.checkLabel()
            platform.checkLabel()
        }
    }
}
