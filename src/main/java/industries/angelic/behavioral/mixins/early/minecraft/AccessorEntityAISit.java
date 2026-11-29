package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.ai.EntityAISit;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityAISit.class)
public interface AccessorEntityAISit {

    /** Whether the owner told the pet to sit. */
    @Accessor("isSitting")
    boolean behavioral$isOrderedToSit();
}
