package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** {@code FloatGoal}: keeps the head above water and lava. */
public class FloatGoal<E extends EntityLiving> extends ModernGoal<E> {

    public FloatGoal(String path, NavProfile nav) {
        super(path, nav);
        setFlags(EnumSet.of(Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        return mob.isInWater() || mob.handleLavaMovement();
    }

    @Override
    public void tick() {
        if (random().nextFloat() < 0.8F) {
            jumpControl().jump();
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}
