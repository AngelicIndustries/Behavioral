package industries.angelic.behavioral.network;

import java.util.ArrayList;
import java.util.List;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** The summary of a watched entity's latest trace record. No lines means stop showing it. */
public final class TraceLinesMessage implements IMessage {

    private static final int MAX_LINES = 32;

    private int entityId;
    private List<String> lines;

    public TraceLinesMessage() {}

    public TraceLinesMessage(int entityId, List<String> lines) {
        this.entityId = entityId;
        this.lines = lines;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entityId);
        int count = Math.min(lines.size(), MAX_LINES);
        buf.writeByte(count);
        for (int i = 0; i < count; i++) {
            ByteBufUtils.writeUTF8String(buf, lines.get(i));
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        entityId = buf.readInt();
        int count = Math.min(buf.readUnsignedByte(), MAX_LINES);
        lines = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            lines.add(ByteBufUtils.readUTF8String(buf));
        }
    }

    /** Only stores the lines, so it is safe to load on a dedicated server. */
    public static final class Handler implements IMessageHandler<TraceLinesMessage, IMessage> {

        @Override
        public IMessage onMessage(TraceLinesMessage message, MessageContext ctx) {
            TraceView.update(message.entityId, message.lines);
            return null;
        }
    }
}
