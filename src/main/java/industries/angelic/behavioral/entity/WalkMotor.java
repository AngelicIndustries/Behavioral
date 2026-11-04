package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;

import industries.angelic.behavioral.core.channel.ChannelSink;
import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;

/**
 * The only writer of a walker's body yaw, forward input and jump flag. It turns the body toward the requested
 * heading within the profile's turn rate and sets the forward input; vanilla travel then applies friction,
 * collisions, gravity and the leg animation as usual.
 */
public final class WalkMotor implements ChannelSink<Move> {

    private static final float FLOAT_CHANCE = 0.8f;

    private final EntityLiving body;
    private final WalkProfile profile;

    public WalkMotor(EntityLiving body, WalkProfile profile) {
        this.body = body;
        this.profile = profile;
    }

    @Override
    public void commit(Move move) {
        if (move == null) {
            setInputs(0f, false);
            return;
        }
        float target = move.yawFrom(body.posX, body.posZ);
        body.rotationYaw = Angles.approach(body.rotationYaw, target, profile.turnRate());
        float remainingError = Angles.difference(body.rotationYaw, target);
        float speed = (float) (move.speed() * body.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
            .getAttributeValue()) * profile.forwardFactor(remainingError);
        // Step up onto a block in the way, the way vanilla mobs hop up ledges.
        setInputs(speed, speed > 0f && body.onGround && body.isCollidedHorizontally);
    }

    /** Clears the inputs without moving, e.g. while NoAI is set. */
    public void rest() {
        body.setAIMoveSpeed(0f);
        body.moveStrafing = 0f;
        body.setJumping(false);
    }

    private void setInputs(float speed, boolean stepUp) {
        // EntityLiving.setAIMoveSpeed also sets moveForward.
        body.setAIMoveSpeed(speed);
        body.moveStrafing = 0f;
        // Walkers keep their head above water and lava, like vanilla's swimming goal.
        boolean floating = (body.isInWater() || body.handleLavaMovement()) && body.getRNG()
            .nextFloat() < FLOAT_CHANCE;
        body.setJumping(stepUp || floating);
    }
}
