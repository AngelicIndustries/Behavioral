package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.function.Predicate;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.item.ItemStack;

import industries.angelic.behavioral.compat.modern.goal.TemptGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** {@code TameableAITempt}: {@code TemptGoal} that stops working once the mob is tamed. */
public class TameableAITempt<E extends EntityCreature> extends TemptGoal<E> {

    public TameableAITempt(String path, NavProfile nav, double speed, Predicate<ItemStack> items, boolean canScare) {
        super(path, nav, speed, items, canScare);
    }

    @Override
    public boolean canUse() {
        return super.canUse() && !(mob instanceof EntityTameable && ((EntityTameable) mob).isTamed());
    }
}
