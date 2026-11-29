package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import industries.angelic.behavioral.host.Hosts;

/**
 * Vanilla looks for water in the body's box less 0.4 blocks at the top and bottom, which turns the box of a body
 * shorter than 0.8 inside out, so a small swimmer only counts as in water at some heights and its swimming stops
 * and starts. For ported bodies that short, the middle of the body counts instead, as in modern versions.
 */
@Mixin(Entity.class)
public abstract class MixinEntity {

    @Redirect(
        method = "handleWaterMovement",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/util/AxisAlignedBB;expand(DDD)Lnet/minecraft/util/AxisAlignedBB;"))
    private AxisAlignedBB behavioral$waterBox(AxisAlignedBB box, double x, double y, double z) {
        Entity self = (Entity) (Object) this;
        if (self.height < 0.8F && self instanceof EntityLivingBase && Hosts.isPorted((EntityLivingBase) self)) {
            return box.expand(x, -Math.max(0.0D, self.height / 2.0D - 0.01D), z);
        }
        return box.expand(x, y, z);
    }
}
