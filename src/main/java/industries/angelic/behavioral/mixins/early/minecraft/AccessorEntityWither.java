package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityWither;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The wither's side heads and its block breaking, which vanilla runs in its own AI tick. */
@Mixin(EntityWither.class)
public interface AccessorEntityWither {

    /** Per side head, the tick it may next pick a target or fire. */
    @Accessor("field_82223_h")
    int[] behavioral$getHeadCooldowns();

    /** Per side head, how many turns it went without firing; past 15 it fires somewhere at random. */
    @Accessor("field_82224_i")
    int[] behavioral$getIdleShots();

    /** Ticks until it breaks the blocks around it, set when it is hurt. */
    @Accessor("field_82222_j")
    int behavioral$getBlockBreakCounter();

    @Accessor("field_82222_j")
    void behavioral$setBlockBreakCounter(int ticks);

    /** Fires a skull from a head at an entity. */
    @Invoker("func_82216_a")
    void behavioral$shootAt(int head, EntityLivingBase target);

    /** Fires a skull from a head at a point, a blue one if {@code dangerous}. */
    @Invoker("func_82209_a")
    void behavioral$shootAt(int head, double x, double y, double z, boolean dangerous);
}
