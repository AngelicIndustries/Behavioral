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
    private double turnThrottle = 1.0;

    public WalkMotor(EntityLiving body, WalkProfile profile) {
        this.body = body;
        this.profile = profile;
    }

    @Override
    public void commit(Move move) {
        if (move == null || move.isArriving()) {
            setInputs(0f, false);
            return;
        }
        if (move.isLaunch()) {
            setInputs(0f, false);
            body.motionX = move.launchX();
            body.motionY = move.launchY();
            body.motionZ = move.launchZ();
            if (move.hasFacing()) {
                body.rotationYaw = Angles.approach(body.rotationYaw, move.facingYaw(), profile.turnRate(body.width));
            }
            return;
        }
        double attribute = body.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
            .getAttributeValue();
        if (move.isInputs()) {
            body.rotationYaw = Angles.approach(body.rotationYaw, move.facingYaw(), profile.turnRate(body.width));
            setInputs((float) (move.speed() * attribute), move.jump());
            body.moveForward = move.forwardInput();
            body.moveStrafing = move.strafe();
            return;
        }
        float target = move.yawFrom(body.posX, body.posZ);
        if (move.hasFacing()) {
            // Face one way and walk another: split the speed into forward and sideways inputs.
            body.rotationYaw = Angles.approach(body.rotationYaw, move.facingYaw(), profile.turnRate(body.width));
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
        float turnRate = profile.turnRate(body.width);
        body.rotationYaw = Angles.approach(body.rotationYaw, target, turnRate);
        float remainingError = Angles.difference(body.rotationYaw, target);
        float speed = (float) (move.speed() * attribute) * profile.forwardFactor(remainingError);
        if (profile.slowsIntoTurns() && move.isTowardPoint()) {
            speed *= throttle(move, turnRate, remainingError);
        } else {
            turnThrottle = 1.0;
        }
        // Step up onto a block in the way, the way vanilla mobs hop up ledges.
        boolean blocked = profile.jumpsWhenBlocked() && body.isCollidedHorizontally;
        boolean jump = move.jump() || speed > 0f && body.onGround && (blocked || pointAbove(move));
        setInputs(speed, jump);
        if (move.strafe() != 0f) {
            body.moveStrafing = (float) (move.strafe() * attribute);
        } else if (body.isCollidedHorizontally && profile.floats()
            && body.isInWater()
            && move.isTowardPoint()
            && Math.abs(remainingError) < 45) {
                slideAlongBank(move, speed);
            }
    }

    /**
     * Water acceleration is small enough that vanilla rounds away the sideways velocity every tick. When the
     * collision stopped just one axis, spend the same input on the free axis until the body clears the corner.
     * Keep facing the waypoint. A head-on approach to a ledge still needs the usual forward jump.
     */
    private void slideAlongBank(Move move, float speed) {
        double dx = move.x() - body.posX, dz = move.z() - body.posZ;
        if (Math.abs(dx) < .125 || Math.abs(dz) < .125) return;
        // Both velocity components may already have been rounded to zero at the start of the tick.
        boolean alongZ = !body.worldObj
            .func_147461_a(body.boundingBox.getOffsetBoundingBox(Math.copySign(.03125, dx), 0, 0))
            .isEmpty();
        boolean alongX = !body.worldObj
            .func_147461_a(body.boundingBox.getOffsetBoundingBox(0, 0, Math.copySign(.03125, dz)))
            .isEmpty();
        if (alongZ == alongX) return;
        double remaining = alongZ ? dz : dx;
        double yaw = Math.toRadians(body.rotationYaw);
        double direction = Math.signum(remaining);
        body.moveForward = (float) (speed * direction * (alongZ ? Math.cos(yaw) : -Math.sin(yaw)));
        body.moveStrafing = (float) (speed * direction * (alongZ ? Math.sin(yaw) : Math.cos(yaw)));
    }

    /**
     * The share of its speed the body may use to reach a point it isn't facing. Turning at its rate, it follows a
     * circle
     * of radius speed / rate, and the circle through a point beside it that leaves along its heading has radius
     * d / (2 sin error); a point behind takes a U-turn as tight as d / 2. While it is faster than that the throttle
     * drops, and it recovers once the turn fits, since the body's speed answers its input with a lag and not in
     * proportion. Never below a tenth, so the body creeps round rather than turning on the spot.
     */
    private double throttle(Move move, float turnRate, float error) {
        double dx = move.x() - body.posX;
        double dz = move.z() - body.posZ;
        double now = Math.sqrt(body.motionX * body.motionX + body.motionZ * body.motionZ);
        // The way it moves, not the way it faces: a fast body on slippery ground faces the point long before its
        // momentum turns, and judged by its facing it would circle the point for ever.
        double angle = now > 0.05 ? Math.abs(
            Angles.difference(
                (float) Math.toDegrees(Math.atan2(body.motionZ, body.motionX)),
                (float) Math.toDegrees(Math.atan2(dz, dx))))
            : Math.abs(error);
        double sin = angle >= 90.0 ? 1.0 : Math.sin(Math.toRadians(angle));
        if (sin < 1e-3) {
            turnThrottle = Math.min(1.0, turnThrottle * 1.15 + 0.03);
            return turnThrottle;
        }
        // Its momentum turns about half as fast as it faces, so the turn it can make is judged at half its rate,
        // which has it brake before the turn rather than in it.
        double limit = Math.toRadians(turnRate) * 0.5 * Math.sqrt(dx * dx + dz * dz) / (2 * sin);
        turnThrottle = now > limit ? Math.max(0.1, turnThrottle * limit / now)
            : Math.min(1.0, turnThrottle * 1.15 + 0.03);
        return turnThrottle;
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
