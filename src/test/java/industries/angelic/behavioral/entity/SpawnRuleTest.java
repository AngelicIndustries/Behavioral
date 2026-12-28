package industries.angelic.behavioral.entity;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;

import org.junit.Test;

public class SpawnRuleTest {

    @Test
    public void inclusiveAndUnbounded() {
        SpawnRule any = new SpawnRule("builtin", 0, -1);
        assertFalse(any.filters());
        assertTrue(any.allows(400));
        SpawnRule r = new SpawnRule("builtin", 10, 20);
        assertTrue(r.filters());
        assertFalse(r.allows(9));
        assertTrue(r.allows(10));
        assertTrue(r.allows(20));
        assertFalse(r.allows(21));
        assertTrue(new SpawnRule("builtin", 0, 0).allows(0));
    }

    @Test
    public void explicitModesTakePriority() {
        SpawnRule external = new SpawnRule("EXTERNAL", 50, 90);
        assertFalse(external.filters());
        assertTrue(external.allows(200));
        SpawnRule disabled = new SpawnRule("disabled", 0, -1);
        assertTrue(disabled.filters());
        assertFalse(disabled.allows(1));
        assertThrows(IllegalArgumentException.class, () -> new SpawnRule("builtin", 20, 19));
        assertThrows(IllegalArgumentException.class, () -> new SpawnRule("builtin", 0, -2));
        assertThrows(IllegalArgumentException.class, () -> new SpawnRule("unknown", 0, 10));
    }

    @Test
    public void preserveEntriesAndWeightsIncludingDuplicates() {
        SpawnListEntry a = new SpawnListEntry(EntityZombie.class, 8, 2, 4);
        SpawnListEntry b = new SpawnListEntry(EntityPig.class, 20, 1, 2);
        SpawnListEntry c = new SpawnListEntry(EntityZombie.class, 3, 1, 1);
        List<SpawnListEntry> original = Collections.unmodifiableList(Arrays.asList(a, b, c, b));
        Map<Class<?>, SpawnRule> rules = Collections.singletonMap(EntityPig.class, new SpawnRule("builtin", 8, 45));
        assertSame(original, NaturalSpawns.filter(original, 45, rules));
        List<SpawnListEntry> result = NaturalSpawns.filter(original, 46, rules);
        assertEquals(Arrays.asList(a, c), result);
        assertEquals(4, original.size());
        assertEquals(20, b.itemWeight);
        assertEquals(2, b.maxGroupCount);
        assertTrue(
            NaturalSpawns.filter(Collections.singletonList(b), 7, rules)
                .isEmpty());
        assertSame(original, NaturalSpawns.filter(original, 8, rules));
    }
}
