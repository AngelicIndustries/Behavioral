package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.EnumSet;
import java.util.function.Function;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.alexsmobs.SemiAquatic;
import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code AnimalAILeaveWater}: a semi-aquatic mob in water that {@code shouldLeaveWater} heads for dry land up to 23
 * blocks off with no water within 2 blocks of it, at once when it has a target and else with one chance in 30 a check,
 * and pushes up over the bank when it bumps into it. Flags: move and look.
 */
public class AnimalAILeaveWater<E extends EntityCreature> extends ModernGoal<E> {

    private final Function<E, SemiAquatic> view;
    private Vec3 targetPos;

    public AnimalAILeaveWater(String path, NavProfile nav) {
        this(path, nav, mob -> (SemiAquatic) mob);
    }

    public AnimalAILeaveWater(String path, NavProfile nav, Function<E, SemiAquatic> view) {
        super(path, nav);
        this.view = view;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!Water.feetInWater(mob) || mob.getAttackTarget() == null && random().nextInt(30) != 0
            || !view.apply(mob)
                .shouldLeaveWater()) {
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
        if (mob.isCollidedHorizontally && mob.isInWater()) {
            float yaw = mob.rotationYaw * (float) Math.PI / 180F;
            moveControl().launch(
                mob.motionX - MathHelper.sin(yaw) * 0.2F,
                mob.motionY + 0.1D,
                mob.motionZ + MathHelper.cos(yaw) * 0.2F);
        }
    }

    @Override
    public boolean canContinueToUse() {
        if (!view.apply(mob)
            .shouldLeaveWater()) {
            navigation().stop();
            return false;
        }
        return !navigation().isDone() && targetPos != null
            && !Water.isWater(
                mob.worldObj,
                MathHelper.floor_double(targetPos.xCoord),
                MathHelper.floor_double(targetPos.yCoord),
                MathHelper.floor_double(targetPos.zCoord));
    }

    protected Vec3 generateTarget() {
        for (int tries = 0; tries < 8; ++tries) {
            Vec3 spot = RandomPos.find(mob, navProfile(), 23, 7, RandomPos.Where.LAND);
            if (spot == null) {
                return null;
            }
            int x = MathHelper.floor_double(spot.xCoord);
            int y = MathHelper.floor_double(spot.yCoord);
            int z = MathHelper.floor_double(spot.zCoord);
            if (!Water.anyWater(mob.worldObj, x - 2, y - 1, z - 2, x + 2, y, z + 2)) {
                return spot;
            }
        }
        return null;
    }
}
