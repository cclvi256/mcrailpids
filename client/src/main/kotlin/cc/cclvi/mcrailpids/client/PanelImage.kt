package cc.cclvi.mcrailpids.client

import cc.cclvi.mcrailpids.Header
import cc.cclvi.mcrailpids.Panel
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.math.min
import kotlin.math.ceil
import kotlin.math.sqrt

internal data class ImageSpec(val panel: Panel, val width: Int, val height: Int, val narrow: Boolean)
internal data class Arrows(val left: Int, val right: Int, val top: Int, val width: Int, val height: Int)
internal data class PanelImage(val png: ByteArray, val arrows: Arrows?)

// The bottom row is a transparent sprite. Moving it never repaints the text.
internal fun ImageSpec.paint(): PanelImage {
    val spriteHeight = (height / 16).coerceAtLeast(5)
    val image = BufferedImage(width, height + spriteHeight, BufferedImage.TYPE_INT_ARGB)
    val graphics = image.createGraphics()
    val arrows = try {
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
        ImagePainter(graphics, this).paint(spriteHeight)
    } finally {
        graphics.dispose()
    }
    val stream = ByteArrayOutputStream()
    check(ImageIO.write(image, "png", stream))
    return PanelImage(stream.toByteArray(), arrows)
}

private class ImagePainter(private val g: Graphics2D, private val spec: ImageSpec) {
    private val w = spec.width
    private val h = spec.height
    private val divider = w * 9 / 32
    private val top = h * 11 / 45
    private val body = h - top
    private val right = w - divider

    private fun box(x: Int, y: Int, width: Int, height: Int, colour: Int) {
        g.color = Color(colour)
        g.fillRect(x, y, width, height)
    }

    // Fit to the actual glyph advances. Prefer a balanced break between words.
    private fun text(value: String, x: Int, y: Int, width: Int, height: Int, size: Double,
                     colour: Int = NAVY, bold: Boolean = false, left: Boolean = false, wrap: Boolean = false) {
        val font = Font(Font.SANS_SERIF, if (bold) Font.BOLD else Font.PLAIN, 100)
        fun measure(s: String) = font.getStringBounds(s, g.fontRenderContext).width.coerceAtLeast(1.0)
        val full = measure(value)
        val split = if (wrap && full * size > width * 100) {
            value.indices.filter { value[it] == ' ' && it > 0 && it < value.lastIndex }
                .minByOrNull { maxOf(measure(value.take(it)), measure(value.drop(it + 1))) }
        } else null
        val lines = if (split == null) listOf(value) else listOf(value.take(split), value.drop(split + 1))
        val fitted = minOf(size, width * 100.0 / lines.maxOf(::measure), height / (1.22 * lines.size))
        g.font = font.deriveFont(fitted.toFloat())
        g.color = Color(colour)
        val metrics = g.font.getLineMetrics(value, g.fontRenderContext)
        val baseline = y + (height - metrics.height * lines.size) / 2 + metrics.ascent
        lines.forEachIndexed { index, line ->
            val start = if (left) x.toFloat() else x + (width - measure(line) * fitted / 100).toFloat() / 2
            g.drawString(line, start, baseline + index * metrics.height)
        }
    }

    fun paint(spriteHeight: Int): Arrows? {
        val panel = spec.panel
        box(0, 0, w, h, WHITE)
        if (panel is Panel.Confirmed) {
            text(panel.station, 8, h / 12, w - 16, h / 2, h * .22, bold = true, wrap = true)
            text("Platform ${panel.platform}", 8, h * 3 / 5, w - 16, h / 4, h * .14, MUTED)
            return null
        }
        val header = when (panel) {
            is Panel.Departure -> panel.header
            is Panel.Arrival -> panel.header
        }
        val line = header.line
        box(0, 0, divider, top, line.colour)
        box(divider, 0, right, top, NAVY)
        box(divider, top, maxOf(1, h / 120), body, 0xd3dae3)
        text(line.name, 6, 0, divider - 12, top, h * .125, contrast(line.colour), true)
        text("Terminus: ${header.destination}", divider + 6, 0, right - 12, top, h * .125, WHITE, true)
        details(panel, header)
        if (panel is Panel.Arrival) {
            val next = panel.following
            if (next != null) {
                text("Next Station", divider, top + body / 6, right, body / 4, h * .1, MUTED)
            }
            text(next ?: "Terminus", divider + 12, top + if (next == null) body / 4 else body * 2 / 5,
                right - 24, body / 2, h * .19, bold = true, wrap = true)
            return null
        }
        check(panel is Panel.Departure)
        return strip(if (spec.narrow) panel.narrow() else panel, spriteHeight)
    }

