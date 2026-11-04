package industries.angelic.behavioral.entity;

import net.minecraft.nbt.NBTTagCompound;

import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Memory;

/** Saves persisted memory entries to NBT. Supports booleans, numbers and strings. */
final class MemoryCodec {

    private MemoryCodec() {}

    static boolean supports(Class<?> type) {
        return type == Boolean.class || type == Byte.class
            || type == Short.class
            || type == Integer.class
            || type == Long.class
            || type == Float.class
            || type == Double.class
            || type == String.class;
    }

    static void write(NBTTagCompound tag, String name, Object value) {
        if (value instanceof Boolean) {
            tag.setBoolean(name, (Boolean) value);
        } else if (value instanceof Byte) {
            tag.setByte(name, (Byte) value);
        } else if (value instanceof Short) {
            tag.setShort(name, (Short) value);
        } else if (value instanceof Integer) {
            tag.setInteger(name, (Integer) value);
        } else if (value instanceof Long) {
            tag.setLong(name, (Long) value);
        } else if (value instanceof Float) {
            tag.setFloat(name, (Float) value);
        } else if (value instanceof Double) {
            tag.setDouble(name, (Double) value);
        } else if (value instanceof String) {
            tag.setString(name, (String) value);
        } else {
            throw new IllegalArgumentException(
                "No NBT codec for " + value.getClass()
                    .getName());
        }
    }

    static <T> void read(NBTTagCompound tag, Key<T> key, Memory memory) {
        String name = key.name();
        Class<T> type = key.type();
        Object value;
        if (type == Boolean.class) {
            value = tag.getBoolean(name);
        } else if (type == Byte.class) {
            value = tag.getByte(name);
        } else if (type == Short.class) {
            value = tag.getShort(name);
        } else if (type == Integer.class) {
            value = tag.getInteger(name);
        } else if (type == Long.class) {
            value = tag.getLong(name);
        } else if (type == Float.class) {
            value = tag.getFloat(name);
        } else if (type == Double.class) {
            value = tag.getDouble(name);
        } else if (type == String.class) {
            value = tag.getString(name);
        } else {
            throw new IllegalArgumentException("No NBT codec for " + type.getName());
        }
        memory.set(key, type.cast(value));
    }
}
