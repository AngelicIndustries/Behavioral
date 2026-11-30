package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.EnumSet;
import java.util.function.Function;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.alexsmobs.SemiAquatic;
import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code AnimalAIFindWater}: a semi-aquatic mob on the ground that {@code shouldEnterWater} heads for water within
 * its {@code getWaterSearchRange} across, at once when it has a target and else with one chance in 30 a check.
 * Flags: move and look. Of the 15 spots it tries it takes the nearest water, where Alex's Mobs takes the last.
 */
public class AnimalAIFindWater<E extends EntityCreature> extends ModernGoal<E> {

    private final Function<E, SemiAquatic> view;
    private Vec3 targetPos;

    public AnimalAIFindWater(String path, NavProfile nav) {
        this(path, nav, mob -> (SemiAquatic) mob);
    }

    public AnimalAIFindWater(String path, NavProfile nav, Function<E, SemiAquatic> view) {
        super(path, nav);
        this.view = view;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!mob.onGround || Water.feetInWater(mob)
            || !view.apply(mob)
                .shouldEnterWater()
            || mob.getAttackTarget() == null && random().nextInt(30) != 0) {
            return false;
        }
        targetPos = generateTarget();
        return targetPos != null;
    }

    @Override
    public void start() {
        navigation().moveTo(targetPos.xCoord, targetPos.yCoord, targetPos.zCoord, 1.0D);
    }

    @Override
    public void tick() {
        navigation().moveTo(targetPos.xCoord, targetPos.yCoord, targetPos.zCoord, 1.0D);
    }

    @Override
    public boolean canContinueToUse() {
        if (!view.apply(mob)
            .shouldEnterWater()) {
            navigation().stop();
            return false;
        }
        return !navigation().isDone() && targetPos != null && !Water.feetInWater(mob);
    }

    protected Vec3 generateTarget() {
        World world = mob.worldObj;
        int range = Math.max(
            1,
            view.apply(mob)
                .getWaterSearchRange());
        int bx = MathHelper.floor_double(mob.posX);
        int by = MathHelper.floor_double(mob.posY);
        int bz = MathHelper.floor_double(mob.posZ);
        Vec3 best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i < 15; ++i) {
            int x = bx + random().nextInt(range) - range / 2;
            int y = by + 3;
            int z = bz + random().nextInt(range) - range / 2;
            while (y > 1 && Water.isAir(world, x, y, z)) {
                y--;
            }
            if (Water.isWater(world, x, y, z)) {
                double distance = mob.getDistanceSq(x + 0.5, y, z + 0.5);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = Vec3.createVectorHelper(x + 0.5, y, z + 0.5);
                }
            }
        }
        return best;
    }
}
