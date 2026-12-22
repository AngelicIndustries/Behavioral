package industries.angelic.behavioral.mixins.early.minecraft.client;

import net.minecraft.entity.EntityLivingBase;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import industries.angelic.behavioral.entity.MobLocomotion;

/** handleHealthUpdate is stripped on dedicated servers, so this hook must be registered on the client only. */
@Mixin(EntityLivingBase.class)
public abstract class MixinLivingDamageGait {

    @WrapOperation(
        method = "handleHealthUpdate",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/entity/EntityLivingBase;limbSwingAmount:F",
            opcode = Opcodes.PUTFIELD),
        require = 1)
    private void behavioral$damageStatusDoesNotDriveGait(EntityLivingBase entity, float amount,
        Operation<Void> original) {
        original.call(entity, MobLocomotion.damageLimbAmount(entity.getClass(), entity.limbSwingAmount, amount));
    }
}
