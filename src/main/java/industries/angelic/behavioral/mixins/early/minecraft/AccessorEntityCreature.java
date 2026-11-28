package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityCreature.class)
public interface AccessorEntityCreature {

    /** The old AI's target, which vanilla mechanics such as zombie pigmen's anger also set. */
    @Accessor("entityToAttack")
    Entity behavioral$getEntityToAttack();

    @Accessor("entityToAttack")
    void behavioral$setEntityToAttack(Entity target);

    @Invoker("isMovementCeased")
    boolean behavioral$isMovementCeased();

    @Invoker("findPlayerToAttack")
    Entity behavioral$findPlayerToAttack();

    @Invoker("attackEntity")
    void behavioral$attackEntity(Entity target, float distance);
}
