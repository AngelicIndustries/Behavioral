package industries.angelic.behavioral.entity;

import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;

import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Memory;

/**
 * Saves persisted memory entries to NBT. Supports booleans, numbers and strings. Keys with a version have it saved
 * beside their values, under {@link #VERSIONS}; an entry saved under another version or type goes through the key's
 * upgrade, numbers widen or narrow to the key's number type on their own, and anything else is dropped rather than
 * misread.
 */
final class MemoryCodec {

    /** The compound, inside the memory tag, that holds the versions of versioned keys. */
    static final String VERSIONS = "@versions";

    private static final int BYTE = 1;
    private static final int SHORT = 2;
    private static final int INT = 3;
    private static final int LONG = 4;
    private static final int FLOAT = 5;
    private static final int DOUBLE = 6;
    private static final int STRING = 8;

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

    /** Parses command input for a key of a supported type. */
    static Object parse(Class<?> type, String text) {
        try {
            if (type == Boolean.class) {
                if (!text.equalsIgnoreCase("true") && !text.equalsIgnoreCase("false")) {
                    throw new IllegalArgumentException("Expected true or false, not " + text);
                }
                return Boolean.valueOf(text);
            } else if (type == Byte.class) {
                return Byte.valueOf(text);
            } else if (type == Short.class) {
                return Short.valueOf(text);
            } else if (type == Integer.class) {
                return Integer.valueOf(text);
            } else if (type == Long.class) {
                return Long.valueOf(text);
            } else if (type == Float.class) {
                return Float.valueOf(text);
            } else if (type == Double.class) {
                return Double.valueOf(text);
            } else if (type == String.class) {
                return text;
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not a " + type.getSimpleName() + ": " + text);
        }
        throw new IllegalArgumentException("Can't set a " + type.getSimpleName() + " from text");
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

    /** Saves an entry, and its key's version if it has one. */
    static void write(NBTTagCompound tag, Key<?> key, Object value) {
        write(tag, key.name(), value);
        if (key.version() > 0) {
            NBTTagCompound versions = tag.getCompoundTag(VERSIONS);
            versions.setInteger(key.name(), key.version());
            tag.setTag(VERSIONS, versions);
        }
    }

    /**
     * Reads a saved entry into memory.
     *
     * @return why the entry was dropped, or null if it was read
     */
    static <T> String read(NBTTagCompound tag, Key<T> key, Memory memory) {
        String name = key.name();
        NBTBase stored = tag.getTag(name);
        if (stored == null) {
            return null;
        }
        Object saved = decode(stored);
        int savedVersion = tag.getCompoundTag(VERSIONS)
            .getInteger(name);
        Class<T> type = key.type();
        T value = null;
        if (savedVersion == key.version()) {
            value = convert(type, stored.getId(), saved);
        }
        if (value == null && key.upgrade() != null && saved != null) {
            try {
                value = key.upgrade()
                    .from(savedVersion, saved);
            } catch (RuntimeException e) {
                return "its upgrade failed on " + saved + ": " + e;
            }
            if (value != null && !type.isInstance(value)) {
                return "its upgrade gave a " + value.getClass()
                    .getSimpleName() + ", not a " + type.getSimpleName();
            }
        }
        if (value == null) {
            return "saved as " + describe(stored)
                + " under version "
                + savedVersion
                + ", but the key is a "
                + type.getSimpleName()
                + " at version "
                + key.version()
                + " with no upgrade for it";
        }
        memory.set(key, value);
        return null;
    }

    /** The saved value as a Java object, or null for tag types memory never writes. */
    private static Object decode(NBTBase tag) {
        switch (tag.getId()) {
            case BYTE:
                return ((NBTBase.NBTPrimitive) tag).func_150290_f();
            case SHORT:
                return ((NBTBase.NBTPrimitive) tag).func_150289_e();
            case INT:
                return ((NBTBase.NBTPrimitive) tag).func_150287_d();
            case LONG:
                return ((NBTBase.NBTPrimitive) tag).func_150291_c();
            case FLOAT:
                return ((NBTBase.NBTPrimitive) tag).func_150288_h();
            case DOUBLE:
                return ((NBTBase.NBTPrimitive) tag).func_150286_g();
            case STRING:
                return ((net.minecraft.nbt.NBTTagString) tag).func_150285_a_();
            default:
                return null;
        }
    }

    /** The saved value as the key's type when that needs no upgrade, else null. */
    private static <T> T convert(Class<T> type, int id, Object saved) {
        if (saved == null) {
            return null;
        }
        Object value = null;
        if (type == String.class) {
            value = id == STRING ? saved : null;
        } else if (type == Boolean.class) {
            value = id == BYTE ? ((Byte) saved) != 0 : null;
        } else if (saved instanceof Number) {
            Number number = (Number) saved;
            if (type == Byte.class) {
                value = number.byteValue();
            } else if (type == Short.class) {
                value = number.shortValue();
            } else if (type == Integer.class) {
                value = number.intValue();
            } else if (type == Long.class) {
                value = number.longValue();
            } else if (type == Float.class) {
                value = number.floatValue();
            } else if (type == Double.class) {
                value = number.doubleValue();
            }
        }
        return value == null ? null : type.cast(value);
    }

    private static String describe(NBTBase tag) {
        return NBTBase.NBTTypes[tag.getId()];
    }
}
