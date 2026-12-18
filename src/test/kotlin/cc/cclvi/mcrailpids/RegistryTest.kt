package cc.cclvi.mcrailpids

import java.nio.file.Path
import kotlin.io.path.*
import kotlin.test.*
import org.junit.jupiter.api.io.TempDir

class RegistryTest {
    @TempDir lateinit var dir: Path
    private val pos = Position("minecraft:overworld", -3, 70, 5)
    private val marker = Marker(pos, redstone, "builder")

    @Test fun editsSurviveRestart() {
        val registry = Registry(dir)
        assertNull(registry[farm])
        registry.mark(marker)
        assertEquals(marker, registry.mark(marker.copy(editor = "other")))
        assertFails { registry.mark(marker.copy(key = farm)) }
        val nether = pos.copy(dimension = "minecraft:the_nether")
        assertFails { registry.mark(marker.copy(position = nether)) }
        registry.mark(Marker(nether, farm, "builder"))
        val restarted = Registry(dir)
        assertEquals(marker, restarted[redstone])
        assertEquals(marker, restarted.unmark(pos))
        assertNull(Registry(dir)[pos])
        assertEquals(farm, Registry(dir)[nether]?.key)
    }

    @Test fun reloadValidatesBeforePublishing() {
        val registry = Registry(dir)
        registry.mark(marker)
        val old = registry.network
        val path = dir.resolve("network.json")
        for (bad in listOf("{", sample.replace("#5EB6E4", "#oops"), sample.replace("\"3\", \"2\"", "\"8\", \"2\""))) {
            path.writeText(bad)
            assertFails { registry.reload() }
            assertSame(old, registry.network)
            assertEquals(marker, registry[pos])
        }
        path.writeText(sample.replace("Iron Town", "New Town"))
        registry.reload()
        assertEquals("New Town", registry.network.calls.getValue(redstone).route.stops.first().name)
    }

    @Test fun failedReplacementDoesNotPublish() {
        val registry = Registry(dir)
        dir.resolve("markers.json").createDirectory()
        assertFails { registry.mark(marker) }
        assertNull(registry[pos])
        assertNull(registry[redstone])
        assertFails { Registry(dir) }
    }
}
