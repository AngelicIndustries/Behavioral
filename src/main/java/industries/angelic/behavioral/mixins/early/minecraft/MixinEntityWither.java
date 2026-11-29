package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.boss.EntityWither;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import industries.angelic.behavioral.host.Hosts;

/**
 * The wither turns its body to where it flies in {@code onLivingUpdate}, outside its AI tick. When a native port
 * drives it, the brain's motor does that instead, so the brain stays the only writer of its rotation.
 */
@Mixin(EntityWither.class)
public abstract class MixinEntityWither {

    @Redirect(
        method = "onLivingUpdate",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/entity/boss/EntityWither;rotationYaw:F",
            opcode = Opcodes.PUTFIELD))
    private void behavioral$turn(EntityWither self, float yaw) {
        if (!Hosts.isPorted(self)) {
            self.rotationYaw = yaw;
        }
    }
}
