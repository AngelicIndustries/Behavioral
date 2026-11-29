package industries.angelic.behavioral.compat.modern;

import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

/**
 * Modern Minecraft's {@code NeutralMob}: a mob that stays angry at one entity for a while after being provoked. The
 * mob keeps the anger time and target; the rest are static helpers taking the mob, because default methods named
 * like {@code EntityLiving}'s would not survive obfuscation. Call {@link #updatePersistentAnger} from the mob's
 * living update, and save with {@link #write} and {@link #read}. Modern's game rules {@code universalAnger} (off) and
 * {@code forgiveDeadPlayers} (on) are read when a world defines them.
 */
public interface NeutralMob {

    int getRemainingPersistentAngerTime();

    void setRemainingPersistentAngerTime(int ticks);

    UUID getPersistentAngerTarget();

    void setPersistentAngerTarget(UUID target);

    /** Sets the anger time to the mob's random duration, e.g. 20 to 39 seconds for wolves. */
    void startPersistentAngerTimer();

    static void write(NeutralMob mob, NBTTagCompound tag) {
        tag.setInteger("AngerTime", mob.getRemainingPersistentAngerTime());
        if (mob.getPersistentAngerTarget() != null) {
            tag.setString(
                "AngryAt",
                mob.getPersistentAngerTarget()
                    .toString());
        }
    }

    static void read(NeutralMob mob, NBTTagCompound tag) {
        mob.setRemainingPersistentAngerTime(tag.getInteger("AngerTime"));
        UUID target = null;
        if (tag.hasKey("AngryAt")) {
            try {
                target = UUID.fromString(tag.getString("AngryAt"));
            } catch (IllegalArgumentException e) {
                target = null;
            }
        }
        mob.setPersistentAngerTarget(target);
    }

    /**
     * Once a tick: takes up the target as the one it is angry at, counts the anger down (not while targeting a
     * player if {@code keepWhileTargetingPlayer}), and calms down when it runs out or when the mob it was angry at is
     * gone.
     */
    static <E extends EntityLiving & NeutralMob> void updatePersistentAnger(E mob, boolean keepWhileTargetingPlayer) {
        EntityLivingBase target = mob.getAttackTarget();
        UUID angryAt = mob.getPersistentAngerTarget();
        // Looking the id up means a scan of the world's entities, so it waits for a second's turn.
        if ((target == null || target.getHealth() <= 0) && angryAt != null
            && mob.ticksExisted % 20 == 0
            && isLoadedMob(mob.worldObj, angryAt)) {
            stopBeingAngry(mob);
            return;
        }
        if (target != null && !target.getUniqueID()
            .equals(angryAt)) {
            mob.setPersistentAngerTarget(target.getUniqueID());
            mob.startPersistentAngerTimer();
        }
        int time = mob.getRemainingPersistentAngerTime();
        if (time > 0 && (target == null || !(target instanceof EntityPlayer) || !keepWhileTargetingPlayer)) {
            mob.setRemainingPersistentAngerTime(time - 1);
            if (time - 1 == 0) {
                stopBeingAngry(mob);
            }
        }
    }

    static <E extends EntityLiving & NeutralMob> boolean isAngryAt(E mob, EntityLivingBase entity) {
        if (entity == null || !entity.isEntityAlive()
            || entity instanceof EntityPlayer && ((EntityPlayer) entity).capabilities.disableDamage) {
            return false;
        }
        if (entity instanceof EntityPlayer && isAngryAtAllPlayers(mob, mob.worldObj)) {
            return true;
        }
        return entity.getUniqueID()
            .equals(mob.getPersistentAngerTarget());
    }

    static boolean isAngryAtAllPlayers(NeutralMob mob, World world) {
        return rule(world, "universalAnger", false) && isAngry(mob) && mob.getPersistentAngerTarget() == null;
    }

    static boolean isAngry(NeutralMob mob) {
        return mob.getRemainingPersistentAngerTime() > 0;
    }

    static <E extends EntityLiving & NeutralMob> void playerDied(E mob, EntityPlayer player) {
        if (rule(player.worldObj, "forgiveDeadPlayers", true) && player.getUniqueID()
            .equals(mob.getPersistentAngerTarget())) {
            stopBeingAngry(mob);
        }
    }

    static <E extends EntityLiving & NeutralMob> void forgetCurrentTargetAndRefreshUniversalAnger(E mob) {
        stopBeingAngry(mob);
        mob.startPersistentAngerTimer();
    }

    static <E extends EntityLiving & NeutralMob> void stopBeingAngry(E mob) {
        mob.setRevengeTarget(null);
        mob.setPersistentAngerTarget(null);
        mob.setAttackTarget(null);
        mob.setRemainingPersistentAngerTime(0);
    }

    /** A game rule's value, or modern's default where the world doesn't have it. */
    static boolean rule(World world, String name, boolean absent) {
        return world.getGameRules()
            .hasRule(name)
                ? world.getGameRules()
                    .getGameRuleBooleanValue(name)
                : absent;
    }

    /** Whether a loaded entity that isn't a player has this id. */
    static boolean isLoadedMob(World world, UUID id) {
        if (world.func_152378_a(id) != null) {
            return false;
        }
        for (Object o : world.loadedEntityList) {
            if (o instanceof EntityLiving && id.equals(((Entity) o).getUniqueID())) {
                return true;
            }
        }
        return false;
    }
}
