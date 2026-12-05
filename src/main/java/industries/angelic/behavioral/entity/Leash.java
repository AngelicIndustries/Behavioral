package industries.angelic.behavioral.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.vanilla.ai.PathMover;

/**
 * Modern's leash ({@code PathfinderMob.tickLeash}) over a brain. Within six blocks of whoever holds the lead the mob
 * walks to two blocks from them and stands there, its behaviour's own moves overruled meanwhile though its goals keep
 * running; from six to ten blocks it is yanked toward them; past ten the lead breaks. A sitting pet only breaks it.
 * A player riding the mob steers it as usual.
 *
 * <p>
 * Vanilla 1.7.10's {@code updateLeashedState} already yanks and breaks the lead for creatures, after the brain's
 * tick, so here that is done only for other mobs. Its own walk to the holder is a vanilla path, which a brain never
 * follows: that is the gap this fills.
 */
final class Leash<E extends EntityLiving> {

    /** Above anything a behaviour asks for. */
    static final int PRIORITY = 100;
    private static final String SOURCE = "leash";
    private static final double FOLLOW_SPEED = 1.0;

    private final E body;
    /** A path for mobs that walk; others head straight for the holder. */
    private final PathMover mover;
    private int repath;

    Leash(E body, Motor motor) {
        this.body = body;
        this.mover = motor instanceof WalkMotor ? new PathMover(NavProfile.WALKER) : null;
    }

    void request(Agent<E> agent) {
        Entity holder = body.getLeashed() ? body.getLeashedToEntity() : null;
        if (holder == null || holder.worldObj != body.worldObj) {
            if (mover != null && !mover.noPath()) mover.clear();
            return;
        }
        float distance = body.getDistanceToEntity(holder);
        boolean creature = body instanceof EntityCreature;
        if (body instanceof EntityTameable && ((EntityTameable) body).isSitting()) {
            if (!creature && distance > 10) body.clearLeashed(true, true);
            return;
        }
        if (!creature) {
            if (distance > 10) {
                body.clearLeashed(true, true);
                return;
            }
            if (distance > 6) {
                double dx = (holder.posX - body.posX) / distance, dy = (holder.posY - body.posY) / distance,
                    dz = (holder.posZ - body.posZ) / distance;
                body.motionX += dx * Math.abs(dx) * 0.4;
                body.motionY += dy * Math.abs(dy) * 0.4;
                body.motionZ += dz * Math.abs(dz) * 0.4;
            }
        }
        if (distance > 6 || body.riddenByEntity instanceof EntityPlayer) return;
        double scale = Math.max(distance - 2, 0) / Math.max(distance, 1e-3);
        double x = body.posX + (holder.posX - body.posX) * scale,
            y = body.boundingBox.minY + (holder.boundingBox.minY - body.boundingBox.minY) * scale,
            z = body.posZ + (holder.posZ - body.posZ) * scale;
        Move move = null;
        if (scale > 0 && mover != null) {
            if (--repath <= 0 || mover.noPath()) {
                repath = 10;
                mover.tryMoveTo(agent, SOURCE, x, y, z, FOLLOW_SPEED);
            }
            if (!mover.noPath()) move = mover.update(agent, SOURCE);
        }
        if (move == null)
            move = scale > 0 ? Move.toward(x, y, z, (float) FOLLOW_SPEED) : Move.heading(body.rotationYaw, 0f);
        agent.actuation()
            .submit(Walker.MOVE, SOURCE, PRIORITY, move);
    }
}
