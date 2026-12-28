package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.tileentity.MobSpawnerBaseLogic;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import industries.angelic.behavioral.entity.NaturalSpawns;

@Mixin(MobSpawnerBaseLogic.class)
public abstract class MixinBlockSpawner {

    @WrapMethod(method = "updateSpawner")
    private void behavioral$vanillaSpawner(Operation<Void> original) {
        NaturalSpawns.blockSpawnerTick(() -> original.call());
    }
}
