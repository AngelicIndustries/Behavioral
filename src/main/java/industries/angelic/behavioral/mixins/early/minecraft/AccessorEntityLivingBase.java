package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.EntityLivingBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityLivingBase.class)
public interface AccessorEntityLivingBase {

    @Invoker("isAIEnabled")
    boolean behavioral$isAIEnabled();

    @Invoker("updateAITick")
    void behavioral$updateAITick();

    @Invoker("updateEntityActionState")
    void behavioral$updateEntityActionState();

    @Invoker("updateAITasks")
    void behavioral$updateAITasks();

    @Accessor("isJumping")
    boolean behavioral$isJumping();

    @Accessor("entityAge")
    int behavioral$getEntityAge();

    @Accessor("entityAge")
    void behavioral$setEntityAge(int age);
}
