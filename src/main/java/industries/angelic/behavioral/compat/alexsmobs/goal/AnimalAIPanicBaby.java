package industries.angelic.behavioral.compat.alexsmobs.goal;

import net.minecraft.entity.EntityAgeable;

import industries.angelic.behavioral.compat.modern.goal.PanicGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** {@code AnimalAIPanicBaby}: {@code PanicGoal} for babies only; adults stand and fight. */
public class AnimalAIPanicBaby<E extends EntityAgeable> extends PanicGoal<E> {

    public AnimalAIPanicBaby(String path, NavProfile nav, double speed) {
        super(path, nav, speed);
    }

    @Override
    public boolean canUse() {
        return mob.isChild() && super.canUse();
    }
}
