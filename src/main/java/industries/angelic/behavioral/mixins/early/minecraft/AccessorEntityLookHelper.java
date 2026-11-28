package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.ai.EntityLookHelper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityLookHelper.class)
public interface AccessorEntityLookHelper {

    @Accessor("posX")
    double behavioral$getX();

    @Accessor("posY")
    double behavioral$getY();

    @Accessor("posZ")
    double behavioral$getZ();

    @Accessor("deltaLookYaw")
    float behavioral$getYawRate();

    @Accessor("deltaLookPitch")
    float behavioral$getPitchRate();

    @Accessor("isLooking")
    boolean behavioral$isLooking();

    @Accessor("isLooking")
    void behavioral$setLooking(boolean looking);
}
