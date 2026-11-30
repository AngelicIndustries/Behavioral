package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.EnumSet;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code AnimalAILeapRandomly}: standing on the ground with nowhere to go, one chance in {@code chance} a check to
 * leap toward a spot on land it can see up to {@code maxLeapDistance} blocks off. Flags: move and look.
 */
public class AnimalAILeapRandomly<E extends EntityCreature> extends ModernGoal<E> {

    private final int chance;
    private final int maxLeapDistance;
    private Vec3 leapToPos;

    public AnimalAILeapRandomly(String path, NavProfile nav, int chance, int maxLeapDistance) {
        super(path, nav);
        this.chance = chance;
        this.maxLeapDistance = maxLeapDistance;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (random().nextInt(Math.max(1, chance)) != 0 || !mob.onGround || !navigation().isDone()) {
            return false;
        }
        Vec3 found = RandomPos.find(mob, navProfile(), maxLeapDistance, maxLeapDistance, RandomPos.Where.LAND);
        if (found != null
            && mob.getDistanceSq(found.xCoord, found.yCoord, found.zCoord) < maxLeapDistance * maxLeapDistance
            && sees(found)) {
            leapToPos = found;
            return true;
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return leapToPos != null;
    }

    /** Whether the eyes see to within 1.2 blocks of the spot. */
    private boolean sees(Vec3 spot) {
        Vec3 eyes = Vec3.createVectorHelper(mob.posX, mob.posY + mob.getEyeHeight(), mob.posZ);
        Vec3 aim = Vec3.createVectorHelper(spot.xCoord, spot.yCoord + 0.5, spot.zCoord);
        MovingObjectPosition hit = mob.worldObj.rayTraceBlocks(eyes, aim);
        return hit == null || hit.hitVec.distanceTo(aim) < 1.2D;
    }

    @Override
    public void start() {
        double dx = leapToPos.xCoord - mob.posX;
        double dz = leapToPos.zCoord - mob.posZ;
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length > 1e-4) {
            dx = dx / length * 0.9D + mob.motionX * 0.8D;
            dz = dz / length * 0.9D + mob.motionZ * 0.8D;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        moveControl().launch(dx, 0.6D, dz, yaw);
        leapToPos = null;
    }

    @Override
    public void stop() {
        leapToPos = null;
    }
}
