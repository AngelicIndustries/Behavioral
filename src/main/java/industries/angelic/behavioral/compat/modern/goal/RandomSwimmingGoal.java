package industries.angelic.behavioral.compat.modern.goal;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** {@code RandomSwimmingGoal}: strolls to random spots in the water within 10 blocks across and 7 up or down. */
public class RandomSwimmingGoal<E extends EntityLiving> extends RandomStrollGoal<E> {

    public RandomSwimmingGoal(String path, NavProfile nav, double speedModifier, int interval) {
        super(path, nav, speedModifier, interval, true);
    }

    @Override
    protected Vec3 getPosition() {
        return RandomPos.find(mob, navProfile(), 10, 7, RandomPos.Where.WATER);
    }
}
