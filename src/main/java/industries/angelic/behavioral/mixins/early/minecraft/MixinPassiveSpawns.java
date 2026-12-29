package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.EnumCreatureType;
import net.minecraft.world.SpawnerAnimals;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import industries.angelic.behavioral.entity.NaturalSpawns;

@Mixin(SpawnerAnimals.class)
public abstract class MixinPassiveSpawns {

    // Vanilla picks a pack before it knows Y. Reject a placement before constructing the mob, so it can retry.
    @WrapOperation(
        method = "performWorldGenSpawning",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/SpawnerAnimals;canCreatureTypeSpawnAtLocation(Lnet/minecraft/entity/EnumCreatureType;Lnet/minecraft/world/World;III)Z"),
        require = 1)
    private static boolean behavioral$placement(EnumCreatureType type, World world, int x, int y, int z,
        Operation<Boolean> original, @Local SpawnListEntry entry) {
        return NaturalSpawns.allows(entry.entityClass, y, world.provider.dimensionId)
            && original.call(type, world, x, y, z);
    }
}
