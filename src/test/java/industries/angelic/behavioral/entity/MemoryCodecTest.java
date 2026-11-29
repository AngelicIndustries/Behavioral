package industries.angelic.behavioral.entity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Memory;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.trace.Trace;

public class MemoryCodecTest {

    private final Memory memory = new Memory(Trace.NONE);

    @Test
    public void entriesRoundTrip() {
        Key<Integer> grazes = Key.of("grazes", Integer.class, Persistence.PERSIST);
        Key<Boolean> tame = Key.of("tame", Boolean.class, Persistence.PERSIST);
        Key<String> owner = Key.of("owner", String.class, Persistence.PERSIST);
        NBTTagCompound tag = new NBTTagCompound();
        MemoryCodec.write(tag, grazes, 3);
        MemoryCodec.write(tag, tame, true);
        MemoryCodec.write(tag, owner, "jack");
        assertNull(MemoryCodec.read(tag, grazes, memory));
        assertNull(MemoryCodec.read(tag, tame, memory));
        assertNull(MemoryCodec.read(tag, owner, memory));
        assertEquals(Integer.valueOf(3), memory.get(grazes));
        assertEquals(Boolean.TRUE, memory.get(tame));
        assertEquals("jack", memory.get(owner));
        assertFalse(tag.hasKey(MemoryCodec.VERSIONS));
    }

    @Test
    public void numbersChangeTypeOnTheirOwn() {
        NBTTagCompound tag = new NBTTagCompound();
        MemoryCodec.write(tag, Key.of("hunger", Integer.class, Persistence.PERSIST), 7);
        Key<Double> hunger = Key.of("hunger", Double.class, Persistence.PERSIST);
        assertNull(MemoryCodec.read(tag, hunger, memory));
        assertEquals(7.0, memory.get(hunger), 0);
    }

    @Test
    public void anEntryOfAnotherTypeIsDroppedNotMisread() {
        NBTTagCompound tag = new NBTTagCompound();
        MemoryCodec.write(tag, Key.of("home", String.class, Persistence.PERSIST), "12,64,-3");
        Key<Float> home = Key.of("home", Float.class, Persistence.PERSIST);
        String dropped = MemoryCodec.read(tag, home, memory);
        assertNotNull(dropped);
        assertTrue(dropped, dropped.contains("STRING"));
        assertNull(memory.get(home));
    }

    @Test
    public void anUpgradeReadsOlderEntries() {
        NBTTagCompound tag = new NBTTagCompound();
        // Version 0 saved the home as text.
        MemoryCodec.write(tag, Key.of("homeX", String.class, Persistence.PERSIST), "12");
        Key<Integer> homeX = Key.of("homeX", Integer.class, Persistence.PERSIST)
            .version(1, (version, value) -> version == 0 ? Integer.valueOf((String) value) : null);
        assertNull(MemoryCodec.read(tag, homeX, memory));
        assertEquals(Integer.valueOf(12), memory.get(homeX));
        // Saved again, it carries its version and reads back without the upgrade.
        NBTTagCompound again = new NBTTagCompound();
        MemoryCodec.write(again, homeX, 13);
        assertEquals(
            1,
            again.getCompoundTag(MemoryCodec.VERSIONS)
                .getInteger("homeX"));
        Memory fresh = new Memory(Trace.NONE);
        assertNull(MemoryCodec.read(again, homeX, fresh));
        assertEquals(Integer.valueOf(13), fresh.get(homeX));
    }

    @Test
    public void anUpgradeRunsForTheSameTypeUnderAnOlderVersion() {
        NBTTagCompound tag = new NBTTagCompound();
        // Version 0 counted in seconds, version 1 counts in ticks.
        MemoryCodec.write(tag, Key.of("cooldown", Integer.class, Persistence.PERSIST), 5);
        Key<Integer> cooldown = Key.of("cooldown", Integer.class, Persistence.PERSIST)
            .version(1, (version, value) -> ((Number) value).intValue() * 20);
        assertNull(MemoryCodec.read(tag, cooldown, memory));
        assertEquals(Integer.valueOf(100), memory.get(cooldown));
    }

    @Test
    public void anUpgradeThatGivesUpDropsTheEntry() {
        NBTTagCompound tag = new NBTTagCompound();
        MemoryCodec.write(tag, Key.of("mood", String.class, Persistence.PERSIST), "grumpy");
        Key<Integer> mood = Key.of("mood", Integer.class, Persistence.PERSIST)
            .version(2, (version, value) -> null);
        assertNotNull(MemoryCodec.read(tag, mood, memory));
        assertNull(memory.get(mood));
    }

    @Test
    public void anUpgradeOfTheWrongTypeIsCaught() {
        NBTTagCompound tag = new NBTTagCompound();
        MemoryCodec.write(tag, Key.of("mood", String.class, Persistence.PERSIST), "grumpy");
        @SuppressWarnings({ "rawtypes", "unchecked" })
        Key<Integer> mood = Key.of("mood", Integer.class, Persistence.PERSIST)
            .version(2, (Key.Upgrade) (version, value) -> value);
        String dropped = MemoryCodec.read(tag, mood, memory);
        assertNotNull(dropped);
        assertNull(memory.get(mood));
    }
}
