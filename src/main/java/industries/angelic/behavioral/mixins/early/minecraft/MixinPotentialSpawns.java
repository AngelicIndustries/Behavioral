package industries.angelic.behavioral.mixins.early.minecraft;

import java.util.List;

import net.minecraft.entity.EnumCreatureType;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;
import net.minecraftforge.event.ForgeEventFactory;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import industries.angelic.behavioral.entity.NaturalSpawns;

/** After Forge listeners, before the caller's weighted draw (including RiftFlux). */
@Mixin(value = ForgeEventFactory.class, remap = false)
public abstract class MixinPotentialSpawns {

    @ModifyReturnValue(method = "getPotentialSpawns", at = @At("RETURN"), require = 1)
    private static List<SpawnListEntry> behavioral$filter(List<SpawnListEntry> entries, WorldServer world,
        EnumCreatureType type, int x, int y, int z) {
        return NaturalSpawns.filter(entries, y, world.provider.dimensionId);
    }
}
