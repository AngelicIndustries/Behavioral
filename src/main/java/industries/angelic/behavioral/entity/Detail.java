package industries.angelic.behavioral.entity;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityLiving;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityLivingBase;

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
    /** Whether dormant mobs also skip most of their own update. */
    public static boolean dormantSleep = true;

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
     * Whether a mob is awake, not dormant: for other mods to count, such as a spawner keeping its caps to the mobs near
     * players. A mob without a brain counts as awake within {@link #farRange} of a player; with levels of detail off,
     * every mob is awake.
     */
    public static boolean awake(Entity entity) {
        if (!enabled) return true;
        Brain<?> brain = Hosts.brainOf(entity);
        if (brain != null) return brain.detail() != DORMANT;
        for (Object o : (List<?>) entity.worldObj.playerEntities) {
            if (entity.getDistanceSqToEntity((EntityPlayer) o) <= (double) farRange * farRange) return true;
        }
        return false;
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

    /**
     * Whether a mob skips its own update this tick, movement, collisions and timers included, as Spigot's entity
     * activation range skips far entities: a dormant mob does, waking once a second so its brain notices a player
     * coming, and whenever it burns, is hurt, has a potion effect, moves fast or is engaged. A despawnable one still
     * ages
     * and checks for players every tick, so despawning, and with it the mob caps, keeps vanilla's pace; babies keep
     * growing up.
     */
    public static boolean sleeps(Entity entity) {
        if (!enabled || !dormantSleep || !(entity instanceof EntityLiving) || entity.worldObj.isRemote) return false;
        EntityLiving body = (EntityLiving) entity;
        Brain<?> brain = Hosts.brainOf(body);
        if (brain == null || brain.detail() != DORMANT
            || brain.behavior()
                .fullDetail())
            return false;
        if ((body.worldObj.getTotalWorldTime() + body.getEntityId()) % DORMANT.interval == 0) return false;
        if (engaged(body) || body.isBurning()
            || body.hurtResistantTime > 0
            || !body.getActivePotionEffects()
                .isEmpty()
            || Math.abs(body.motionY) > 0.1
            || body.motionX * body.motionX + body.motionZ * body.motionZ > 0.0025) return false;
        if (((AccessorEntityLiving) body).behavioral$canDespawn() && !body.isNoDespawnRequired()) {
            // Despawning keeps vanilla's pace: it ages and checks for players every tick, as its update would.
            AccessorEntityLivingBase base = (AccessorEntityLivingBase) body;
            base.behavioral$setEntityAge(base.behavioral$getEntityAge() + 1);
            ((AccessorEntityLiving) body).behavioral$despawnEntity();
            if (body.isDead) return false;
        }
        if (body instanceof EntityAgeable) {
            EntityAgeable ageable = (EntityAgeable) body;
            int age = ageable.getGrowingAge();
            if (age < 0) ageable.setGrowingAge(age + 1);
            else if (age > 0) ageable.setGrowingAge(age - 1);
        }
        return true;
    }
}
