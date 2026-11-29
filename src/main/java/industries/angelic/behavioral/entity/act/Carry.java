package industries.angelic.behavioral.entity.act;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;

/**
 * Holding another entity: a crocodile's death roll, an eagle's lift, a yeti's grab. Each tick the victim is held at
 * an offset in front of and above the carrier, turning with it, without using the vanilla rider slot, so a carried
 * mob can still be ridden and a ridden one can still carry. The victim is let go the moment the task stops, however
 * it stops: done, interrupted, or the carrier dead. Succeeds after {@code maxTicks}; fails if the victim is gone.
 */
public class Carry<E extends EntityLiving> extends Task<E> {

    private final Key<? extends Entity> victim;
    private final double forward;
    private final double up;
    private final int maxTicks;
    private int ticks;

    /** @param victim where the entity to carry is remembered */
    public Carry(String path, Key<? extends Entity> victim, double forward, double up, int maxTicks) {
        super(path);
        this.victim = victim;
        this.forward = forward;
        this.up = up;
        this.maxTicks = maxTicks;
    }

    @Override
    protected void onStart(Agent<E> agent) {
        ticks = 0;
    }

    @Override
    protected Status onTick(Agent<E> agent) {
        Entity held = agent.memory()
            .get(victim);
        E carrier = agent.host();
        if (held == null || !held.isEntityAlive() || held.worldObj != carrier.worldObj) {
            return Status.FAILURE;
        }
        if (++ticks > maxTicks) {
            return Status.SUCCESS;
        }
        double yaw = Math.toRadians(carrier.renderYawOffset);
        double x = carrier.posX - Math.sin(yaw) * forward;
        double y = carrier.posY + up;
        double z = carrier.posZ + Math.cos(yaw) * forward;
        held.motionX = carrier.motionX;
        held.motionY = 0;
        held.motionZ = carrier.motionZ;
        held.fallDistance = 0;
        if (held instanceof EntityPlayerMP) {
            ((EntityPlayerMP) held).playerNetServerHandler
                .setPlayerLocation(x, y, z, held.rotationYaw, held.rotationPitch);
        } else {
            held.setPosition(x, y, z);
        }
        return Status.RUNNING;
    }
}
