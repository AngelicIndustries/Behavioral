package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.ai.EntityAIControlledByPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The boost state of vanilla's ridden-pig goal, which a carrot on a stick sets through
 * {@code EntityPig.getAIControlledByPlayer().boostSpeed()} when the goal's speed is high enough; the port keeps its
 * speed and boost there too.
 */
@Mixin(EntityAIControlledByPlayer.class)
public interface AccessorEntityAIControlledByPlayer {

    @Accessor("currentSpeed")
    void behavioral$setCurrentSpeed(float speed);

    @Accessor("speedBoosted")
    boolean behavioral$isSpeedBoosted();

    @Accessor("speedBoosted")
    void behavioral$setSpeedBoosted(boolean boosted);

    @Accessor("speedBoostTime")
    int behavioral$getSpeedBoostTime();

    @Accessor("speedBoostTime")
    void behavioral$setSpeedBoostTime(int ticks);

    @Accessor("maxSpeedBoostTime")
    int behavioral$getMaxSpeedBoostTime();
}
