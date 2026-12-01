package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code LeapAtTargetGoal}: on the ground, with its target 2 to 4 blocks off, one check in five it leaps at it, up
 * by {@code yd} and forward 0.4 plus a fifth of its speed, and holds the goal until it lands.
 */
public class LeapAtTargetGoal<E extends EntityLiving> extends ModernGoal<E> {

    private final float yd;

    public LeapAtTargetGoal(String path, NavProfile nav, float yd) {
        super(path, nav);
        this.yd = yd;
        setFlags(EnumSet.of(Flag.JUMP, Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (mob.riddenByEntity != null) {
            return false;
        }
        EntityLivingBase target = mob.getAttackTarget();
        if (target == null) {
            return false;
        }
        double distance = mob.getDistanceSqToEntity(target);
        if (distance < 4.0D || distance > 16.0D || !mob.onGround) {
            return false;
        }
        return random().nextInt(reducedTickDelay(5)) == 0;
    }

    @Override
    public boolean canContinueToUse() {
        return !mob.onGround;
    }

    @Override
    public void start() {
        EntityLivingBase target = mob.getAttackTarget();
        if (target == null) {
            return;
        }
        double dx = target.posX - mob.posX;
        double dz = target.posZ - mob.posZ;
        double length = Math.sqrt(dx * dx + dz * dz);
        double x = 0;
        double z = 0;
        if (length * length > 1.0E-7D) {
            x = dx / length * 0.4D + mob.motionX * 0.2D;
            z = dz / length * 0.4D + mob.motionZ * 0.2D;
        }
        moveControl().launch(x, yd, z);
    }
}
