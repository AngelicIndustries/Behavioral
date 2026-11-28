package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;

import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityLivingBase;

/**
 * The only writer of a walker's body yaw, forward input and jump flag. It turns the body toward the requested
 * heading within the profile's turn rate and sets the forward input; vanilla travel then applies friction,
 * collisions, gravity and the leg animation as usual. Like vanilla's move helper, it jumps toward a point above
 * the body's feet once within a block of it.
 *
 * <p>
 * Mobs with vanilla's new AI move by {@code setAIMoveSpeed}. Old-AI mobs (spiders, slimes, Mo' Creatures) set
 * {@code moveForward} to their speed and travel at a fixed 0.1 factor; the motor keeps whichever physics the body
 * already has, so a replaced mob moves at its vanilla speed.
 */
public final class WalkMotor implements Motor {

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
        if (move.isLaunch()) {
            setInputs(0f, false);
            body.motionX = move.launchX();
            body.motionY = move.launchY();
            body.motionZ = move.launchZ();
            return;
        }
        double attribute = body.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
            .getAttributeValue();
        float target = move.yawFrom(body.posX, body.posZ);
        if (move.hasFacing()) {
            // Face one way and walk another: split the speed into forward and sideways inputs.
            body.rotationYaw = Angles.approach(body.rotationYaw, move.facingYaw(), profile.turnRate());
            float speed = (float) (move.speed() * attribute);
            double relative = Math.toRadians(target - body.rotationYaw);
            setInputs(
                speed,
                move.jump()
                    || speed > 0f && body.onGround && profile.jumpsWhenBlocked() && body.isCollidedHorizontally);
            body.moveForward = (float) (speed * Math.cos(relative));
            body.moveStrafing = (float) (-speed * Math.sin(relative) + move.strafe() * attribute);
            return;
        }
        body.rotationYaw = Angles.approach(body.rotationYaw, target, profile.turnRate());
        float remainingError = Angles.difference(body.rotationYaw, target);
        float speed = (float) (move.speed() * attribute) * profile.forwardFactor(remainingError);
        // Step up onto a block in the way, the way vanilla mobs hop up ledges.
        boolean blocked = profile.jumpsWhenBlocked() && body.isCollidedHorizontally;
        boolean jump = move.jump() || speed > 0f && body.onGround && (blocked || pointAbove(move));
        setInputs(speed, jump);
        if (move.strafe() != 0f) {
            body.moveStrafing = (float) (move.strafe() * attribute);
        }
    }

    /** Vanilla's move helper jumps when the target is higher than the feet and within a block sideways. */
    private boolean pointAbove(Move move) {
        if (!move.isTowardPoint()) {
            return false;
        }
        double dx = move.x() - body.posX;
        double dz = move.z() - body.posZ;
        double dy = move.y() - Math.floor(body.boundingBox.minY + 0.5);
        return dy > 0 && dx * dx + dz * dz < 1.0;
    }

    @Override
    public void rest() {
        setSpeed(0f);
        body.moveStrafing = 0f;
        body.setJumping(false);
    }

    private void setSpeed(float speed) {
        if (((AccessorEntityLivingBase) body).behavioral$isAIEnabled()) {
            // Also sets moveForward.
            body.setAIMoveSpeed(speed);
        } else {
            body.moveForward = speed;
        }
    }

    private void setInputs(float speed, boolean stepUp) {
        setSpeed(speed);
        body.moveStrafing = 0f;
        // Walkers keep their head above water and lava, like vanilla's swimming goal.
        boolean floating = profile.floats() && (body.isInWater() || body.handleLavaMovement())
            && body.getRNG()
                .nextFloat() < FLOAT_CHANCE;
        body.setJumping(stepUp || floating);
    }
}
