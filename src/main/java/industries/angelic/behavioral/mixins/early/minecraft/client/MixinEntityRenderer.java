package industries.angelic.behavioral.mixins.early.minecraft.client;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import industries.angelic.behavioral.entity.body.MultipartRegistry;

@Mixin(EntityRenderer.class)
public abstract class MixinEntityRenderer {

    @Shadow
    private Minecraft mc;

    @ModifyExpressionValue(
        method = "getMouseOver",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/WorldClient;getEntitiesWithinAABBExcludingEntity(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;"),
        require = 1)
    private List<Entity> behavioral$includeParts(List<Entity> candidates, float partialTicks) {
        EntityLivingBase viewer = mc.renderViewEntity;
        if (viewer == null || mc.playerController == null) return candidates;

        double reach = mc.playerController.extendedReach() ? 6
            : Math.min(mc.playerController.getBlockReachDistance(), 3);
        Vec3 look = viewer.getLook(partialTicks);
        AxisAlignedBB rayBounds = viewer.boundingBox
            .addCoord(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach)
            .expand(1, 1, 1);
        MultipartRegistry.addParts(mc.theWorld, rayBounds, candidates, Entity::canBeCollidedWith);
        return candidates;
    }
}
