package io.github.cclvi256.mcrailpids

import com.google.gson.GsonBuilder
import com.google.gson.stream.JsonToken
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlin.io.path.*

data class Position(val dimension: String, val x: Int, val y: Int, val z: Int) {
    override fun toString() = "$dimension $x $y $z"
}

data class Marker(val position: Position, val key: Key, val editor: String) {
    override fun toString() = "$key at $position by $editor"
}

private fun readMarkers(text: String): List<Marker> = parse(text) {
    var versioned = false
    var rows: List<Marker>? = null
    fun coordinate(): Int {
        require(peek() == JsonToken.NUMBER) { "Invalid coordinate at $path" }
        return nextInt()
    }
    fields { field ->
        when (field) {
            "version" -> { version(); versioned = true }
            "markers" -> rows = array {
                beginArray()
                val position = Position(label(), coordinate(), coordinate(), coordinate())
                val key = Key(label(), label(), Role.valueOf(label()))
                val marker = Marker(position, key, label())
                endArray()
                marker
            }
            else -> error("Unknown marker field $path")
        }
    }
    require(versioned) { "Missing marker version" }
    requireNotNull(rows) { "Missing markers" }
}

private fun Path.replaceAtomically(text: String) {
    val temp = Files.createTempFile(parent, "mcrailpids", ".tmp")
    try {
        temp.writeText(text)
        Files.move(temp, this, ATOMIC_MOVE, REPLACE_EXISTING)
    } finally {
        temp.deleteIfExists()
    }
}

// Server thread only. Publish the new indexes only after the replacement succeeds.
class Registry(private val directory: Path) {
    private val networkFile = directory.resolve("network.json")
    private val markerFile = directory.resolve("markers.json")
    private var positions = emptyMap<Position, Marker>()
    private var keys = emptyMap<Key, Marker>()
    lateinit var network: Network
        private set

    init {
        directory.createDirectories()
        if (networkFile.notExists()) {
            networkFile.replaceAtomically(javaClass.getResource("/line-7.json")!!.readText())
        }
        val rows = if (markerFile.notExists()) emptyList() else readMarkers(markerFile.readText())
        positions = rows.associateBy { it.position }
        keys = rows.associateBy { it.key }
        require(positions.size == rows.size && keys.size == rows.size) { "Duplicate registration in $markerFile" }
        reload()
    }

    operator fun get(position: Position) = positions[position]
    operator fun get(key: Key) = keys[key]

    fun reload() {
        val candidate = compileNetwork(networkFile.readText())
        val orphan = keys.keys.firstOrNull { it !in candidate.calls }
        require(orphan == null) { "Reload would orphan ${keys[orphan]}" }
        network = candidate
    }

    fun mark(marker: Marker): Marker {
        require(marker.key in network.calls) { "Unknown marker ${marker.key}" }
        positions[marker.position]?.let {
            require(it.key == marker.key) { "Already registered: $it" }
            return it
        }
        require(marker.key !in keys) { "Already registered: ${keys[marker.key]}" }
        save(positions + (marker.position to marker))
        return marker
    }

    fun unmark(position: Position): Marker {
        val old = requireNotNull(positions[position]) { "Unmarked at $position" }
        save(positions - position)
        return old
    }

    private fun save(updated: Map<Position, Marker>) {
        val rows = updated.values.map { (pos, key, editor) ->
            listOf(pos.dimension, pos.x, pos.y, pos.z, key.station, key.platform, key.role.name, editor)
        }
        val json = GsonBuilder().setPrettyPrinting().create()
        markerFile.replaceAtomically(json.toJson(mapOf("version" to 1, "markers" to rows)))
        positions = updated
        keys = updated.values.associateBy { it.key }
    }
}
