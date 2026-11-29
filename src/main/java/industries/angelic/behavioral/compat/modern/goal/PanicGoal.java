package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.vanilla.ai.RandomPositions;

/** {@code PanicGoal}: while recently hurt or burning, runs to random spots nearby. */
public class PanicGoal<E extends EntityCreature> extends ModernGoal<E> {

    protected final double speedModifier;
    private Vec3 wanted;

    public PanicGoal(String path, NavProfile nav, double speedModifier) {
        super(path, nav);
        this.speedModifier = speedModifier;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (mob.getAITarget() == null && !mob.isBurning()) {
            return false;
        }
        wanted = RandomPositions.anywhere(mob, 5, 4);
        return wanted != null;
    }

    @Override
    public void start() {
        navigation().moveTo(wanted.xCoord + 0.5, wanted.yCoord, wanted.zCoord + 0.5, speedModifier);
    }

    @Override
    public boolean canContinueToUse() {
        return !navigation().isDone();
    }
}
