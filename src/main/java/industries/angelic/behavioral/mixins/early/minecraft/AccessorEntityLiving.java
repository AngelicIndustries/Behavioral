package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.EntityLiving;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityLiving.class)
public interface AccessorEntityLiving {

    @Invoker("despawnEntity")
    void behavioral$despawnEntity();

    @Invoker("canDespawn")
    boolean behavioral$canDespawn();
}
