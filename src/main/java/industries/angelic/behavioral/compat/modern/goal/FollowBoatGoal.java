package industries.angelic.behavioral.compat.modern.goal;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code FollowBoatGoal}: while a player within 5 blocks rows a boat, swims to just behind it, then alongside it
 * toward a spot 10 blocks ahead, and back behind it when it falls 12 blocks back. No flags.
 */
public class FollowBoatGoal<E extends EntityLiving> extends ModernGoal<E> {

    private EntityPlayer following;
    private boolean alongside;
    private int timeToRecalcPath;

    public FollowBoatGoal(String path, NavProfile nav) {
        super(path, nav);
    }

    @Override
    public boolean canUse() {
        if (following != null && rowing(following)) {
            return true;
        }
        return rowerNearby() != null;
    }

    /** A player within 5 blocks rowing a boat, or null; mods with boats of their own find theirs too. */
    protected EntityPlayer rowerNearby() {
        List<?> boats = mob.worldObj.getEntitiesWithinAABB(EntityBoat.class, mob.boundingBox.expand(5.0D, 5.0D, 5.0D));
        for (Object o : boats) {
            EntityBoat boat = (EntityBoat) o;
            if (boat.riddenByEntity instanceof EntityPlayer && rowing((EntityPlayer) boat.riddenByEntity)) {
                return (EntityPlayer) boat.riddenByEntity;
            }
        }
        return null;
    }

    /** The boat the player sits in, or null. */
    protected Entity boatOf(EntityPlayer player) {
        return player.ridingEntity instanceof EntityBoat ? player.ridingEntity : null;
    }

    protected static boolean rowing(EntityPlayer player) {
        return Math.abs(player.moveStrafing) > 0.0F || Math.abs(player.moveForward) > 0.0F;
    }

    @Override
    public boolean canContinueToUse() {
        return following != null && boatOf(following) != null && rowing(following);
    }

    @Override
    public void start() {
        following = rowerNearby();
        timeToRecalcPath = 0;
        alongside = false;
    }

    @Override
    public void stop() {
        following = null;
    }

    @Override
    public void tick() {
        if (--timeToRecalcPath > 0) {
            return;
        }
        timeToRecalcPath = adjustedTickDelay(10);
        if (!alongside) {
            // The block behind the player, one down: in the water by the boat.
            int[] behind = facing(following.rotationYaw + 180.0F);
            navigation().moveTo(
                MathHelper.floor_double(following.posX) + behind[0],
                MathHelper.floor_double(following.posY) - 1,
                MathHelper.floor_double(following.posZ) + behind[1],
                1.0D);
            if (mob.getDistanceToEntity(following) < 4.0F) {
                timeToRecalcPath = 0;
                alongside = true;
            }
        } else {
            Entity boat = boatOf(following);
            if (boat == null) {
                return;
            }
            double mx = boat.motionX;
            double mz = boat.motionZ;
            float yaw = mx * mx + mz * mz > 1e-4 ? (float) Math.toDegrees(Math.atan2(-mx, mz)) : following.rotationYaw;
            int[] ahead = facing(yaw);
            navigation().moveTo(
                MathHelper.floor_double(following.posX) + ahead[0] * 10,
                MathHelper.floor_double(following.posY) - 1,
                MathHelper.floor_double(following.posZ) + ahead[1] * 10,
                1.0D);
            if (mob.getDistanceToEntity(following) > 12.0F) {
                timeToRecalcPath = 0;
                alongside = false;
            }
        }
    }

    /** The horizontal direction nearest a yaw, as x and z steps. */
    private static int[] facing(float yaw) {
        switch (MathHelper.floor_double(yaw * 4.0F / 360.0F + 0.5D) & 3) {
            case 0:
                return new int[] { 0, 1 };
            case 1:
                return new int[] { -1, 0 };
            case 2:
                return new int[] { 0, -1 };
            default:
                return new int[] { 1, 0 };
        }
    }
}
