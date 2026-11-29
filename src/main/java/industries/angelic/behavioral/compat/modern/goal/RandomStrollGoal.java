package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.vanilla.ai.RandomPositions;

/**
 * {@code RandomStrollGoal}: one chance in {@code interval} to walk to a random spot. Subclasses override
 * {@link #getPosition()} for swimmers, flyers and ranged wanderers, as modern mobs do.
 */
public class RandomStrollGoal<E extends EntityCreature> extends ModernGoal<E> {

    protected final double speedModifier;
    protected int interval;
    private final boolean checkNoActionTime;
    private Vec3 wanted;

    public RandomStrollGoal(String path, NavProfile nav, double speedModifier) {
        this(path, nav, speedModifier, 120, true);
    }

    public RandomStrollGoal(String path, NavProfile nav, double speedModifier, int interval,
        boolean checkNoActionTime) {
        super(path, nav);
        this.speedModifier = speedModifier;
        this.interval = interval;
        this.checkNoActionTime = checkNoActionTime;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (mob.riddenByEntity != null || checkNoActionTime && mob.getAge() >= 100) {
            return false;
        }
        if (random().nextInt(Math.max(1, interval)) != 0) {
            return false;
        }
        wanted = getPosition();
        return wanted != null;
    }

    /** {@code DefaultRandomPos.getPos(mob, 10, 7)}. */
    protected Vec3 getPosition() {
        return RandomPositions.anywhere(mob, 10, 7);
    }

    @Override
    public boolean canContinueToUse() {
        return !navigation().isDone() && mob.riddenByEntity == null;
    }

    @Override
    public void start() {
        navigation().moveTo(wanted.xCoord + 0.5, wanted.yCoord, wanted.zCoord + 0.5, speedModifier);
    }

    @Override
    public void stop() {
        navigation().stop();
    }
}
