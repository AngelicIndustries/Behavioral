package industries.angelic.behavioral.core.nav;

import java.util.Arrays;

/**
 * A map from packed block positions to small values, without boxing: open addressing with linear probing, for the
 * millions of lookups a search makes. Values are 0 to 126; {@link #get} returns -1 for an absent key.
 */
final class LongByteMap {

    private long[] keys;
    /** The value plus one, or 0 for an empty slot. */
    private byte[] slots;
    private int size;
    private int mask;

    LongByteMap(int expected) {
        int capacity = Integer.highestOneBit(Math.max(16, expected * 2 - 1)) << 1;
        keys = new long[capacity];
        slots = new byte[capacity];
        mask = capacity - 1;
    }

    int get(long key) {
        int i = index(key);
        while (slots[i] != 0) {
            if (keys[i] == key) {
                return slots[i] - 1;
            }
            i = (i + 1) & mask;
        }
        return -1;
    }

    void put(long key, int value) {
        if (value < 0 || value > 126) {
            throw new IllegalArgumentException("Values run from 0 to 126, not " + value);
        }
        int i = index(key);
        while (slots[i] != 0) {
            if (keys[i] == key) {
                slots[i] = (byte) (value + 1);
                return;
            }
            i = (i + 1) & mask;
        }
        keys[i] = key;
        slots[i] = (byte) (value + 1);
        if (++size * 2 > keys.length) {
            grow();
        }
    }

    /** Whether a stored value differs from what its key maps to now. */
    boolean differs(java.util.function.LongToIntFunction current) {
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != 0 && slots[i] - 1 != current.applyAsInt(keys[i])) return true;
        }
        return false;
    }

    int size() {
        return size;
    }

    void clear() {
        Arrays.fill(slots, (byte) 0);
        size = 0;
    }

    private int index(long key) {
        return Voxel.hash(key) & mask;
    }

    private void grow() {
        long[] oldKeys = keys;
        byte[] oldSlots = slots;
        keys = new long[oldKeys.length * 2];
        slots = new byte[oldSlots.length * 2];
        mask = keys.length - 1;
        size = 0;
        for (int i = 0; i < oldKeys.length; i++) {
            if (oldSlots[i] != 0) {
                put(oldKeys[i], oldSlots[i] - 1);
            }
        }
    }
}
