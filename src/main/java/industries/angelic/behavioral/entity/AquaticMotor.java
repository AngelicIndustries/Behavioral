package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;

import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Move;

/**
 * Swims as Alex's Mobs' {@code AquaticMoveController} does, for its sharks, fish and the like: it turns toward where
 * it goes by at most {@code yawLimit} degrees a tick, swims forward along its heading and pushes up or down toward
 * the point, and in water floats up a little each tick. Its speed is {@code 0.4 * speedMulti} times the request's,
 * and its forward push that speed squared, as the original's travel gives it; the body's travel only moves it and
 * slows it.
 */
public final class AquaticMotor implements Motor {

    private final EntityLiving body;
    private final float speedMulti;
    private final float yawLimit;

    private AquaticMotor(EntityLiving body, float speedMulti, float yawLimit) {
        this.body = body;
        this.speedMulti = speedMulti;
        this.yawLimit = yawLimit;
    }

    /** {@code AquaticMoveController(mob, speedMulti)}, turning 3 degrees a tick. */
    public static <E extends EntityLiving> Motor.Factory<E> of(float speedMulti) {
        return of(speedMulti, 3.0F);
    }

    /** {@code AquaticMoveController(mob, speedMulti, yawLimit)}. */
    public static <E extends EntityLiving> Motor.Factory<E> of(float speedMulti, float yawLimit) {
        return (body, behavior) -> new AquaticMotor(body, speedMulti, yawLimit);
    }

    @Override
    public void commit(Move move) {
        if (body.isInWater()) {
            body.motionY += 0.005D;
        }
        body.setJumping(move != null && move.jump());
        if (move != null && move.isLaunch()) {
            rest();
            body.setJumping(false);
            body.motionX = move.launchX();
            body.motionY = move.launchY();
            body.motionZ = move.launchZ();
            if (move.hasFacing()) {
                body.rotationYaw = Angles.approach(body.rotationYaw, move.facingYaw(), yawLimit);
                body.renderYawOffset = body.rotationYaw;
            }
            return;
        }
        if (move != null && !move.isTowardPoint() && !move.isInputs() && move.speed() <= 0f) {
            // A request only to face turns the body at its rate, as a modern goal turning the fish itself would.
            rest();
            float yaw = move.hasFacing() ? move.facingYaw() : move.yawFrom(body.posX, body.posZ);
            body.rotationYaw = Angles.approach(body.rotationYaw, yaw, yawLimit);
            body.renderYawOffset = body.rotationYaw;
            return;
        }
        if (move == null || !move.isTowardPoint() || move.isArriving() || move.speed() <= 0f) {
            rest();
            return;
        }
        double dx = move.x() - body.posX;
        double dy = move.y() - body.posY;
        double dz = move.z() - body.posZ;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance < 1.0E-6D) {
            rest();
            return;
        }
        body.rotationYaw = Angles.approach(body.rotationYaw, Angles.yawToward(dx, dz), yawLimit);
        body.renderYawOffset = body.rotationYaw;
        double speed = move.speed() * speedAttribute() * speedMulti * 0.4D;
        double yaw = Math.toRadians(body.rotationYaw);
        double push = speed * speed;
        body.motionX += -Math.sin(yaw) * push;
        body.motionZ += Math.cos(yaw) * push;
        body.motionY += speed * (dy / distance) * 0.6D;
    }

    private double speedAttribute() {
        IAttributeInstance speed = body.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
        return speed == null ? 0.1 : speed.getAttributeValue();
    }

    @Override
    public void rest() {
        body.setAIMoveSpeed(0f);
        body.moveForward = 0f;
        body.moveStrafing = 0f;
    }
}
