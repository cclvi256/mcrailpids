package cc.cclvi.mcrailpids

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier

// Version the channels so incompatible peers never decode one another's packets.
private fun <T : CustomPacketPayload> channel(path: String) =
    CustomPacketPayload.Type<T>(Identifier.fromNamespaceAndPath("mcrailpids", "v1/$path"))

data class Preference(val mode: Mode) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = channel<Preference>("preference")
        val CODEC = StreamCodec.of<FriendlyByteBuf, Preference>(
            { buf, value -> buf.writeByte(value.mode.ordinal) },
            { buf -> Preference(Mode.entries[buf.count(Mode.entries.lastIndex)]) }
        )
    }
}

sealed interface Display : CustomPacketPayload {
    override fun type() = TYPE
    data object Request : Display
    data object Clear : Display
    data class Show(val panel: Panel) : Display

    companion object {
        val TYPE = channel<Display>("display")
        val CODEC = StreamCodec.of<FriendlyByteBuf, Display>(
            { buf, value -> buf.writeDisplay(value) }, { it.readDisplay() }
        )
    }
}

fun registerProtocol() {
    PayloadTypeRegistry.clientboundPlay().register(Display.TYPE, Display.CODEC)
    PayloadTypeRegistry.serverboundPlay().register(Preference.TYPE, Preference.CODEC)
}

private fun FriendlyByteBuf.count(max: Int) = readUnsignedByte().toInt().also { require(it <= max) }
private fun FriendlyByteBuf.label() = readUtf(MAX_LABEL)
private fun FriendlyByteBuf.service() = Service(label(), readInt())
private fun FriendlyByteBuf.header() = Header(service(), label(), List(count(MAX_TRANSFERS)) { service() })

private fun FriendlyByteBuf.readDisplay(): Display = when (count(4)) {
    0 -> Display.Request
    1 -> Display.Clear
    2 -> Display.Show(Panel.Departure(header(), List(count(5)) { label() }, count(4)))
    3 -> Display.Show(Panel.Arrival(header(), label(), label(), if (count(1) == 1) label() else null))
    else -> Display.Show(Panel.Confirmed(label(), label()))
}

private fun FriendlyByteBuf.writeService(service: Service) {
    writeUtf(service.name, MAX_LABEL)
    writeInt(service.colour)
}

private fun FriendlyByteBuf.writeHeader(header: Header) {
    writeService(header.line)
    writeUtf(header.destination, MAX_LABEL)
    writeByte(header.transfers.size)
    header.transfers.forEach { writeService(it) }
}

private fun FriendlyByteBuf.writeDisplay(value: Display) {
    when (value) {
        Display.Request -> writeByte(0)
        Display.Clear -> writeByte(1)
        is Display.Show -> when (val panel = value.panel) {
            is Panel.Departure -> {
                writeByte(2)
                writeHeader(panel.header)
                writeByte(panel.stops.size)
                panel.stops.forEach { writeUtf(it, MAX_LABEL) }
                writeByte(panel.highlight)
            }
            is Panel.Arrival -> {
                writeByte(3)
                writeHeader(panel.header)
                writeUtf(panel.station, MAX_LABEL)
                writeUtf(panel.platform, MAX_LABEL)
                writeBoolean(panel.following != null)
                panel.following?.let { writeUtf(it, MAX_LABEL) }
            }
            is Panel.Confirmed -> {
                writeByte(4)
                writeUtf(panel.station, MAX_LABEL)
                writeUtf(panel.platform, MAX_LABEL)
            }
        }
    }
}
