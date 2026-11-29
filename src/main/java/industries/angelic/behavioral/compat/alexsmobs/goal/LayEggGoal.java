package industries.angelic.behavioral.compat.alexsmobs.goal;

import net.minecraft.world.World;

import industries.angelic.behavioral.compat.alexsmobs.EggLayer;
import industries.angelic.behavioral.compat.modern.goal.MoveToBlockGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * The egg layers' {@code LayEggGoal}: a mob carrying an egg walks to the nearest fitting block within 16 blocks with
 * air above it and lays the egg there, out of the water.
 */
public class LayEggGoal<E extends net.minecraft.entity.EntityCreature & EggLayer> extends MoveToBlockGoal<E> {

    public LayEggGoal(String path, NavProfile nav, double speed) {
        super(path, nav, speed, 16, 1);
    }

    @Override
    public boolean canUse() {
        return mob.hasEgg() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return super.canContinueToUse() && mob.hasEgg();
    }

    @Override
    public double acceptedDistance() {
        return mob.width + 0.5D;
    }

    @Override
    public void tick() {
        super.tick();
        if (!mob.isInWater() && isReachedTarget()) {
            mob.layEgg(mob.worldObj, blockX, blockY, blockZ);
            mob.setHasEgg(false);
        }
    }

    @Override
    protected boolean isValidTarget(World world, int x, int y, int z) {
        return world.isAirBlock(x, y + 1, z) && mob.isEggHabitat(world, x, y, z);
    }
}
