package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.monster.EntitySilverfish;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The silverfish's call for help, which its {@code attackEntityFrom} starts when it is hurt. */
@Mixin(EntitySilverfish.class)
public interface AccessorEntitySilverfish {

    @Accessor("allySummonCooldown")
    int behavioral$getAllySummonCooldown();

    @Accessor("allySummonCooldown")
    void behavioral$setAllySummonCooldown(int ticks);
}
