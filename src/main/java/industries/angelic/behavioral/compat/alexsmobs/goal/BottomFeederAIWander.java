package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.function.Function;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.alexsmobs.SemiAquatic;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code BottomFeederAIWander}: on land a plain stroll with one chance in {@code landChance}; in water, with one
 * chance in {@code waterChance}, a walk along the bottom to a spot up to {@code range} (5) across. Holds still while
 * the mob {@code shouldStopMoving}.
 */
public class BottomFeederAIWander<E extends EntityLiving> extends RandomStrollGoal<E> {

    private final int waterChance;
    private final int landChance;
    private final int range;
    private final Function<E, SemiAquatic> view;

    public BottomFeederAIWander(String path, NavProfile nav, double speed, int waterChance, int landChance) {
        this(path, nav, speed, waterChance, landChance, 5);
    }

    public BottomFeederAIWander(String path, NavProfile nav, double speed, int waterChance, int landChance, int range) {
        this(
            path,
            nav,
            speed,
            waterChance,
            landChance,
            range,
            mob -> mob instanceof SemiAquatic ? (SemiAquatic) mob : null);
    }

    public BottomFeederAIWander(String path, NavProfile nav, double speed, int waterChance, int landChance, int range,
        Function<E, SemiAquatic> view) {
        super(path, nav, speed, waterChance, true);
        this.waterChance = waterChance;
        this.landChance = landChance;
        this.range = range;
        this.view = view;
    }

    private boolean stopped() {
        SemiAquatic semi = view.apply(mob);
        return semi != null && semi.shouldStopMoving();
    }

    @Override
    public boolean canUse() {
        if (stopped()) {
            return false;
        }
        interval = mob.isInWater() ? waterChance : landChance;
        return super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return !stopped() && super.canContinueToUse();
    }

    @Override
    protected Vec3 getPosition() {
        if (!mob.isInWater()) {
            return super.getPosition();
        }
        World world = mob.worldObj;
        int bx = MathHelper.floor_double(mob.posX);
        int by = MathHelper.floor_double(mob.posY);
        int bz = MathHelper.floor_double(mob.posZ);
        Vec3 found = null;
        for (int i = 0; i < 15; ++i) {
            int x = bx + random().nextInt(range) - range / 2;
            int y = by + 3;
            int z = bz + random().nextInt(range) - range / 2;
            while (y > 1 && (Water.isAir(world, x, y, z) || Water.isWater(world, x, y, z))) {
                y--;
            }
            // The water just above an opaque floor.
            if (Water.isWater(world, x, y + 1, z) && world.getBlock(x, y, z)
                .isOpaqueCube()) {
                found = Vec3.createVectorHelper(x + 0.5, y + 1, z + 0.5);
            }
        }
        return found;
    }
}
