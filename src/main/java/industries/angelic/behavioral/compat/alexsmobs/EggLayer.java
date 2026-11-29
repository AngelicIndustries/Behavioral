package industries.angelic.behavioral.compat.alexsmobs;

import net.minecraft.world.World;

/**
 * A mob that mates into carrying an egg and lays it on fitting ground, like Alex's Mobs' crocodile, caiman,
 * platypus, terrapin and triops, after vanilla's turtle.
 */
public interface EggLayer {

    boolean hasEgg();

    void setHasEgg(boolean egg);

    /** Whether an egg may go on top of this block, e.g. sand by water. */
    boolean isEggHabitat(World world, int x, int y, int z);

    /** Places the egg on top of this block, with its sound. */
    void layEgg(World world, int x, int y, int z);
}
