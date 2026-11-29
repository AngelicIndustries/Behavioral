package industries.angelic.behavioral.entity.act;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;

/**
 * Throwing and pulling other entities: a mutant zombie's toss, a golem's uppercut, a tentacle reeling a player in. A
 * player's client moves the player, so a velocity set on the server only takes when it is sent to that client;
 * these mark it to be sent, the way vanilla's knockback does, and the tracker sends it with the next update.
 */
public final class Fling {

    private Fling() {}

    /** Sets the entity's velocity, in blocks per tick, and sends it to a player's client. */
    public static void launch(Entity target, double motionX, double motionY, double motionZ) {
        target.motionX = motionX;
        target.motionY = motionY;
        target.motionZ = motionZ;
        target.isAirBorne = true;
        target.velocityChanged = true;
    }

    /** Adds to the entity's velocity, and sends it to a player's client. */
    public static void push(Entity target, double motionX, double motionY, double motionZ) {
        launch(target, target.motionX + motionX, target.motionY + motionY, target.motionZ + motionZ);
    }

    /** Throws the entity up and away from {@code from}: {@code speed} blocks per tick level, {@code lift} up. */
    public static void awayFrom(Entity target, Entity from, double speed, double lift) {
        double dx = target.posX - from.posX;
        double dz = target.posZ - from.posZ;
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4) {
            double yaw = Math.toRadians(from.rotationYaw);
            dx = -Math.sin(yaw);
            dz = Math.cos(yaw);
            length = 1;
        }
        launch(target, dx / length * speed, lift, dz / length * speed);
    }

    /**
     * Reels an entity in: each tick sets its velocity toward the mob at up to {@code speed} blocks per tick, until it
     * is within {@code reach} or {@code maxTicks} pass. It owns the victim's motion only while it runs; once it
     * stops, however it stops, it leaves the victim alone. Succeeds when the victim is within reach or time is up;
     * fails if the victim is gone.
     */
    public static class Pull<E extends EntityLiving> extends Task<E> {

        private final Key<? extends Entity> victim;
        private final double speed;
        private final double reach;
        private final int maxTicks;
        private int ticks;

        /** @param victim where the entity to pull is remembered */
        public Pull(String path, Key<? extends Entity> victim, double speed, double reach, int maxTicks) {
            super(path);
            this.victim = victim;
            this.speed = speed;
            this.reach = reach;
            this.maxTicks = maxTicks;
        }

        @Override
        protected void onStart(Agent<E> agent) {
            ticks = 0;
        }

        @Override
        protected Status onTick(Agent<E> agent) {
            Entity pulled = agent.memory()
                .get(victim);
            E mob = agent.host();
            if (pulled == null || !pulled.isEntityAlive() || pulled.worldObj != mob.worldObj) {
                return Status.FAILURE;
            }
            double dx = mob.posX - pulled.posX;
            double dy = mob.posY - pulled.posY;
            double dz = mob.posZ - pulled.posZ;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance <= reach || ++ticks > maxTicks) {
                return Status.SUCCESS;
            }
            double step = Math.min(speed, distance - reach) / distance;
            // A little lift keeps a pulled walker from snagging on every block edge.
            launch(pulled, dx * step, Math.max(dy * step, 0.1), dz * step);
            pulled.fallDistance = 0;
            return Status.RUNNING;
        }
    }
}
