package cc.cclvi.mcrailpids.client

import cc.cclvi.mcrailpids.Panel
import com.mojang.blaze3d.platform.NativeImage
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.resources.Identifier
import org.slf4j.LoggerFactory
import java.util.concurrent.CompletableFuture
import kotlin.math.roundToInt

internal object ModernHud {
    private val id = Identifier.fromNamespaceAndPath("mcrailpids", "modern")
    private val logger = LoggerFactory.getLogger("mcrailpids_client")
    private var current: ImageSpec? = null
    private var arrows: Arrows? = null
    private var pending: CompletableFuture<PanelImage>? = null
    private var failed = false

    fun clear() {
        if (current != null) Minecraft.getInstance().textureManager.release(id)
        current = null
        pending = null
        arrows = null
    }

    // Only the client thread owns GPU resources. Discard obsolete results
    // when the panel, world or window changes during rasterization.
    fun update(client: Minecraft, panel: Panel?) {
        if (panel == null || failed) return clear()
        val window = client.window
        val scale = window.guiScale
        val width = minOf(680, window.guiScaledWidth - 16)
        val height = minOf(maxOf(76, width * 3 / 16), window.guiScaledHeight / 2 - 16)
        if (width < 240 || height < 68) return clear()
        val factor = minOf(scale.toDouble(), 2048.0 / width)
        val spec = ImageSpec(panel, (width * factor).roundToInt(), (height * factor).roundToInt(), width < 540)
        if (spec != current) {
            clear()
            current = spec
            pending = CompletableFuture.supplyAsync { spec.paint() }
        }
        val task = pending ?: return
        if (!task.isDone) return
        try {
            val result = task.join()
            val texture = DynamicTexture({ "MCRailPIDS panel" }, NativeImage.read(result.png))
            client.textureManager.register(id, texture)
            arrows = result.arrows
            pending = null
        } catch (e: Exception) {
            logger.warn("Cannot render PIDS image, using vanilla style", e)
            failed = true
            clear()
        }
    }

    fun draw(g: GuiGraphicsExtractor, panel: Panel, now: Long?) {
        val spec = current ?: return PassengerHud.draw(g, panel, now)
        if (pending != null || spec.panel != panel) return
        val width = minOf(680, g.guiWidth() - 16)
        val height = minOf(maxOf(76, width * 3 / 16), g.guiHeight() / 2 - 16)
        val atlasHeight = spec.height + (spec.height / 16).coerceAtLeast(5)
        val pose = g.pose()
        pose.pushMatrix()
        pose.translate((g.guiWidth() - width) / 2f, 5f)
        pose.scale(width.toFloat() / spec.width, height.toFloat() / spec.height)
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, spec.width, spec.height, spec.width, atlasHeight)
        arrows?.let {
            val phase = if (now == null) .5 else Math.floorMod(now, 1_500_000_000L) / 1_500_000_000.0
            val offset = (it.right - it.left - it.width) * phase
            pose.translate(offset.toFloat(), 0f)
            g.blit(RenderPipelines.GUI_TEXTURED, id, it.left, it.top, 0f, spec.height.toFloat(),
                it.width, it.height, spec.width, atlasHeight)
        }
        pose.popMatrix()
    }
}
