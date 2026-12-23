package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import industries.angelic.behavioral.host.Hosts;

/**
 * Hodgepodge keeps fractional coordinates when choosing a refuge. PathNavigate floors them but
 * PathEntity.isDestinationSame truncates them, rejecting a valid escape west or north of zero.
 * Match the navigator's block when a ported mob runs an injected vanilla avoidance goal.
 */
@Mixin(EntityAIAvoidEntity.class)
public abstract class MixinEntityAIAvoidEntity {

    @Shadow
    private EntityCreature theEntity;

    @ModifyArg(
        method = "shouldExecute",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/pathfinding/PathEntity;isDestinationSame(Lnet/minecraft/util/Vec3;)Z"),
        index = 0)
    private Vec3 behavioral$refugeCell(Vec3 refuge) {
        if ((refuge.xCoord >= 0 && refuge.zCoord >= 0) || !Hosts.isPorted(theEntity)) return refuge;
        return Vec3.createVectorHelper(
            MathHelper.floor_double(refuge.xCoord),
            refuge.yCoord,
            MathHelper.floor_double(refuge.zCoord));
    }
}
