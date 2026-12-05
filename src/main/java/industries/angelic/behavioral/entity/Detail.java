package industries.angelic.behavioral.entity;

import java.util.List;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;

/**
 * How often a brain thinks: the level of detail of Sunshine-Hill's "LOD Trader". A mob that something happens to, or
 * that a player is near, thinks every tick; farther off it thinks less often, keeping its body moving as it last
 * decided in between; out of every player's sight and idle, it stands and barely thinks. Timers a behaviour counts in
 * its own ticks run slower to match, so a far mob lives slower rather than skipping ahead.
 */
public enum Detail {

    /** Every tick. */
    FULL(1),
    /** Every other tick. */
    NEAR(2),
    /** Every fourth tick. */
    FAR(4),
    /** Once a second, standing still. */
    DORMANT(20);

    /** Whether brains use levels of detail at all; with this off they all think every tick. */
    public static boolean enabled = true;
    /** Within this many blocks of a player a brain thinks every tick. */
    public static int fullRange = 24;
    /** Within this many blocks it thinks every other tick. */
    public static int nearRange = 48;
    /** Within this many blocks it thinks every fourth tick; past it, it goes dormant. */
    public static int farRange = 96;

    /** Game ticks between thoughts. */
    public final int interval;

    Detail(int interval) {
        this.interval = interval;
    }

    /** The level for a mob by its distance to the nearest player in its world, ignoring what happens to it. */
    public static Detail byDistance(EntityLiving body) {
        double nearest = Double.MAX_VALUE;
        for (Object o : (List<?>) body.worldObj.playerEntities) {
            nearest = Math.min(nearest, body.getDistanceSqToEntity((EntityPlayer) o));
        }
        if (nearest <= (double) fullRange * fullRange) return FULL;
        if (nearest <= (double) nearRange * nearRange) return NEAR;
        if (nearest <= (double) farRange * farRange) return FAR;
        return DORMANT;
    }

    /**
     * Whether something happens to the mob that it must answer every tick: it has a target, was hurt, carries or rides
     * something, is led, or falls.
     */
    public static boolean engaged(EntityLiving body) {
        return body.getAttackTarget() != null || body.hurtTime > 0
            || body.getAITarget() != null && body.ticksExisted - body.func_142015_aE() < 100
            || body.riddenByEntity != null
            || body.ridingEntity != null
            || body.getLeashed()
            || body.fallDistance > 1;
    }
}
