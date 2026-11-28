package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.ai.EntityMoveHelper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityMoveHelper.class)
public interface AccessorEntityMoveHelper {

    @Accessor("posX")
    double behavioral$getX();

    @Accessor("posY")
    double behavioral$getY();

    @Accessor("posZ")
    double behavioral$getZ();

    @Accessor("update")
    boolean behavioral$isUpdate();

    @Accessor("update")
    void behavioral$setUpdate(boolean update);
}
