package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.ai.EntityJumpHelper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityJumpHelper.class)
public interface AccessorEntityJumpHelper {

    @Accessor("isJumping")
    boolean behavioral$isJumping();

    @Accessor("isJumping")
    void behavioral$setJumping(boolean jumping);
}
