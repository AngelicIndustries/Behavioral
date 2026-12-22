package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.EntityLivingBase;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import industries.angelic.behavioral.entity.MobLocomotion;

/** Damage must not restart a resting swimmer's gait. */
@Mixin(EntityLivingBase.class)
public abstract class MixinLivingDamageGait {

    @WrapOperation(
        method = "attackEntityFrom",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/entity/EntityLivingBase;limbSwingAmount:F",
            opcode = Opcodes.PUTFIELD),
        require = 1)
    private void behavioral$damageDoesNotDriveGait(EntityLivingBase entity, float amount, Operation<Void> original) {
        original.call(entity, MobLocomotion.damageLimbAmount(entity.getClass(), entity.limbSwingAmount, amount));
    }
}
