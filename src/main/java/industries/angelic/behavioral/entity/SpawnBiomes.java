package industries.angelic.behavioral.entity;

import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

import net.minecraft.world.biome.BiomeGenBase;

/**
 * One filter per spawn list or generated site. Use the same filter for registration and spawn checks.
 * Keep @default for the original habitat, or omit it for a strict list of biome names.
 */
public final class SpawnBiomes implements Predicate<BiomeGenBase> {

    private final Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final Predicate<BiomeGenBase> defaults;

    public SpawnBiomes(Predicate<BiomeGenBase> habitat, String... entries) {
        for (String entry : entries) {
            String name = entry.trim();
            if (!name.isEmpty()) names.add(name);
        }
        defaults = names.remove("@default") ? habitat : null;
    }

    @Override
    public boolean test(BiomeGenBase biome) {
        return biome != null
            && (biome.biomeName != null && names.contains(biome.biomeName) || defaults != null && defaults.test(biome));
    }
}
