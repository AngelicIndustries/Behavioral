package industries.angelic.behavioral.entity;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.player.EntityPlayer;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityLiving;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityLivingBase;

/**
 * How often a brain thinks: the level of detail of Sunshine-Hill's "LOD Trader". A mob that something happens to, or
 * that a player is near, thinks every tick; farther off it thinks less often, keeping its body moving as it last
 * decided in between; out of every player's sight and idle, it stands and barely thinks. Timers a behaviour counts in
 * its own ticks run slower to match, so a far mob lives slower rather than skipping ahead.
 *
 * <p>
 * Like the trader, it spends a budget where players notice it most: once brains take more than {@link #budgetMillis} a
 * tick, mobs are judged as if they were farther off, up to {@link #MAX_LOAD} times, and those behind every player's
 * back farther still. What a mob does is only ever done less often for it: it never goes dormant for the load.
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
    /** What brains may take of a tick, in milliseconds, before mobs think less often to keep to it; 0 for no limit. */
    public static double budgetMillis = 5;
    /** The most the load can shorten the ranges by. */
    public static final double MAX_LOAD = 4;
    /** Within this many blocks of a player a brain thinks every tick whatever the load. */
    private static final double ALWAYS_FULL = 8;
    /** How much farther off a mob counts as when no player faces it, under load. */
    private static final double UNSEEN = 2;

    private static double load = 1;
    private static double meanMillis;
    private static long spentNanos;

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
        double noticed = Double.MAX_VALUE;
        for (Object o : (List<?>) body.worldObj.playerEntities) {
            EntityPlayer player = (EntityPlayer) o;
            double distance = body.getDistanceSqToEntity(player);
            nearest = Math.min(nearest, distance);
            if (load > 1) noticed = Math.min(noticed, faces(player, body) ? distance : distance * UNSEEN * UNSEEN);
        }
        if (nearest > (double) farRange * farRange) return DORMANT;
        noticed = load > 1 && nearest > ALWAYS_FULL * ALWAYS_FULL ? noticed * load * load : nearest;
        if (noticed <= (double) fullRange * fullRange) return FULL;
        return noticed <= (double) nearRange * nearRange ? NEAR : FAR;
    }

    /** Whether an entity is within 60 degrees of where a player looks, about what their screen shows. */
    private static boolean faces(EntityPlayer player, Entity entity) {
        double dx = entity.posX - player.posX, dz = entity.posZ - player.posZ;
        double yaw = Math.toRadians(player.rotationYawHead);
        return -Math.sin(yaw) * dx + Math.cos(yaw) * dz >= 0.5 * Math.sqrt(dx * dx + dz * dz);
    }

    /** How many times farther off than they are mobs count as, to keep brains within their budget; 1 at ease. */
    public static double load() {
        return load;
    }

    static void spent(long nanos) {
        spentNanos += nanos;
    }

    /** Settles what each server tick's brains took against the budget. */
    public static final class Clock {

        @SubscribeEvent
        public void onServerTick(TickEvent.ServerTickEvent event) {
            if (event.phase == TickEvent.Phase.END) settle();
        }
    }

    private static void settle() {
        meanMillis += (spentNanos / 1e6 - meanMillis) / 20;
        spentNanos = 0;
        load = !enabled || budgetMillis <= 0 ? 1
            : Math.max(1, Math.min(MAX_LOAD, load * (meanMillis > budgetMillis ? 1.02 : 0.99)));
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
        return fighting(body) || bound(body);
    }

    /** Whether it has a target or was hurt by someone lately. Under load, fights far from players go by distance. */
    static boolean fighting(EntityLiving body) {
        return body.getAttackTarget() != null
            || body.getAITarget() != null && body.ticksExisted - body.func_142015_aE() < 100;
    }

    static boolean bound(EntityLiving body) {
        return body.hurtTime > 0 || body.riddenByEntity != null
            || body.ridingEntity != null
            || body.getLeashed()
            || body.fallDistance > 1;
    }

    /** Whether a mob at this level thinks this tick. */
    boolean due(EntityLiving body) {
        return (body.worldObj.getTotalWorldTime() + body.getEntityId()) % interval == 0;
    }

    /** Whether a mob pushes those around it this tick: at every one near players, else when it thinks. */
    public static boolean pushes(EntityLivingBase body) {
        if (!enabled || !(body instanceof EntityLiving)) return true;
        Brain<?> brain = Hosts.brainOf(body);
        return brain == null || brain.behavior()
            .fullDetail()
            || brain.detail()
                .due((EntityLiving) body);
    }

    /**
     * Whether a mob skips its own update this tick, movement, collisions and timers included, as Spigot's entity
     * activation range skips far entities. A dormant mob does, waking once a second so its brain notices a player
     * coming; a far one that stands still does between its thoughts. Either updates whenever it burns, is hurt, has
     * a potion effect, moves fast or is engaged. A despawnable one still ages and checks for players every tick, so
     * despawning, and with it the mob caps, keeps vanilla's pace; babies keep growing up, and chickens laying.
     */
    public static boolean sleeps(Entity entity) {
        if (!enabled || !dormantSleep || !(entity instanceof EntityLiving) || entity.worldObj.isRemote) return false;
        EntityLiving body = (EntityLiving) entity;
        Brain<?> brain = Hosts.brainOf(body);
        if (brain == null || brain.detail() == FULL
            || brain.behavior()
                .fullDetail())
            return false;
        if (brain.detail()
            .due(body)) return false;
        // Near mobs are watched too closely; far ones only rest while they stand on something, going nowhere.
        if (brain.detail() == NEAR) return false;
        if (brain.detail() == FAR && (!body.onGround || body.isInWater()
            || body.moveForward != 0
            || body.moveStrafing != 0
            || ((AccessorEntityLivingBase) body).behavioral$isJumping())) return false;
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
        if (body instanceof EntityChicken && !body.isChild()) ((EntityChicken) body).timeUntilNextEgg--;
        if (body instanceof EntityAgeable) {
            EntityAgeable ageable = (EntityAgeable) body;
            int age = ageable.getGrowingAge();
            if (age < 0) ageable.setGrowingAge(age + 1);
            else if (age > 0) ageable.setGrowingAge(age - 1);
        }
        return true;
    }
}
