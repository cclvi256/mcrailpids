package cc.cclvi.mcrailpids

import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken

enum class Role { A, D }

data class Key(val station: String, val platform: String, val role: Role) {
    override fun toString() = "$station $role$platform"
}

private const val DEFAULT_COLOUR = 0x536378

data class Line(val id: String, val short: String, val name: String, val colour: Int = DEFAULT_COLOUR)
data class Stop(val id: String, val name: String, val platform: String) {
    fun key(role: Role) = Key(id, platform, role)
}

data class Route(val line: Line, val stops: List<Stop>) {
    override fun toString() = "${line.id} → ${stops.last().name} (${stops.last().id})"
}

data class Call(val route: Route, val index: Int) {
    val stop get() = route.stops[index]
    val next get() = route.stops.getOrNull(index + 1)
}

data class Network(val calls: Map<Key, Call>, val services: Map<String, Set<Line>>) {
    fun transfers(call: Call) = services.getValue(call.stop.id) - call.route.line
}

// Read objects before converting to maps so duplicate station/line IDs cannot disappear.
internal fun JsonReader.fields(read: (String) -> Unit) {
    beginObject()
    val seen = mutableSetOf<String>()
    while (hasNext()) {
        val name = nextName()
        require(name.isNotBlank() && seen.add(name)) { "Empty or duplicate field at $path" }
        read(name)
    }
    endObject()
}

internal fun JsonReader.label(): String {
    require(peek() == JsonToken.STRING) { "Expected a string at $path" }
    return nextString().also { require(it.isNotBlank()) { "Empty label at $path" } }
}

internal fun JsonReader.version() {
    require(peek() == JsonToken.NUMBER && nextString() == "1") { "Expected version 1 at $path" }
}

internal fun <T> JsonReader.array(item: () -> T): List<T> {
    beginArray()
    val items = buildList { while (hasNext()) add(item()) }
    endArray()
    return items
}

internal fun <T> parse(text: String, read: JsonReader.() -> T): T = JsonReader(text.reader()).use {
    it.strictness = Strictness.STRICT
    val result = it.read()
    require(it.peek() == JsonToken.END_DOCUMENT) { "Trailing JSON" }
    result
}

private data class Definition(val line: Line, val rows: List<List<String>>)

private fun JsonReader.definition(id: String): Definition {
    var short: String? = null
    var colour: Int? = null
    var name: String? = null
    var rows = emptyList<List<String>>()
    fields {
        when (it) {
            "short" -> short = label()
            "colour", "color" -> {
                require(colour == null) { "Specify only one of colour and color on $id" }
                val hex = label()
                require(hex.matches(Regex("#[0-9a-fA-F]{6}"))) { "Invalid colour at $path" }
                colour = hex.drop(1).toInt(16)
            }
            "name" -> name = label()
            "stops" -> rows = array { array { label() }.also { require(it.size == 3) { "Invalid row at $path" } } }
            else -> error("Unknown field $path")
        }
    }
    require(rows.size >= 2) { "Line $id needs at least two stops" }
    require(rows.distinctBy { it.first() }.size == rows.size) { "Repeated station on line $id" }
    return Definition(Line(id, requireNotNull(short) { "Missing short on $id" },
        requireNotNull(name) { "Missing name on $id" }, colour ?: DEFAULT_COLOUR), rows)
}

fun compileNetwork(text: String): Network = parse(text) {
    val stations = mutableMapOf<String, String>()
    val lines = mutableListOf<Definition>()
    var versioned = false
    fields {
        when (it) {
            "version" -> { version(); versioned = true }
            "stations" -> fields { id -> stations[id] = label() }
            "lines" -> fields { id -> lines += definition(id) }
            else -> error("Unknown field $path")
        }
    }
    require(versioned && lines.isNotEmpty()) { "Expected version and at least one line" }
    val calls = mutableMapOf<Key, Call>()
    val services = mutableMapOf<String, MutableSet<Line>>()
    for ((line, rows) in lines) {
        for (column in 1..2) {
            val ordered = if (column == 1) rows else rows.asReversed()
            val stops = ordered.map { row ->
                val id = row.first()
                services.getOrPut(id) { mutableSetOf() }.add(line)
                Stop(id, requireNotNull(stations[id]) { "Unknown station $id on ${line.id}" }, row[column])
            }
            val route = Route(line, stops)
            stops.forEachIndexed { index, stop ->
                fun register(role: Role) {
                    val key = stop.key(role)
                    val previous = calls.put(key, Call(route, index))
                    require(previous == null) { "Ambiguous $key on ${previous?.route} and $route" }
                }
                if (index > 0) register(Role.A)
                if (index < stops.lastIndex) register(Role.D)
            }
        }
    }
    Network(calls, services)
}