    private fun details(panel: Panel, header: Header) {
        val margin = divider / 15
        val width = divider - margin * 2
        val arrival = panel is Panel.Arrival
        val transfers = header.transfers
        val extra = if (transfers.isEmpty()) 0 else body * 3 / 10
        val platform = if (arrival) body / 6 else 0
        val caption = body / 6
        val start = top + (body - extra - platform) / 12
        text(if (arrival) "Arrived at" else "Next Station", margin, start, width, caption,
            h * .085, MUTED, left = true)
        val bottom = h - extra - platform - body / 20
        text(panel.station, margin, start + caption, width, bottom - start - caption,
            h * .155, bold = true, left = true, wrap = true)
        if (panel is Panel.Arrival) {
            text("Platform ${panel.platform}", margin, bottom, width, platform, h * .095, left = true)
        }
        if (transfers.isEmpty()) return
        text("Interchange for", margin, h - extra, width, extra * 2 / 5, h * .065, MUTED, left = true)
        val count = min(transfers.size, maxOf(1, width / 60))
        val cell = width / count
        repeat(count) { i ->
            val service = transfers[i]
            val label = if (i == count - 1 && count < transfers.size) {
                "${service.name} +${transfers.size - count}"
            } else service.name
            val x = margin + i * cell
            val y = h - extra * 3 / 5
            g.color = Color(service.colour)
            g.fillRoundRect(x, y, cell - 3, extra / 2, h / 24, h / 24)
            text(label, x + 3, y, cell - 9, extra / 2, h * .08, contrast(service.colour), true)
        }
    }

    private fun strip(route: Panel.Departure, thickness: Int): Arrows {
        val cell = right / route.stops.size
        fun centre(i: Int) = divider + (2 * i + 1) * right / (route.stops.size * 2)
        val colour = route.header.line.colour
        val y = top + body * 7 / 20
        val start = centre(route.highlight - 1)
        val end = centre(route.highlight)
        val radius = min(h / 21, cell / 10)
        val featuredRadius = radius * 3 / 2
        val band = y - thickness / 2
        box(centre(0), band, start - centre(0), thickness, GREY)
        box(start, band, centre(route.stops.lastIndex) - start, thickness, colour)
        route.stops.forEachIndexed { i, stop ->
            val featured = i == route.highlight
            val past = i < route.highlight
            val x = centre(i)
            fun disc(r: Int, rgb: Int) {
                g.color = Color(rgb)
                g.fill(Ellipse2D.Double((x - r).toDouble(), (y - r).toDouble(), r * 2.0, r * 2.0))
            }
            val r = if (featured) featuredRadius else radius
            disc(r, when { featured -> GOLD; past -> GREY; else -> colour })
            disc(r - maxOf(1, h / 48), if (featured) colour else WHITE)
            text(stop, x - cell / 2 + 3, top + body / 2, cell - 6, body * 2 / 5,
                h * .084, if (past) MUTED else NAVY, featured, wrap = true)
        }

        val left = start + radius + 2
        val rightEdge = end - featuredRadius - 2
        // The complete hexagons touch tip to tip. Omit their trailing
        // triangles, leaving a notch half a side deep in each chevron.
        val side = min(thickness / sqrt(3.0), (rightEdge - left) / 6.0)
        val middle = h + thickness / 2.0
        g.color = Color(GOLD)
        repeat(3) { i ->
            val x = i * 2 * side
            val path = Path2D.Double()
            path.moveTo(x, h.toDouble())
            path.lineTo(x + side, h.toDouble())
            path.lineTo(x + 1.5 * side, middle)
            path.lineTo(x + side, h + thickness.toDouble())
            path.lineTo(x, h + thickness.toDouble())
            path.lineTo(x + side / 2, middle)
            path.closePath()
            g.fill(path)
        }
        return Arrows(left, rightEdge, band, ceil(5.5 * side).toInt(), thickness)
    }
}
