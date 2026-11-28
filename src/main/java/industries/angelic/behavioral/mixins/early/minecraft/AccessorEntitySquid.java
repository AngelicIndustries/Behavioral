package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.passive.EntitySquid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntitySquid.class)
public interface AccessorEntitySquid {

    @Accessor("randomMotionVecX")
    void behavioral$setSwimX(float x);

    @Accessor("randomMotionVecY")
    void behavioral$setSwimY(float y);

    @Accessor("randomMotionVecZ")
    void behavioral$setSwimZ(float z);
}
