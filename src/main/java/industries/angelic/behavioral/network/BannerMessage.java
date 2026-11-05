package industries.angelic.behavioral.network;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** Banner text for every brain-driven entity near the player. Replaces whatever banners the client had. */
public final class BannerMessage implements IMessage {

    private static final int MAX_ENTRIES = 64;
    private static final int MAX_LINES = 16;

    private List<Entry> entries;

    public BannerMessage() {}

    public BannerMessage(List<Entry> entries) {
        this.entries = entries;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        int count = Math.min(entries.size(), MAX_ENTRIES);
        buf.writeByte(count);
        for (int i = 0; i < count; i++) {
            Entry entry = entries.get(i);
            buf.writeInt(entry.entityId);
            int lines = Math.min(entry.lines.size(), MAX_LINES);
            buf.writeByte(lines);
            for (int j = 0; j < lines; j++) {
                ByteBufUtils.writeUTF8String(buf, entry.lines.get(j));
            }
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        int count = Math.min(buf.readUnsignedByte(), MAX_ENTRIES);
        entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int entityId = buf.readInt();
            int lines = Math.min(buf.readUnsignedByte(), MAX_LINES);
            List<String> text = new ArrayList<>(lines);
            for (int j = 0; j < lines; j++) {
                text.add(ByteBufUtils.readUTF8String(buf));
            }
            entries.add(new Entry(entityId, text));
        }
    }

    public static final class Entry {

        final int entityId;
        final List<String> lines;

        public Entry(int entityId, List<String> lines) {
            this.entityId = entityId;
            this.lines = lines;
        }
    }

    /** Only stores the banners, so it is safe to load on a dedicated server. */
    public static final class Handler implements IMessageHandler<BannerMessage, IMessage> {

        @Override
        public IMessage onMessage(BannerMessage message, MessageContext ctx) {
            Map<Integer, List<String>> banners = new HashMap<>();
            for (Entry entry : message.entries) {
                banners.put(entry.entityId, entry.lines);
            }
            BannerView.replace(banners);
            return null;
        }
    }
}
