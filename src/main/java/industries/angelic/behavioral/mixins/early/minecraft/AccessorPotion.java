package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.potion.Potion;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Potion.class)
public interface AccessorPotion {

    @Mutable
    @Accessor("potionTypes")
    static void behavioral$setPotionTypes(Potion[] effects) {
        throw new AssertionError();
    }
}
