package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityEnderman;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import industries.angelic.behavioral.host.Hosts;

/**
 * The enderman turns to its target in {@code onLivingUpdate}, outside its AI tick. When a native port drives it, the
 * brain's look requests do that instead, so the brain stays the only writer of its rotation.
 */
@Mixin(EntityEnderman.class)
public abstract class MixinEntityEnderman {

    @Redirect(
        method = "onLivingUpdate",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/monster/EntityEnderman;faceEntity(Lnet/minecraft/entity/Entity;FF)V"))
    private void behavioral$face(EntityEnderman self, Entity target, float yaw, float pitch) {
        if (!Hosts.isPorted(self)) {
            ((EntityLiving) self).faceEntity(target, yaw, pitch);
        }
    }
}
