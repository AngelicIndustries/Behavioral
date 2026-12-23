package industries.angelic.behavioral.mixins.early.minecraft;

import java.util.List;

import net.minecraft.command.IEntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import industries.angelic.behavioral.entity.body.MultipartRegistry;

/**
 * Vanilla only finds an entity's parts when the entity's own box touches the search, which works for the ender
 * dragon, whose body covers its parts, but not for a serpent whose tail is far from its head. This also finds the
 * parts of entities whose own box missed, for server queries and for the client's aiming alike.
 */
@Mixin(Chunk.class)
public abstract class MixinChunk {

    @Shadow
    public List<?>[] entityLists;

    @Inject(method = "getEntitiesWithinAABBForEntity", at = @At("RETURN"))
    @SuppressWarnings({ "unchecked", "rawtypes" })
    private void behavioral$distantParts(Entity excluded, AxisAlignedBB box, List found, IEntitySelector selector,
        CallbackInfo ci) {
        int from = MathHelper.clamp_int(
            MathHelper.floor_double((box.minY - World.MAX_ENTITY_RADIUS) / 16.0D),
            0,
            entityLists.length - 1);
        int to = MathHelper.clamp_int(
            MathHelper.floor_double((box.maxY + World.MAX_ENTITY_RADIUS) / 16.0D),
            0,
            entityLists.length - 1);
        for (int k = from; k <= to; ++k) {
            List<?> list = entityLists[k];
            for (int l = 0; l < list.size(); ++l) {
                Entity entity = (Entity) list.get(l);
                Entity[] parts = entity.getParts();
                if (parts == null || entity == excluded || entity.boundingBox.intersectsWith(box)) {
                    // No parts, or vanilla already looked at them.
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
}
