package industries.angelic.behavioral.compat.alexsmobs;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;

/** Alex's Mobs' {@code ITargetsDroppedItems}: a mob that goes for items on the ground. */
public interface TargetsDroppedItems {

    boolean canTargetItem(ItemStack stack);

    /** Takes one of the item, which the goal then removes from the stack on the ground. */
    void onGetItem(EntityItem item);

    default void onFindTarget(EntityItem item) {}

    /** The squared distance the item is taken from. */
    default double getMaxDistToItem() {
        return 2.0D;
    }
}
