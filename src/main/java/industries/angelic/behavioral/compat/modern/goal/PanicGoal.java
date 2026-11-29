package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code PanicGoal}: while recently hurt or burning, dashes to random spots within 5 blocks, away from the attacker or
 * onward, or to water within 5 when burning. Subclasses change {@link #shouldPanic()}, as modern mobs do.
 */
public class PanicGoal<E extends EntityLiving> extends ModernGoal<E> {

    protected final double speedModifier;
    private Vec3 wanted;

    public PanicGoal(String path, NavProfile nav, double speedModifier) {
        super(path, nav);
        this.speedModifier = speedModifier;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!shouldPanic()) {
            return false;
        }
        if (mob.isBurning()) {
            wanted = RandomPos.nearestWater(mob, 5, 1);
            if (wanted != null) {
                return true;
            }
        }
        return findRandomPosition();
    }

    /** Hurt in the last 5 seconds, or burning. */
    protected boolean shouldPanic() {
        return mob.getAITarget() != null || mob.isBurning();
    }

    /**
     * A spot 3 to 5 blocks off, ahead of the mob and away from its attacker if it has one. Modern versions take any
     * spot within 5, half of them behind the mob and some a block away, which a mob turning at a believable rate can
     * only reach by a U-turn or a loop, so its panic becomes running in circles and squares.
     */
    protected boolean findRandomPosition() {
        double yaw = Math.toRadians(mob.rotationYaw);
        double dirX = -Math.sin(yaw);
        double dirZ = Math.cos(yaw);
        EntityLivingBase attacker = mob.getAITarget();
        if (attacker != null) {
            double ax = mob.posX - attacker.posX;
            double az = mob.posZ - attacker.posZ;
            double length = Math.sqrt(ax * ax + az * az);
            if (length > 1e-3) {
                dirX += ax / length;
                dirZ += az / length;
            }
        }
        Vec3 found = null;
        for (int i = 0; i < 4; i++) {
            Vec3 spot = RandomPos
                .towards(mob, navProfile(), 5, 4, RandomPos.Where.ANY, mob.posX + dirX, mob.posZ + dirZ);
            if (spot == null) {
                continue;
            }
            found = spot;
            double dx = spot.xCoord - mob.posX;
            double dz = spot.zCoord - mob.posZ;
            if (dx * dx + dz * dz >= 9.0D) {
                break;
            }
        }
        wanted = found != null ? found : RandomPos.find(mob, navProfile(), 5, 4, RandomPos.Where.ANY);
        return wanted != null;
    }

    @Override
    public void start() {
        navigation().moveTo(wanted.xCoord, wanted.yCoord, wanted.zCoord, speedModifier);
    }

    @Override
    public boolean canContinueToUse() {
        return !navigation().isDone();
    }
}
