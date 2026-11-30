package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code MoveToBlockGoal}: finds the nearest block passing {@link #isValidTarget} within range and walks onto or next
 * to it, for foraging, raiding and nesting goals. {@link #isReachedTarget()} tells subclasses when to act.
 */
public abstract class MoveToBlockGoal<E extends EntityCreature> extends ModernGoal<E> {

    protected final double speedModifier;
    protected int nextStartTick;
    protected int tryTicks;
    protected int blockX;
    protected int blockY;
    protected int blockZ;
    private boolean reachedTarget;
    private final int searchRange;
    private final int verticalSearchRange;

    public MoveToBlockGoal(String path, NavProfile nav, double speedModifier, int searchRange,
        int verticalSearchRange) {
        super(path, nav);
        this.speedModifier = speedModifier;
        this.searchRange = searchRange;
        this.verticalSearchRange = verticalSearchRange;
        setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
    }

    protected abstract boolean isValidTarget(World world, int x, int y, int z);

    @Override
    public boolean canUse() {
        if (nextStartTick > 0) {
            --nextStartTick;
            return false;
        }
        nextStartTick = reducedTickDelay(200 + random().nextInt(200));
        return findNearestBlock();
    }

    @Override
    public boolean canContinueToUse() {
        return tryTicks >= -1200 && tryTicks <= 1200 && isValidTarget(mob.worldObj, blockX, blockY, blockZ);
    }

    @Override
    public void start() {
        moveToTarget();
        tryTicks = 0;
    }

    protected void moveToTarget() {
        navigation().moveTo(blockX + 0.5D, blockY + 1, blockZ + 0.5D, speedModifier);
    }

    /** How close counts as there, squared. */
    public double acceptedDistance() {
        return 1.0D;
    }

    @Override
    public void tick() {
        double distance = mob.getDistanceSq(blockX + 0.5D, blockY + 1, blockZ + 0.5D);
        if (distance > acceptedDistance() * acceptedDistance()) {
            reachedTarget = false;
            ++tryTicks;
            if (tryTicks % 40 == 0) {
                moveToTarget();
            }
        } else {
            reachedTarget = true;
            --tryTicks;
        }
    }

    protected boolean isReachedTarget() {
        return reachedTarget;
    }

    protected boolean findNearestBlock() {
        int cx = MathHelper.floor_double(mob.posX);
        int cy = MathHelper.floor_double(mob.posY);
        int cz = MathHelper.floor_double(mob.posZ);
        for (int dy = 0; dy <= verticalSearchRange; dy = dy > 0 ? -dy : 1 - dy) {
            for (int r = 0; r < searchRange; ++r) {
                for (int dx = 0; dx <= r; dx = dx > 0 ? -dx : 1 - dx) {
                    for (int dz = dx < r && dx > -r ? r : 0; dz <= r; dz = dz > 0 ? -dz : 1 - dz) {
                        int x = cx + dx;
                        int y = cy + dy - 1;
                        int z = cz + dz;
                        if (mob.isWithinHomeDistance(x, y, z) && isValidTarget(mob.worldObj, x, y, z)) {
                            blockX = x;
                            blockY = y;
                            blockZ = z;
                            return true;
                        }
                    }
                }
            }
            if (dy > verticalSearchRange) {
                break;
            }
        }
        return false;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}
