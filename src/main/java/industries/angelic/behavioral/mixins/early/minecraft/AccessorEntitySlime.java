package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.monster.EntitySlime;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntitySlime.class)
public interface AccessorEntitySlime {

    @Invoker("getJumpDelay")
    int behavioral$getJumpDelay();

    @Invoker("makesSoundOnJump")
    boolean behavioral$makesSoundOnJump();

    @Invoker("getJumpSound")
    String behavioral$getJumpSound();

    @Invoker("getSoundVolume")
    float behavioral$getSoundVolume();
}
