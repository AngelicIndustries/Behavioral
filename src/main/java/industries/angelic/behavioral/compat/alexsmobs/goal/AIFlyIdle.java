package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.EnumSet;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLeavesBase;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.alexsmobs.Flier;
import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * The idle flight Alex's Mobs' birds each write for themselves ({@code AIFlyIdle}, {@code AIWanderIdle}): on the
 * ground, one chance in {@code chance} a check to walk somewhere or take off; in the air, flight from one spot in view
 * to the next, 5 to 9 blocks ahead and 5 to 9 above the ground, until after {@code maxFlight} ticks, or one time
 * in five before, it flies down to ground ahead and lands. Over water or the void it keeps flying. Flags: move.
 *
 * <p>
 * Better than the originals: it flies down to ground ahead that it can see and lands there, where theirs walk
 * there by a flying navigator, or descend straight down from wherever they are; spots ahead within 60 degrees keep
 * the flight smooth.
 */
public class AIFlyIdle<E extends EntityCreature & Flier> extends ModernGoal<E> {

    protected final int chance;
    protected final int maxFlight;
    private boolean flightTarget;
    private boolean landing;
    private Vec3 wanted;

    public AIFlyIdle(String path, NavProfile nav) {
        this(path, nav, 45, 200);
    }

    public AIFlyIdle(String path, NavProfile nav, int chance, int maxFlight) {
        super(path, nav);
        this.chance = chance;
        this.maxFlight = maxFlight;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        EntityLivingBase target = mob.getAttackTarget();
        if (mob.riddenByEntity != null || mob.ridingEntity != null || target != null && target.isEntityAlive()) {
            return false;
        }
        if (!mob.isFlying() && random().nextInt(Math.max(1, chance)) != 0) {
            return false;
        }
        if (mob.onGround) {
            flightTarget = random().nextBoolean();
            landing = false;
        } else {
            // In the air it lands after its time is up, and one time in five before.
            flightTarget = true;
            landing = mob.getTimeFlying() >= maxFlight || random().nextInt(5) == 0;
        }
        wanted = getPosition();
        return wanted != null;
    }

    protected Vec3 getPosition() {
        if (isOverWaterOrVoid()) {
            flightTarget = true;
            landing = false;
        }
        if (!flightTarget) {
            return RandomPos.find(mob, navProfile(), 10, 7, RandomPos.Where.LAND);
        }
        return landing ? landingSpot() : spotInView();
    }

    @Override
    public void start() {
        if (flightTarget) {
            mob.setFlying(true);
            moveControl().setWantedPosition(wanted.xCoord, wanted.yCoord, wanted.zCoord, 1.0D);
        } else {
            navigation().moveTo(wanted.xCoord, wanted.yCoord, wanted.zCoord, 1.0D);
        }
    }

    @Override
    public void tick() {
        if (flightTarget) {
            moveControl().setWantedPosition(wanted.xCoord, wanted.yCoord, wanted.zCoord, 1.0D);
        } else {
            navigation().moveTo(wanted.xCoord, wanted.yCoord, wanted.zCoord, 1.0D);
        }
        if (mob.isFlying() && mob.onGround && (landing || !flightTarget || mob.getTimeFlying() > 10)) {
            mob.setFlying(false);
        }
    }

    @Override
    public boolean canContinueToUse() {
        if (landing) {
            // Until it touches down, or gives up after 10 seconds.
            return mob.isFlying() && mob.getTimeFlying() < maxFlight + 200;
        }
        if (flightTarget) {
            return mob.isFlying() && mob.getDistanceSq(wanted.xCoord, wanted.yCoord, wanted.zCoord) > 5.0D;
        }
        return !navigation().isDone() && mob.riddenByEntity == null;
    }

    @Override
    public void stop() {
        if (!flightTarget) {
            navigation().stop();
        }
    }

    /** {@code getBlockInViewAway}: a spot 5 to 9 blocks ahead, 5 to 9 above the ground, that the mob can see. */
    protected Vec3 spotInView() {
        double radius = 5 + random().nextInt(5);
        double[] at = ahead(radius);
        int ground = groundBelow(at[0], mob.posY, at[1]);
        int above = 5 + random().nextInt(5);
        Block top = mob.worldObj.getBlock(MathHelper.floor_double(at[0]), ground, MathHelper.floor_double(at[1]));
        if (top instanceof BlockLeavesBase) {
            above = 1 + random().nextInt(3);
        }
        Vec3 spot = Vec3.createVectorHelper(at[0], ground + 1 + above, at[1]);
        return sees(spot) && mob.getDistanceSq(spot.xCoord, spot.yCoord, spot.zCoord) > 1.0D ? spot : null;
    }

    /** Ground 10 to 24 blocks ahead that the mob can see, to land on. */
    protected Vec3 landingSpot() {
        double[] at = ahead(10 + random().nextInt(15));
        int ground = groundBelow(at[0], mob.posY, at[1]);
        if (ground < 1) {
            return null;
        }
        // Aimed half a block into the ground, so a body without gravity meets it and stands.
        Vec3 spot = Vec3.createVectorHelper(at[0], ground + 0.5, at[1]);
        return sees(spot.addVector(0, 1.0, 0)) ? spot : null;
    }

    /** A point {@code radius} blocks off within 60 degrees of where the body faces. */
    private double[] ahead(double radius) {
        double yaw = Math.toRadians(mob.renderYawOffset + (random().nextFloat() * 2 - 1) * 60.0F);
        return new double[] { mob.posX - Math.sin(yaw) * radius, mob.posZ + Math.cos(yaw) * radius };
    }

    /** The highest solid or liquid block at or below this height, or 0. */
    private int groundBelow(double x, double y, double z) {
        World world = mob.worldObj;
        int bx = MathHelper.floor_double(x);
        int bz = MathHelper.floor_double(z);
        int by = Math.min(MathHelper.floor_double(y), world.getHeight() - 1);
        while (by > 0 && world.isAirBlock(bx, by, bz)) {
            by--;
        }
        return by;
    }

    private boolean sees(Vec3 spot) {
        Vec3 eyes = Vec3.createVectorHelper(mob.posX, mob.posY + mob.getEyeHeight(), mob.posZ);
        return mob.worldObj.rayTraceBlocks(eyes, spot) == null;
    }

    protected boolean isOverWaterOrVoid() {
        World world = mob.worldObj;
        int x = MathHelper.floor_double(mob.posX);
        int z = MathHelper.floor_double(mob.posZ);
        int y = MathHelper.floor_double(mob.posY);
        while (y > 0 && world.isAirBlock(x, y, z)) {
            y--;
        }
        return y <= 0 || world.getBlock(x, y, z)
            .getMaterial()
            .isLiquid();
    }
}
