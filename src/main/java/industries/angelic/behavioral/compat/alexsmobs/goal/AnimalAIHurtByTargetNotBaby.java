package industries.angelic.behavioral.compat.alexsmobs.goal;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityAnimal;

import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code AnimalAIHurtByTargetNotBaby}: {@code HurtByTargetGoal} where a hurt baby calls the adults instead of
 * fighting, and babies aren't called.
 */
public class AnimalAIHurtByTargetNotBaby<E extends EntityAnimal> extends TargetGoals.HurtBy<E> {

    private final boolean alertOthers;

    public AnimalAIHurtByTargetNotBaby(String path, NavProfile nav, boolean alertOthers, Class<?>... ignoreDamageFrom) {
        super(path, nav, alertOthers, ignoreDamageFrom);
        this.alertOthers = alertOthers;
    }

    @Override
    public void start() {
        super.start();
        if (mob.isChild()) {
            if (!alertOthers) {
                alertOthers();
            }
            mob.setAttackTarget(null);
        }
    }

    @Override
    protected void alertOther(EntityCreature other, EntityLivingBase target) {
        if (!other.isChild()) {
            super.alertOther(other, target);
        }
    }
}
