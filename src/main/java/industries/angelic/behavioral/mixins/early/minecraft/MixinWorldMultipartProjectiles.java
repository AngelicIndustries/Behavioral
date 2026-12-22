package industries.angelic.behavioral.mixins.early.minecraft;

import java.util.List;

import net.minecraft.command.IEntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import industries.angelic.behavioral.entity.body.MultipartRegistry;

/** Vanilla only queries multipart children when the head intersects the ray. Include nearby rear hitboxes. */
@Mixin(World.class)
public abstract class MixinWorldMultipartProjectiles {

    @Inject(
        method = "getEntitiesWithinAABBExcludingEntity(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;Lnet/minecraft/command/IEntitySelector;)Ljava/util/List;",
        at = @At("RETURN"),
        require = 1)
    private void behavioral$projectileParts(Entity excluded, AxisAlignedBB bounds, IEntitySelector filter,
        CallbackInfoReturnable<List<Entity>> callback) {
        // No extra scans for ordinary AI or collision queries. Projectile queries remain spatially bounded.
        if (!(excluded instanceof IProjectile) && !(excluded instanceof EntityFireball)) return;
        World world = (World) (Object) this;
        List<Entity> result = callback.getReturnValue();
        MultipartRegistry.addParts(
            world,
            bounds,
            result,
            part -> part.canBeCollidedWith() && (filter == null || filter.isEntityApplicable(part)));
    }
}
