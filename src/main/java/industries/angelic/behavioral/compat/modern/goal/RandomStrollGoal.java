package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code RandomStrollGoal}: one chance in {@code interval} to walk to a random spot. Subclasses override
 * {@link #getPosition()} for swimmers, flyers and ranged wanderers, as modern mobs do, and may change
 * {@link #interval} or set {@link #trigger()} as modern's {@code forceTrigger}.
 */
public class RandomStrollGoal<E extends EntityLiving> extends ModernGoal<E> {

    protected final double speedModifier;
    protected int interval;
    private final boolean checkNoActionTime;
    private boolean forceTrigger;
    private Vec3 wanted;

    public RandomStrollGoal(String path, NavProfile nav, double speedModifier) {
        this(path, nav, speedModifier, 120, true);
    }

    public RandomStrollGoal(String path, NavProfile nav, double speedModifier, int interval) {
        this(path, nav, speedModifier, interval, true);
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
        if (mob.riddenByEntity != null) {
            return false;
        }
        if (!forceTrigger) {
            if (checkNoActionTime && mob.getAge() >= 100 || random().nextInt(Math.max(1, chance())) != 0) {
                return false;
            }
        }
        wanted = getPosition();
        if (wanted == null) {
            return false;
        }
        forceTrigger = false;
        return true;
    }

    /**
     * One check in how many starts it: modern's {@code reducedTickDelay(interval)}, so it starts about once per
     * {@code interval} ticks with checks every other tick. Goals that roll the interval itself, as several of Alex's
     * Mobs' do, start half as often.
     */
    protected int chance() {
        return reducedTickDelay(interval);
    }

    /** {@code DefaultRandomPos.getPos(mob, 10, 7)}: where its feet go. */
    protected Vec3 getPosition() {
        return RandomPos.find(mob, navProfile(), 10, 7, RandomPos.Where.ANY);
    }

    /** {@code trigger()}: the next check starts the goal without waiting for its chance. */
    public void trigger() {
        forceTrigger = true;
    }

    @Override
    public boolean canContinueToUse() {
        return !navigation().isDone() && mob.riddenByEntity == null;
    }

    @Override
    public void start() {
        navigation().moveTo(wanted.xCoord, wanted.yCoord, wanted.zCoord, speedModifier);
    }

    @Override
    public void stop() {
        navigation().stop();
    }
}
