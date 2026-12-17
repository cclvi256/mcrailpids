package io.github.cclvi256.mcrailpids

enum class Screen { DEPARTURE, ARRIVAL, CONFIRMED }

data class Snapshot(
    val screen: Screen,
    val station: Stop,
    val line: Line? = null,
    val destination: Stop? = null,
    val transfers: Set<Line> = emptySet(),
    val remaining: List<Stop> = emptyList(),
    val window: List<Stop> = emptyList(),
    val highlight: Int? = null,
) {
    val terminus get() = screen == Screen.ARRIVAL && remaining.isEmpty()
}

class Journey {
    private var last: Key? = null
    private var expected: Key? = null
    var snapshot: Snapshot? = null
        private set

    fun cross(network: Network, key: Key): Snapshot? {
        if (key == last) return null
        val call = network.calls.getValue(key)
        val stops = call.route.stops
        val result = when {
            key.role == Role.D -> {
                val index = call.index + 1
                val width = minOf(5, stops.size)
                val start = (index - width / 2).coerceIn(0, stops.size - width)
                expected = stops[index].key(Role.A)
                Snapshot(Screen.DEPARTURE, stops[index], call.route.line, stops.last(),
                    network.transfers(Call(call.route, index)), stops.drop(index),
                    stops.subList(start, start + width), index - start)
            }
            key == expected -> {
                expected = null
                Snapshot(Screen.ARRIVAL, call.stop, call.route.line, stops.last(),
                    network.transfers(call), stops.drop(call.index + 1))
            }
            snapshot?.line != null -> {
                expected = null
                Snapshot(Screen.CONFIRMED, call.stop)
            }
            else -> return null
        }
        last = key
        snapshot = result
        return result
    }
}
