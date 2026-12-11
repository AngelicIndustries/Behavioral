package industries.angelic.behavioral.network;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import industries.angelic.behavioral.inspect.PoseService;
import io.netty.buffer.ByteBuf;

/**
 * Freezes a mob to pose it by hand, moves or turns it, turns one of its bones, saves its pose, or lets it go; see
 * {@link PoseService}.
 */
public final class PoseMessage implements IMessage {

    public enum Kind {
        TOGGLE,
        NUDGE,
        BONE,
        SAVE
    }

    private static final Kind[] KINDS = Kind.values();

    public Kind kind;
    public int entityId;
    /** Blocks along its heading, to its right and up; degrees of turn right and of nose up. */
    public float forward, right, up, turn, raise;
    /** A bone, and the turn added to it, radians about its x, y and z; an empty bone for all of them, cleared. */
    public String bone = "";
    public float boneX, boneY, boneZ;

    public PoseMessage() {}

    public PoseMessage(Kind kind, int entityId) {
        this.kind = kind;
        this.entityId = entityId;
    }

    public static PoseMessage nudge(int entityId, float forward, float right, float up, float turn, float raise) {
        PoseMessage message = new PoseMessage(Kind.NUDGE, entityId);
        message.forward = forward;
        message.right = right;
        message.up = up;
        message.turn = turn;
        message.raise = raise;
        return message;
    }

    public static PoseMessage bone(int entityId, String bone, float x, float y, float z) {
        PoseMessage message = new PoseMessage(Kind.BONE, entityId);
        message.bone = bone;
        message.boneX = x;
        message.boneY = y;
        message.boneZ = z;
        return message;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(kind.ordinal());
        buf.writeInt(entityId);
        buf.writeFloat(forward);
        buf.writeFloat(right);
        buf.writeFloat(up);
        buf.writeFloat(turn);
        buf.writeFloat(raise);
        ByteBufUtils.writeUTF8String(buf, bone);
        buf.writeFloat(boneX);
        buf.writeFloat(boneY);
        buf.writeFloat(boneZ);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        int ordinal = buf.readUnsignedByte();
        kind = ordinal < KINDS.length ? KINDS[ordinal] : Kind.SAVE;
        entityId = buf.readInt();
        forward = buf.readFloat();
        right = buf.readFloat();
        up = buf.readFloat();
        turn = buf.readFloat();
        raise = buf.readFloat();
        bone = ByteBufUtils.readUTF8String(buf);
        boneX = buf.readFloat();
        boneY = buf.readFloat();
        boneZ = buf.readFloat();
    }

    /** Runs on the network thread, so it only queues the command for the server thread. */
    public static final class Handler implements IMessageHandler<PoseMessage, IMessage> {

        @Override
        public IMessage onMessage(PoseMessage message, MessageContext ctx) {
            PoseService.enqueue(ctx.getServerHandler().playerEntity, message);
            return null;
        }
    }
}
