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
     * A spot 3 to 5 blocks off along the line of flight: away from the attacker, or onward without one, turned by up to
     * 60 degrees at random but never more than 90 degrees from the way the mob is going. The turns centre on the line
     * of flight instead of adding up, so the mob zigzags away. Modern versions take any spot within 5, half of them
     * behind the mob, which a mob turning at a believable rate can only reach by a U-turn or a loop, so its panic
     * becomes running in circles, squares and triangles.
     */
    protected boolean findRandomPosition() {
        double speed = Math.sqrt(mob.motionX * mob.motionX + mob.motionZ * mob.motionZ);
        double going = speed > 0.05 ? Math.atan2(mob.motionZ, mob.motionX)
            : Math.atan2(Math.cos(Math.toRadians(mob.rotationYaw)), -Math.sin(Math.toRadians(mob.rotationYaw)));
        EntityLivingBase attacker = mob.getAITarget();
        double flight = attacker == null ? going : Math.atan2(mob.posZ - attacker.posZ, mob.posX - attacker.posX);
        Vec3 detour = null;
        for (int i = 0; i < 8; i++) {
            double angle = flight + (random().nextDouble() * 2 - 1) * Math.toRadians(60);
            double turn = Math.IEEEremainder(angle - going, 2 * Math.PI);
            // While a blow's knockback carries it, its motion isn't its own choice.
            if (mob.hurtTime == 0 && Math.abs(turn) > Math.PI / 2) {
                angle = going + Math.copySign(Math.PI / 2, turn);
            }
            double distance = 3 + random().nextDouble() * 2;
            Vec3 spot = RandomPos.settle(
                mob,
                navProfile(),
                mob.posX + Math.cos(angle) * distance,
                mob.posY,
                mob.posZ + Math.sin(angle) * distance,
                4,
                RandomPos.Where.ANY);
            if (spot == null) continue;
            double dx = spot.xCoord - mob.posX, dz = spot.zCoord - mob.posZ;
            if (Math.hypot(dx, dz) < 2.5) continue;
            // Clipping a sharp turn and snapping to a block can put the destination back toward the attacker.
            if (attacker != null && dx * (mob.posX - attacker.posX) + dz * (mob.posZ - attacker.posZ) < 0) continue;
            // A spot just beyond a wall can send it around the end and straight back. Prefer a clear dash.
            double height = mob.getEyeHeight();
            if (mob.worldObj.rayTraceBlocks(
                Vec3.createVectorHelper(mob.posX, mob.posY + height, mob.posZ),
                Vec3.createVectorHelper(spot.xCoord, spot.yCoord + height, spot.zCoord)) != null) {
                if (detour == null) detour = spot;
                continue;
            }
            wanted = spot;
            return true;
        }
        wanted = detour != null ? detour : RandomPos.find(mob, navProfile(), 5, 4, RandomPos.Where.ANY);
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

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        // A fast mob can run right through the arrival area between selector checks. Finish the dash while
        // it is close, before it turns back to stand on the spot. Burning mobs still need to reach water.
        if (!mob.isBurning() && mob.getDistanceSq(wanted.xCoord, wanted.yCoord, wanted.zCoord) < 1.5 * 1.5) {
            navigation().stop();
        }
    }
}
