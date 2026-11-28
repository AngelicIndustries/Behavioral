package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.monster.EntityGhast;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityGhast.class)
public interface AccessorEntityGhast {

    @Accessor("explosionStrength")
    int behavioral$getExplosionStrength();
}
