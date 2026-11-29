package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityAISit;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityTameable;

/**
 * {@code SitWhenOrderedToGoal}: a tamed pet on dry ground sits while its owner told it to, unless its owner nearby is
 * under attack, and sits anyway while its owner is away. The order is the pet's vanilla sit order
 * ({@code aiSit.setSitting}), which modern versions call {@code setOrderedToSit}.
 */
public class SitWhenOrderedToGoal<E extends EntityTameable> extends ModernGoal<E> {

    public SitWhenOrderedToGoal(String path, NavProfile nav) {
        super(path, nav);
        setFlags(EnumSet.of(Flag.JUMP, Flag.MOVE));
    }

    /** {@code isOrderedToSit()}. */
    public static boolean isOrderedToSit(EntityTameable pet) {
        return ((AccessorEntityAISit) ((AccessorEntityTameable) pet).behavioral$getSitGoal())
            .behavioral$isOrderedToSit();
    }

    @Override
    public boolean canContinueToUse() {
        return isOrderedToSit(mob);
    }

    @Override
    public boolean canUse() {
        if (!mob.isTamed() || mob.isInWater() || !mob.onGround) {
            return false;
        }
        EntityLivingBase owner = mob.getOwner();
        if (owner == null) {
            return true;
        }
        return (mob.getDistanceSqToEntity(owner) >= 144.0D || owner.getAITarget() == null) && isOrderedToSit(mob);
    }

    @Override
    public void start() {
        navigation().stop();
        mob.setSitting(true);
    }

    @Override
    public void stop() {
        mob.setSitting(false);
    }
}
