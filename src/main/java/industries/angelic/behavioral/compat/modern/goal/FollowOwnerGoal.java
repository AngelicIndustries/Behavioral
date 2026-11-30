package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;

import net.minecraft.block.BlockLeavesBase;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.core.nav.Mobility;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.entity.nav.WorldTerrain;

/**
 * {@code FollowOwnerGoal}: a pet more than {@code startDistance} from its owner walks to them until within
 * {@code stopDistance}, and once 12 blocks behind teleports to a spot 2 to 3 blocks from them. A spot counts where
 * the pet's body can be by its navigation profile, so a flyer may land in the air and a swimmer in water; leaves
 * only count when {@code canFly}.
 */
public class FollowOwnerGoal<E extends EntityTameable> extends ModernGoal<E> {

    protected final double speedModifier;
    protected final float startDistance;
    protected final float stopDistance;
    protected final boolean canFly;
    protected EntityLivingBase owner;
    protected int timeToRecalcPath;

    public FollowOwnerGoal(String path, NavProfile nav, double speedModifier, float startDistance, float stopDistance,
        boolean canFly) {
        super(path, nav);
        this.speedModifier = speedModifier;
        this.startDistance = startDistance;
        this.stopDistance = stopDistance;
        this.canFly = canFly;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        EntityLivingBase found = mob.getOwner();
        if (found == null || unableToMove() || mob.getDistanceSqToEntity(found) < startDistance * startDistance) {
            return false;
        }
        owner = found;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return !navigation().isDone() && !unableToMove()
            && mob.getDistanceSqToEntity(owner) > stopDistance * stopDistance;
    }

    protected boolean unableToMove() {
        return SitWhenOrderedToGoal.isOrderedToSit(mob) || mob.ridingEntity != null || mob.getLeashed();
    }

    @Override
    public void start() {
        timeToRecalcPath = 0;
    }

    @Override
    public void stop() {
        owner = null;
        navigation().stop();
    }

    @Override
    public void tick() {
        lookControl().setLookAt(owner, 10.0F, mob.getVerticalFaceSpeed());
        if (--timeToRecalcPath <= 0) {
            timeToRecalcPath = adjustedTickDelay(10);
            if (mob.getDistanceSqToEntity(owner) >= 144.0D) {
                teleportToOwner();
            } else {
                navigation().moveTo(owner, speedModifier);
            }
        }
    }

    /** Ten tries at a spot up to 3 blocks across and 1 up or down from the owner, but not within 2. */
    protected boolean teleportToOwner() {
        int x = MathHelper.floor_double(owner.posX);
        int y = MathHelper.floor_double(owner.boundingBox.minY);
        int z = MathHelper.floor_double(owner.posZ);
        for (int i = 0; i < 10; ++i) {
            int tx = x + random().nextInt(7) - 3;
            int ty = y + random().nextInt(3) - 1;
            int tz = z + random().nextInt(7) - 3;
            if (Math.abs(tx - owner.posX) < 2.0D && Math.abs(tz - owner.posZ) < 2.0D || !canTeleportTo(tx, ty, tz)) {
                continue;
            }
            mob.setLocationAndAngles(tx + 0.5D, ty, tz + 0.5D, mob.rotationYaw, mob.rotationPitch);
            navigation().stop();
            return true;
        }
        return false;
    }

    /** Whether the pet's body can be with its feet in this block. */
    protected boolean canTeleportTo(int x, int y, int z) {
        if (!canFly && mob.worldObj.getBlock(x, y - 1, z) instanceof BlockLeavesBase) {
            return false;
        }
        Mobility mobility = navProfile().forBody(mob);
        int half = mobility.footprint() / 2;
        return mobility.valid(new WorldTerrain(mob.worldObj), x - half, y, z - half);
    }
}
