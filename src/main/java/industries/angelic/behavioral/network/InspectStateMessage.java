package industries.angelic.behavioral.network;

import java.util.ArrayList;
import java.util.List;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** Everything the inspector screen shows about one mob, sent a few times a second while it is open. */
public final class InspectStateMessage implements IMessage {

    public int entityId;
    /** False once the mob is gone or no longer inspectable; the other fields are then empty. */
    public boolean present;
    public String title = "";
    public String status = "";
    public int statusColour;
    public boolean watched;
    public boolean banners;
    public boolean noAiAvailable;
    public boolean noAi;
    public final List<Selector> selectors = new ArrayList<>();
    public final List<Machine> machines = new ArrayList<>();
    public final List<Entry> memory = new ArrayList<>();

    public static final class Selector {

        public String name;
        public int current;
        public int runningFor;
        public final List<Option> options = new ArrayList<>();
    }

    public static final class Option {

        public String name;
        public int rank;
        public float score;
        public boolean off;
        public int colour;
    }

    public static final class Machine {

        public String name;
        public String state;
        public int ticks;
    }

    public static final class Entry {

        public String key;
        public String value;
        /** P for persisted, R for re-derived, T for transient. */
        public String kind;
        public int age;
        public int lifetime;
        public boolean editable;
        public boolean entity;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entityId);
        buf.writeBoolean(present);
        ByteBufUtils.writeUTF8String(buf, title);
        ByteBufUtils.writeUTF8String(buf, status);
        buf.writeInt(statusColour);
        buf.writeBoolean(watched);
        buf.writeBoolean(banners);
        buf.writeBoolean(noAiAvailable);
        buf.writeBoolean(noAi);
        buf.writeShort(selectors.size());
        for (Selector selector : selectors) {
            ByteBufUtils.writeUTF8String(buf, selector.name);
            buf.writeShort(selector.current);
            buf.writeInt(selector.runningFor);
            buf.writeShort(selector.options.size());
            for (Option option : selector.options) {
                ByteBufUtils.writeUTF8String(buf, option.name);
                buf.writeInt(option.rank);
                buf.writeFloat(option.score);
                buf.writeBoolean(option.off);
                buf.writeInt(option.colour);
            }
        }
        buf.writeShort(machines.size());
        for (Machine machine : machines) {
            ByteBufUtils.writeUTF8String(buf, machine.name);
            ByteBufUtils.writeUTF8String(buf, machine.state);
            buf.writeInt(machine.ticks);
        }
        buf.writeShort(memory.size());
        for (Entry entry : memory) {
            ByteBufUtils.writeUTF8String(buf, entry.key);
            ByteBufUtils.writeUTF8String(buf, entry.value);
            ByteBufUtils.writeUTF8String(buf, entry.kind);
            buf.writeInt(entry.age);
            buf.writeInt(entry.lifetime);
            buf.writeBoolean(entry.editable);
            buf.writeBoolean(entry.entity);
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        entityId = buf.readInt();
        present = buf.readBoolean();
        title = ByteBufUtils.readUTF8String(buf);
        status = ByteBufUtils.readUTF8String(buf);
        statusColour = buf.readInt();
        watched = buf.readBoolean();
        banners = buf.readBoolean();
        noAiAvailable = buf.readBoolean();
        noAi = buf.readBoolean();
        int selectorCount = buf.readShort();
        for (int i = 0; i < selectorCount; i++) {
            Selector selector = new Selector();
            selector.name = ByteBufUtils.readUTF8String(buf);
            selector.current = buf.readShort();
            selector.runningFor = buf.readInt();
            int optionCount = buf.readShort();
            for (int j = 0; j < optionCount; j++) {
                Option option = new Option();
                option.name = ByteBufUtils.readUTF8String(buf);
                option.rank = buf.readInt();
                option.score = buf.readFloat();
                option.off = buf.readBoolean();
                option.colour = buf.readInt();
                selector.options.add(option);
            }
            selectors.add(selector);
        }
        int machineCount = buf.readShort();
        for (int i = 0; i < machineCount; i++) {
            Machine machine = new Machine();
            machine.name = ByteBufUtils.readUTF8String(buf);
            machine.state = ByteBufUtils.readUTF8String(buf);
            machine.ticks = buf.readInt();
            machines.add(machine);
        }
        int memoryCount = buf.readShort();
        for (int i = 0; i < memoryCount; i++) {
            Entry entry = new Entry();
            entry.key = ByteBufUtils.readUTF8String(buf);
            entry.value = ByteBufUtils.readUTF8String(buf);
            entry.kind = ByteBufUtils.readUTF8String(buf);
            entry.age = buf.readInt();
            entry.lifetime = buf.readInt();
            entry.editable = buf.readBoolean();
            entry.entity = buf.readBoolean();
            memory.add(entry);
        }
    }

    /** Only stores the state, so it is safe to load on a dedicated server. */
    public static final class Handler implements IMessageHandler<InspectStateMessage, IMessage> {

        @Override
        public IMessage onMessage(InspectStateMessage message, MessageContext ctx) {
            InspectView.update(message);
            return null;
        }
    }
}
