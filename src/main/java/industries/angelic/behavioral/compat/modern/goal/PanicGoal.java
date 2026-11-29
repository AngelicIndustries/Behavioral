package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code PanicGoal}: while recently hurt or burning, runs to random spots within 5 blocks, or to water within 5 when
 * burning. Subclasses change {@link #shouldPanic()}, as modern mobs do.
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

    protected boolean findRandomPosition() {
        wanted = RandomPos.find(mob, navProfile(), 5, 4, RandomPos.Where.ANY);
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
