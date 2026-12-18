package cc.cclvi.mcrailpids.client

import cc.cclvi.mcrailpids.Header
import cc.cclvi.mcrailpids.Panel
import cc.cclvi.mcrailpids.Service
import javax.imageio.ImageIO
import kotlin.math.sqrt
import kotlin.test.*

class PanelImageTest {
    private val header = Header(Service("Line 7", 0x5eb6e4), "Fortress Portal", emptyList())
    private val route = Panel.Departure(header, listOf("Paper Factory", "Redstone Hi-Tech Park",
        "Zombified Piglin Farm", "Central Railway Station", "Diamond Plain"), 2)

    @Test fun pngContainsThreeSeparateTransparentChevrons() {
        for (narrow in listOf(false, true)) {
            val result = ImageSpec(route, 960, 180, narrow).paint()
            val image = ImageIO.read(result.png.inputStream())
            val arrows = assertNotNull(result.arrows)
            assertTrue(arrows.left + arrows.width < arrows.right)
            val row = (0 until image.width).map { image.getRGB(it, 180 + arrows.height / 2) ushr 24 > 128 }
            val tips = row.indices.drop(1).filter { row[it - 1] && !row[it] }
            assertEquals(3, tips.size)
            val side = arrows.height / sqrt(3.0)
            for ((first, second) in tips.zipWithNext()) {
                assertEquals(2 * side, (second - first).toDouble(), 1.0)
            }
            assertEquals(5.5 * side, arrows.width.toDouble(), 1.0)
            assertEquals(header.line.colour, image.getRGB(4, 4) and 0xffffff)
        }
    }

    @Test fun stationScreensHaveNoArrows() {
        for (panel in listOf(Panel.Confirmed("Farm", "03"), Panel.Arrival(header, "Farm", "4", "Next"),
            Panel.Arrival(header, "End", "A", null))) {
            val result = ImageSpec(panel, 640, 120, false).paint()
            assertNull(result.arrows)
            val image = ImageIO.read(result.png.inputStream())
            val expected = if (panel is Panel.Confirmed) WHITE else header.line.colour
            assertEquals(expected, image.getRGB(2, 2) and 0xffffff)
        }
    }
}
