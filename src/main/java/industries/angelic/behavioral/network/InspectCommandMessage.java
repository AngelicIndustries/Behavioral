package industries.angelic.behavioral.network;

import net.minecraft.entity.player.EntityPlayerMP;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import industries.angelic.behavioral.inspect.InspectService;
import io.netty.buffer.ByteBuf;

/** Something the inspector screen asks the server to do with the inspected mob. */
public final class InspectCommandMessage implements IMessage {

    public enum Kind {
        OPEN,
        CLOSE,
        TOGGLE,
        SET_MEMORY,
        CLEAR_MEMORY,
        WATCH,
        BANNERS,
        DUMP,
        NO_AI
    }

    private static final Kind[] KINDS = Kind.values();

    public Kind kind;
    public int entityId;
    public String name = "";
    public String value = "";

    public InspectCommandMessage() {}

    public InspectCommandMessage(Kind kind, int entityId, String name, String value) {
        this.kind = kind;
        this.entityId = entityId;
        this.name = name;
        this.value = value;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(kind.ordinal());
        buf.writeInt(entityId);
        ByteBufUtils.writeUTF8String(buf, name);
        ByteBufUtils.writeUTF8String(buf, value);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        int ordinal = buf.readUnsignedByte();
        kind = ordinal < KINDS.length ? KINDS[ordinal] : Kind.CLOSE;
        entityId = buf.readInt();
        name = ByteBufUtils.readUTF8String(buf);
        value = ByteBufUtils.readUTF8String(buf);
    }

    /** Runs on the network thread, so it only queues the command for the server thread. */
    public static final class Handler implements IMessageHandler<InspectCommandMessage, IMessage> {

        @Override
        public IMessage onMessage(InspectCommandMessage message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            InspectService.enqueue(player, message);
            return null;
        }
    }
}
