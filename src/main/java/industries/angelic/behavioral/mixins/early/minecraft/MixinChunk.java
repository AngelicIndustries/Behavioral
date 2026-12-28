package industries.angelic.behavioral.mixins.early.minecraft;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.command.IEntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import industries.angelic.behavioral.entity.body.MultipartRegistry;
import industries.angelic.behavioral.entity.nav.WorldTerrain;

/**
 * Vanilla only finds an entity's parts when the entity's own box touches the search, which works for the ender
 * dragon, whose body covers its parts, but not for a serpent whose tail is far from its head. This also finds the
 * parts of entities whose own box missed, for server queries and for the client's aiming alike.
 */
@Mixin(Chunk.class)
public abstract class MixinChunk {

    @Shadow
    public World worldObj;

    /** The entities here that can have parts, so that a search doesn't go through every other entity for them. */
    @Unique
    private final List<Entity> behavioral$multiparts = new ArrayList<>(0);

    @Inject(method = "addEntity", at = @At("TAIL"))
    private void behavioral$added(Entity entity, CallbackInfo ci) {
        if (MultipartRegistry.hasParts(entity.getClass())) {
            behavioral$multiparts.add(entity);
        }
    }

    @Inject(method = "removeEntityAtIndex", at = @At("TAIL"))
    private void behavioral$removed(Entity entity, int section, CallbackInfo ci) {
        behavioral$multiparts.remove(entity);
    }

    @Inject(method = { "func_150807_a", "setBlockMetadata" }, at = @At("HEAD"))
    private void behavioral$blockChanged(CallbackInfoReturnable<Boolean> cir) {
        if (!worldObj.isRemote) {
            WorldTerrain.changed();
        }
    }

    @Inject(method = "onChunkUnload", at = @At("HEAD"))
    private void behavioral$unloaded(CallbackInfo ci) {
        if (!worldObj.isRemote) WorldTerrain.changed();
    }

    @Inject(method = "getEntitiesWithinAABBForEntity", at = @At("RETURN"))
    @SuppressWarnings({ "unchecked", "rawtypes" })
    private void behavioral$distantParts(Entity excluded, AxisAlignedBB box, List found, IEntitySelector selector,
        CallbackInfo ci) {
        if (behavioral$multiparts.isEmpty() || !MultipartRegistry.searchesParts(worldObj)) return;
        for (int i = 0; i < behavioral$multiparts.size(); i++) {
            Entity entity = behavioral$multiparts.get(i);
            Entity[] parts = entity.getParts();
            if (parts == null || entity == excluded || entity.boundingBox.intersectsWith(box)) {
                // No parts now, or vanilla already looked at them.
                continue;
            }
            AxisAlignedBB all = MultipartRegistry.partBounds(entity);
            if (all != null && !all.intersectsWith(box)) continue;
            for (Entity part : parts) {
                if (part != excluded && part.boundingBox.intersectsWith(box)
                    && (selector == null || selector.isEntityApplicable(part))) {
                    found.add(part);
                }
            }
        }
    }
}
