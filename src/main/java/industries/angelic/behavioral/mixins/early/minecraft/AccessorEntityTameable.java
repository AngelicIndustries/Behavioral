package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.ai.EntityAISit;
import net.minecraft.entity.passive.EntityTameable;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityTameable.class)
public interface AccessorEntityTameable {

    /** The sit goal, which a player's click tells whether to sit. */
    @Accessor("aiSit")
    EntityAISit behavioral$getSitGoal();
}
