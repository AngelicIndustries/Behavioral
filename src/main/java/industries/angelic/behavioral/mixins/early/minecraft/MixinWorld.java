package industries.angelic.behavioral.mixins.early.minecraft;

import java.util.Collections;
import java.util.List;

import net.minecraft.command.IEntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import industries.angelic.behavioral.entity.Detail;
import industries.angelic.behavioral.entity.EntityIndex;
import industries.angelic.behavioral.host.Hosts;

/**
 * Halts a mob's brain when the mob leaves its world, whether its chunk unloaded or it died, so every task's stop
 * hook runs: a carried player is let go, a pull ends, a running goal resets.
 */
@Mixin(World.class)
public abstract class MixinWorld {

    @Unique
    private final EntityIndex behavioral$index = new EntityIndex();

    @Inject(method = "onEntityAdded", at = @At("HEAD"))
    private void behavioral$index(Entity entity, CallbackInfo ci) {
        behavioral$index.add(entity);
    }

    /** Only on the server's thread: clients search little, and their render thread may ask too. */
    @Inject(method = "selectEntitiesWithinAABB", at = @At("HEAD"), cancellable = true)
    private void behavioral$findByClass(Class<?> type, AxisAlignedBB box, IEntitySelector selector,
        CallbackInfoReturnable<List<Entity>> cir) {
        World self = (World) (Object) this;
        if (self.isRemote) return;
        List<Entity> found = behavioral$index.find(self, type, box, selector);
        if (found != null) cir.setReturnValue(found);
    }

    /** Movement looks for boats and the like in its way; with none in the world, that is a scan of every mob nearby. */
    @WrapOperation(
        method = "getCollidingBoundingBoxes",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;getEntitiesWithinAABBExcludingEntity(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;"))
    private List<?> behavioral$solidEntities(World self, Entity mover, AxisAlignedBB box, Operation<List<?>> scan) {
        return self.isRemote || mover == null || behavioral$index.mayStop(mover, box) ? scan.call(self, mover, box)
            : Collections.emptyList();
    }

    @Inject(method = "onEntityRemoved", at = @At("HEAD"))
    private void behavioral$haltBrain(Entity entity, CallbackInfo ci) {
        behavioral$index.remove(entity);
        Hosts.removed(entity);
    }

    /** A dormant mob skips its own update most ticks; see {@link Detail#sleeps}. */
    @WrapWithCondition(
        method = "updateEntityWithOptionalForce",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;onUpdate()V"))
    private boolean behavioral$awake(Entity entity) {
        return !Detail.sleeps(entity);
    }
}
