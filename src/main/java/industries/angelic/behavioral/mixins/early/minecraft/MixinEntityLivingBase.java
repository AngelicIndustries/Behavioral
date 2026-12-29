package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Detail;
import industries.angelic.behavioral.entity.body.MultipartRegistry;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.host.Replacements;

/**
 * Runs a replacing brain instead of a mob's whole AI tick, on both of 1.7.10's AI paths. Replacing at the call site
 * also skips whatever a mob's own {@code updateAITasks} or {@code updateEntityActionState} override does, so the
 * replacement owns all of it.
 */
@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBase {

    @Shadow
    protected abstract void updateAITasks();

    @Shadow
    protected abstract void updateEntityActionState();

    @Redirect(
        method = "onLivingUpdate",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;updateAITasks()V"))
    private void behavioral$newAi(EntityLivingBase self) {
        if (!Hosts.replaceAiTick(self)) {
            updateAITasks();
        }
    }

    @Redirect(
        method = "onLivingUpdate",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;updateEntityActionState()V"))
    private void behavioral$oldAi(EntityLivingBase self) {
        if (!Hosts.replaceAiTick(self)) {
            updateEntityActionState();
        }
    }

    // The tracker already interpolated the server's height. The client has no motor to
    // counter water gravity, so applying that velocity again sinks a resting mob between packets.
    @Inject(method = "moveEntityWithHeading", at = @At("HEAD"))
    private void behavioral$trackSwimHeight(float strafe, float forward, CallbackInfo ci) {
        EntityLivingBase self = (EntityLivingBase) (Object) this;
        if (!self.worldObj.isRemote || !(self instanceof EntityLiving)
            || !self.isInWater()
            || self.riddenByEntity != null
            || self.ridingEntity != null) return;
        Behavior<?> behavior = Replacements.forClass(self.getClass());
        if (behavior != null && behavior.floatsAtSurface()) self.motionY = 0;
    }

    /** Pushing the mobs around it is a scan of them all; a far one does it when it thinks. */
    @WrapOperation(
        method = "onLivingUpdate",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;collideWithNearbyEntities()V"))
    private void behavioral$push(EntityLivingBase self, Operation<Void> push) {
        if (!Detail.pushes(self)) return;
        if (self.worldObj.isRemote) push.call(self);
        else MultipartRegistry.withoutDistantParts(() -> push.call(self));
    }

    /** Old AI snaps the head to the body after its tick; a brain's look controller owns the head instead. */
    @Redirect(
        method = "onLivingUpdate",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/entity/EntityLivingBase;rotationYawHead:F",
            opcode = Opcodes.PUTFIELD))
    private void behavioral$oldAiHead(EntityLivingBase self, float yaw) {
        if (!Hosts.isReplaced(self)) {
            self.rotationYawHead = yaw;
        }
    }
}
