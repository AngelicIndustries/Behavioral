package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.util.AxisAlignedBB;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/**
 * Vanilla lets a player hit or use an entity only within 6 blocks of the entity's feet, measured from the player's.
 * That refuses every click on a big body or one of its parts from above or from its far end, though the client aimed
 * at it within its own reach: a part 9 blocks tall has its feet 9 blocks under a swimmer at its back. This also
 * takes the distance from the player's eyes to the nearest point of the entity's box, and the lesser of the two.
 */
@Mixin(NetHandlerPlayServer.class)
public abstract class MixinNetHandlerPlayServer {

    @WrapOperation(
        method = "processUseEntity",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/player/EntityPlayerMP;getDistanceSqToEntity(Lnet/minecraft/entity/Entity;)D"))
    private double behavioral$reachToItsBox(EntityPlayerMP player, Entity target, Operation<Double> original) {
        double feet = original.call(player, target);
        AxisAlignedBB box = target.boundingBox;
        if (box == null) return feet;
        double x = player.posX, y = player.posY + player.getEyeHeight(), z = player.posZ;
        double dx = Math.max(0, Math.max(box.minX - x, x - box.maxX)),
            dy = Math.max(0, Math.max(box.minY - y, y - box.maxY)),
            dz = Math.max(0, Math.max(box.minZ - z, z - box.maxZ));
        return Math.min(feet, dx * dx + dy * dy + dz * dz);
    }
}
