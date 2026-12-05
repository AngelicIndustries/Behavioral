package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.WrapWithCondition;

import industries.angelic.behavioral.entity.Detail;
import industries.angelic.behavioral.host.Hosts;

/**
 * Halts a mob's brain when the mob leaves its world, whether its chunk unloaded or it died, so every task's stop
 * hook runs: a carried player is let go, a pull ends, a running goal resets.
 */
@Mixin(World.class)
public abstract class MixinWorld {

    @Inject(method = "onEntityRemoved", at = @At("HEAD"))
    private void behavioral$haltBrain(Entity entity, CallbackInfo ci) {
        Hosts.removed(entity);
    }

    /** A dormant mob that can't despawn skips its own update most ticks; see {@link Detail#sleeps}. */
    @WrapWithCondition(
        method = "updateEntityWithOptionalForce",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;onUpdate()V"))
    private boolean behavioral$awake(Entity entity) {
        return !Detail.sleeps(entity);
    }
}
