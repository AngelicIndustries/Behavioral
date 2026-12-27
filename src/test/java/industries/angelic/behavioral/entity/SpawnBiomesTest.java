package industries.angelic.behavioral.entity;

import static org.junit.Assert.*;

import net.minecraft.world.biome.BiomeGenBase;

import org.junit.Test;

public class SpawnBiomesTest {

    @Test
    public void addsToTheOriginalHabitatOnlyWhenRequested() {
        SpawnBiomes extra = new SpawnBiomes(b -> b == BiomeGenBase.desert, " @DEFAULT ", " plains ", "PLAINS");
        assertTrue(extra.test(BiomeGenBase.desert));
        assertTrue(extra.test(BiomeGenBase.plains));
        assertFalse(extra.test(BiomeGenBase.forest));
        assertFalse(extra.test(null));
        SpawnBiomes only = new SpawnBiomes(b -> true, "Plains");
        assertTrue(only.test(BiomeGenBase.plains));
        assertFalse(only.test(BiomeGenBase.desert));
        assertFalse(new SpawnBiomes(b -> true, " ").test(BiomeGenBase.plains));
    }
}
