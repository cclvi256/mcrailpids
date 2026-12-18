package cc.cclvi.mcrailpids.client

import cc.cclvi.mcrailpids.Header
import cc.cclvi.mcrailpids.Panel
import cc.cclvi.mcrailpids.Service
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal const val NAVY = 0x142237
internal const val WHITE = 0xffffff
internal const val MUTED = 0x536378
internal const val GREY = 0xa0aab6
internal const val GOLD = 0xffc329
private fun opaque(rgb: Int) = rgb or (0xff shl 24)

internal fun contrast(rgb: Int): Int {
    fun linear(channel: Int): Double {
        val c = (channel and 255) / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    val luminance = 0.2126 * linear(rgb shr 16) + 0.7152 * linear(rgb shr 8) + 0.0722 * linear(rgb)
    return if (luminance > 0.179) 0 else WHITE
}

object PassengerHud {
    fun draw(graphics: GuiGraphicsExtractor, panel: Panel, now: Long?) {
        val width = min(680, graphics.guiWidth() - 16)
        val height = min(max(76, width * 3 / 16), graphics.guiHeight() / 2 - 16)
        if (width < 96 || height < 36) return
        val pose = graphics.pose()
        pose.pushMatrix()
        pose.translate((graphics.guiWidth() - width) / 2f, 5f)
        Canvas(graphics, Minecraft.getInstance().font, width, height).draw(panel, now)
        pose.popMatrix()
    }
}

private class Canvas(
    private val g: GuiGraphicsExtractor, private val font: Font,
    private val width: Int, private val height: Int,
) {
    private val top = height * 11 / 45
    private val body = height - top
    private val divider = width * 9 / 32
    private val right = width - divider

    private fun box(x: Int, y: Int, w: Int, h: Int, colour: Int) =
        g.fill(x, y, x + w, y + h, opaque(colour))

    private fun label(text: String, x: Int, y: Int, w: Int, h: Int, colour: Int = NAVY,
                      bold: Boolean = false, wrap: Boolean = false, left: Boolean = false) {
        val component = Component.literal(text).withStyle { it.withBold(bold) }
        val available = w - 4
        val natural = font.width(component).coerceAtLeast(1)
        val maxScale = (h - 1f) / font.lineHeight
        // Find a two-line wrap before scaling. A long label must never
        // push a third row into the next cell.
        val lines = if (wrap && natural * maxScale > 2 * available) {
            val longestWord = text.split(' ').maxOf { word ->
                font.width(Component.literal(word).withStyle { it.withBold(bold) })
            }
            var low = maxOf(1, natural / 2, if (' ' in text) longestWord else 1)
            var high = natural
            while (low < high) {
                val mid = (low + high) / 2
                if (font.split(component, mid).size > 2) low = mid + 1 else high = mid
            }
            font.split(component, high)
        } else listOf(component.visualOrderText)
        val widest = lines.maxOfOrNull { font.width(it) } ?: return
        val scale = min(maxScale / lines.size, available.toFloat() / widest.coerceAtLeast(1))
        if (scale <= 0) return
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate(x + 2f, y + (h - lines.size * font.lineHeight * scale) / 2f + 0.5f)
        pose.scale(scale)
        lines.forEachIndexed { index, line ->
            val start = if (left) 0 else ((w - 4) / scale - font.width(line)).roundToInt() / 2
            g.text(font, line, start, index * font.lineHeight, opaque(colour), false)
        }
        pose.popMatrix()
    }

    fun draw(panel: Panel, now: Long?) {
        box(0, 0, width, height, WHITE)
        if (panel is Panel.Confirmed) {
            label(panel.station, 6, height / 6, width - 12, height / 3, bold = true, wrap = true)
            label("Platform ${panel.platform}", 6, height * 3 / 5, width - 12, height / 5, MUTED)
            return
        }
        val header = when (panel) {
            is Panel.Departure -> panel.header
            is Panel.Arrival -> panel.header
        }
        val route = (panel as? Panel.Departure)?.let { fit(it) }
        val stacked = panel is Panel.Arrival && (width < 300 || height < 68)
        val column = if ((route == null && panel is Panel.Departure) || stacked) width else divider
        box(0, 0, divider, top, header.line.colour)
        box(divider, 0, right, top, NAVY)
        label(header.line.name, 3, top / 6, divider - 6, top * 2 / 3, contrast(header.line.colour), true)
        label("Terminus: ${header.destination}", divider + 3, top / 6, right - 6, top * 2 / 3, WHITE, true)
        if (column < width) box(divider, top, 1, body, 0xd3dae3)
        val following = if (panel is Panel.Arrival) panel.following?.let { "Next Station: $it" } ?: "Terminus" else ""
        val reserved = if (stacked) body / 4 else 0
        details(panel, header, column, body - reserved)
        if (route != null) strip(route, now)
        if (panel is Panel.Arrival) {
            when {
                stacked -> label(following, 4, height - reserved, width - 8, reserved, bold = true)
                panel.following == null -> label("Terminus", divider, top + body / 3, right, body / 3, bold = true)
                else -> {
                    label("Next Station", divider, top + body / 5, right, body / 6, MUTED)
                    label(panel.following, divider + 6, top + body * 2 / 5, right - 12, body / 3, bold = true, wrap = true)
                }
            }
        }
    }

    private fun details(panel: Panel, header: Header, w: Int, h: Int) {
        val margin = max(3, w / 16)
        val space = w - 2 * margin
        val extra = if (header.transfers.isEmpty() || h < 54) 0 else h / 3
        val platform = if (panel is Panel.Arrival) h / 5 else 0
        val caption = min(h / 5, (h - extra - platform) / 3)
        val y = top + h / 16
        label(if (panel is Panel.Arrival) "Arrived at" else "Next Station",
            margin, y, space, caption, MUTED, left = true)
        label(panel.station, margin, y + caption, space, h - h / 8 - caption - extra - platform,
            bold = true, wrap = true, left = true)
        if (panel is Panel.Arrival) {
            label("Platform ${panel.platform}", margin, top + h - extra - platform - h / 16,
                space, platform, left = true)
        }
        if (extra > 0) transfers(header.transfers, margin, top + h - extra, space, extra)
    }

    private fun transfers(lines: List<Service>, x: Int, y: Int, w: Int, h: Int) {
        label("Interchange for", x, y, w, h * 2 / 5, MUTED, left = true)
        val count = min(lines.size, max(1, w / 40))
        val cell = w / count
        repeat(count) { i ->
            val line = lines[i]
            val name = if (i == count - 1 && count < lines.size) "${line.name} +${lines.size - count}" else line.name
            box(x + i * cell, y + h * 2 / 5, cell - 2, h / 2, line.colour)
            label(name, x + i * cell, y + h * 2 / 5, cell - 2, h / 2, contrast(line.colour))
        }
    }

    private fun fit(route: Panel.Departure): Panel.Departure? {
        fun fits(candidate: Panel.Departure): Boolean {
            val available = right / candidate.stops.size - 6
            return body >= 48 && available >= 36 && candidate.stops.indices.all { i ->
                val label = Component.literal(candidate.stops[i]).withStyle { it.withBold(i == candidate.highlight) }
                font.split(label, available).size <= 2
            }
        }
        return route.takeIf(::fits) ?: route.narrow().takeIf(::fits)
    }

    private fun strip(route: Panel.Departure, now: Long?) {
        val count = route.stops.size
        val cell = right / count
        fun centre(i: Int) = divider + (2 * i + 1) * right / (2 * count)
        val y = top + body * 7 / 20
        val radius = min(body / 9, cell / 9).coerceAtLeast(4)
        val half = min(radius - 1, max(2, body / 14))
        val colour = route.header.line.colour
        val start = centre(route.highlight - 1)
        val end = centre(route.highlight)
        box(centre(0), y - half, start - centre(0), 2 * half + 1, GREY)
        box(start, y - half, centre(count - 1) - start, 2 * half + 1, colour)
        arrows(start + radius + 1, end - radius * 3 / 2 - 1, y, half, now)
        route.stops.forEachIndexed { i, name ->
            val featured = i == route.highlight
            val past = i < route.highlight
            val x = centre(i)
            val r = if (featured) radius * 3 / 2 else radius
            disc(x, y, r, when { featured -> GOLD; past -> GREY; else -> colour })
            disc(x, y, r - max(2, radius / 3), if (featured) colour else WHITE)
            label(name, x - cell / 2, top + body * 11 / 20, cell, body * 7 / 20,
                if (past) MUTED else NAVY, featured, wrap = true)
        }
    }

    private fun disc(x: Int, y: Int, r: Int, colour: Int) {
        for (dy in -r..r) {
            val dx = sqrt((r * r - dy * dy).toDouble()).roundToInt()
            box(x - dx, y + dy, 2 * dx + 1, 1, colour)
        }
    }

    // A regular hexagon with its left triangle cut back to the centre.
    private fun arrows(left: Int, right: Int, y: Int, half: Int, now: Long?) {
        val side = min((2 * half / sqrt(3.0)).roundToInt(), (right - left) / 6)
        val arrowWidth = side + side / 2
        val pitch = 2 * side
        val groupWidth = 2 * pitch + arrowWidth
        val padding = min(arrowWidth, (right - left - groupWidth) / 4)
        val travel = right - left - groupWidth - 2 * padding
        val phase = if (now == null) 0.5 else (now % 1_500_000_000L) / 1_500_000_000.0
        val start = left + padding + (travel * phase).roundToInt()
        repeat(3) { index ->
            for (dy in -half..half) {
                val offset = ((half - abs(dy)) * (side / 2).toFloat() / half).roundToInt()
                box(start + index * pitch + offset, y + dy, side, 1, GOLD)
            }
        }
    }
}
