package industries.angelic.behavioral.mixins.early.minecraft;

import java.util.List;

import net.minecraft.entity.EnumCreatureType;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;
import net.minecraftforge.event.ForgeEventFactory;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import industries.angelic.behavioral.entity.NaturalSpawns;

/** Supply vertical habitats before Forge listeners, then filter before the caller draws a species. */
@Mixin(value = ForgeEventFactory.class, remap = false)
public abstract class MixinPotentialSpawns {

    @ModifyVariable(method = "getPotentialSpawns", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private static List<SpawnListEntry> behavioral$layers(List<SpawnListEntry> entries, WorldServer world,
        EnumCreatureType type, int x, int y, int z, List<SpawnListEntry> original) {
        return NaturalSpawns.withLayers(entries, world, type, x, y, z);
    }

    @ModifyReturnValue(method = "getPotentialSpawns", at = @At("RETURN"), require = 1)
    private static List<SpawnListEntry> behavioral$filter(List<SpawnListEntry> entries, WorldServer world,
        EnumCreatureType type, int x, int y, int z) {
        return NaturalSpawns.filter(entries, world, x, y, z);
    }
}
