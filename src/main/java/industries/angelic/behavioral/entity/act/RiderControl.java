package industries.angelic.behavioral.entity.act;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityLivingBase;

/**
 * A player steering a mount: the rider's movement keys, which reach the server as their move inputs, become the
 * mount's move requests along the rider's view, and jumping makes it jump; flyers and swimmers also climb and dive
 * with the rider's pitch. The motor still writes the mount, so turn limits and physics apply. Fails while no
 * player rides it.
 */
public class RiderControl<E extends EntityLiving> extends Task<E> {

    private final float speed;
    private final boolean followsPitch;

    /** @param speed movement speed multiplier at full forward input */
    public RiderControl(String path, float speed, boolean followsPitch) {
        super(path);
        this.speed = speed;
        this.followsPitch = followsPitch;
    }

    @Override
    protected Status onTick(Agent<E> agent) {
        E mount = agent.host();
        if (!(mount.riddenByEntity instanceof EntityPlayer)) {
            return Status.FAILURE;
        }
        EntityPlayer rider = (EntityPlayer) mount.riddenByEntity;
        float forward = rider.moveForward;
        float strafe = rider.moveStrafing;
        float yaw = rider.rotationYaw;
        float pitch = followsPitch ? rider.rotationPitch : 0f;
        Move move;
        if (forward >= 0) {
            move = Move.heading(yaw, pitch, forward * speed);
        } else {
            // Backing up: face the rider's way, walk the other way, slower.
            move = Move.heading(yaw + 180f, -pitch, -forward * speed * 0.5f)
                .facing(yaw);
        }
        if (strafe != 0f) {
            move = move.strafing(strafe * speed * 0.5f);
        }
        if (((AccessorEntityLivingBase) rider).behavioral$isJumping() && mount.onGround) {
            move = move.jumping();
        }
        request(agent, Walker.MOVE, move);
        request(agent, Walker.LOOK, Look.direction(yaw, rider.rotationPitch));
        return Status.RUNNING;
    }
}
