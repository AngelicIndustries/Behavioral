package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.ItemMobSpawnEgg;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.host.Replacements;

/**
 * Vanilla looks for water in the body's box less 0.4 blocks at the top and bottom, which turns the box of a body
 * shorter than 0.8 inside out, so a small swimmer only counts as in water at some heights and its swimming stops
 * and starts. For ported bodies that short, the middle of the body counts instead, as in modern versions.
 *
 * <p>
 * It changes only the vertical shrink, so other mods can change the call too. Clients have no brains, so there a body
 * counts as ported when its class has a native behaviour; else its swim and splash would follow the inside-out box.
 */
@Mixin(Entity.class)
public abstract class MixinEntity {

    // ForgeHooks.onPickBlock checks creative mode and handles hotbar selection. Keep any existing result.
    @ModifyReturnValue(method = "getPickedResult", at = @At("RETURN"), remap = false)
    private ItemStack behavioral$pickEgg(ItemStack original) {
        return original != null ? original : ItemMobSpawnEgg.pick((Entity) (Object) this);
    }

    @ModifyArg(
        method = "handleWaterMovement",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/util/AxisAlignedBB;expand(DDD)Lnet/minecraft/util/AxisAlignedBB;"),
        index = 1)
    private double behavioral$waterBoxShrink(double y) {
        Entity self = (Entity) (Object) this;
        if (self.height < 0.8F && self instanceof EntityLivingBase && ported((EntityLivingBase) self)) {
            return -Math.max(0.0D, self.height / 2.0D - 0.01D);
        }
        return y;
    }

    /**
     * Vanilla steps down by the full step height even if a ceiling limited the rise. The step's collision list
     * omits the floor below the starting box, so rounding a lily pad's corner can send a walker through the floor.
     * The Y argument still holds the actual rise at the third read of stepHeight.
     */
    @ModifyExpressionValue(
        method = "moveEntity",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;stepHeight:F", ordinal = 2),
        require = 0)
    private float behavioral$stepDown(float height, double dx, double rise, double dz) {
        Entity self = (Entity) (Object) this;
        if (rise < 0 || rise >= height || !(self instanceof EntityLivingBase) || !ported((EntityLivingBase) self)) {
            return height;
        }
        // Rounding up even one ulp can start the next move inside the block.
        float down = (float) rise;
        return down > rise ? Math.nextDown(down) : down;
    }

    private static boolean ported(EntityLivingBase body) {
        if (!body.worldObj.isRemote) {
            return Hosts.isPorted(body);
        }
        Behavior<?> behavior = Replacements.forClass(body.getClass());
        return behavior != null && !behavior.isBridge();
    }
}
