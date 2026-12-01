package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;

/**
 * Swims as vanilla's dolphin move control does, and Alex's Mobs' copies of it for its orca and bone serpent: it turns
 * toward where it goes by at most its profile's yaw turn a tick, tilts its pitch toward it by at most its pitch
 * turn, and swims along that pitch at 0.02 times the request's speed. In its liquid it floats up
 * a little each tick. It keeps its own swim pitch, so where its head looks doesn't steer it, as the dolphin's own
 * look control sees to. Out of it, it only turns, and in the air faces where it flies. The body should move by
 * {@link #travel} while in its liquid; on land put the motor in a {@link SwitchMotor} with a walker's.
 */
public final class DolphinMotor implements Motor {

    private final EntityLiving body;
    private final Profile profile;
    private float pitch;

    private DolphinMotor(EntityLiving body, Profile profile) {
        this.body = body;
        this.profile = profile;
    }

    public static <E extends EntityLiving> Motor.Factory<E> of(Profile profile) {
        return (body, behavior) -> new DolphinMotor(body, profile);
    }

    /**
     * These mobs' travel in their liquid: the body moves, keeps 0.9 of its motion and, when {@code sinks} (modern's
     * dolphin-like mobs sink without a target), sinks a little. There is no gravity.
     */
    public static void travel(EntityLivingBase body, boolean sinks) {
        body.moveEntity(body.motionX, body.motionY, body.motionZ);
        body.motionX *= 0.9D;
        body.motionY *= 0.9D;
        body.motionZ *= 0.9D;
        if (sinks) {
            body.motionY -= 0.005D;
        }
        body.prevLimbSwingAmount = body.limbSwingAmount;
        double dx = body.posX - body.prevPosX;
        double dz = body.posZ - body.prevPosZ;
        float swing = Math.min(1.0F, MathHelper.sqrt_double(dx * dx + dz * dz) * 4.0F);
        body.limbSwingAmount += (swing - body.limbSwingAmount) * 0.4F;
        body.limbSwing += body.limbSwingAmount;
    }

    /** Whether the body is in the liquid it swims in. */
    public boolean inLiquid() {
        return body.isInWater() || profile.lava && body.handleLavaMovement();
    }

    @Override
    public void commit(Move move) {
        rest();
        boolean liquid = inLiquid();
        if (liquid && profile.floats) {
            body.motionY += 0.005D;
        }
        if (move != null && move.isLaunch()) {
            body.motionX = move.launchX();
            body.motionY = move.launchY();
            body.motionZ = move.launchZ();
            if (move.hasFacing()) {
                turn(move.facingYaw());
            }
            return;
        }
        if (move == null || !move.isTowardPoint() || move.isArriving() || move.speed() <= 0f) {
            // A request to face somewhere, a heading or a strafe without inputs, turns it where it is.
            if (move != null && !move.isTowardPoint()) {
                turn(move.hasFacing() ? move.facingYaw() : move.yawFrom(body.posX, body.posZ));
            } else {
                faceCourse(liquid);
            }
            return;
        }
        double dx = move.x() - body.posX;
        double dy = move.y() - body.posY;
        double dz = move.z() - body.posZ;
        if (dx * dx + dy * dy + dz * dz < 2.5E-7D) {
            return;
        }
        turn(Angles.yawToward(dx, dz));
        if (!liquid) {
            // Out of the liquid it only turns: the push modern gives it there is too small to matter.
            return;
        }
        double inputs = move.speed() * speedAttribute() * profile.speedMulti;
        double speed = inputs * 0.02D;
        float wanted = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        pitch = Angles.approach(pitch, Math.max(-85f, Math.min(85f, wanted)), profile.pitchTurn);
        body.rotationPitch = pitch;
        double scale = push(inputs);
        double pitchRadians = Math.toRadians(pitch);
        double forward = Math.cos(pitchRadians) * scale;
        double yaw = Math.toRadians(body.rotationYaw);
        body.motionX += -Math.sin(yaw) * forward;
        body.motionY += -Math.sin(pitchRadians) * scale;
        // A sinking swimmer climbs out over a wall it swims up against, as Alex's Mobs' sinking control does.
        body.motionY += profile.climbs && dy > 0 && body.isCollidedHorizontally ? 0.08D
            : speed * dy * profile.verticalPush;
        body.motionZ += Math.cos(yaw) * forward;
    }

    /** Not in the originals: in the air, as when it leaps, it turns toward where it flies. */
    private void faceCourse(boolean liquid) {
        if (!liquid && !body.onGround && body.motionX * body.motionX + body.motionZ * body.motionZ > 0.0025D) {
            turn(Angles.yawToward(body.motionX, body.motionZ));
        }
    }

    private void turn(float yaw) {
        body.rotationYaw = Angles.approach(body.rotationYaw, yaw, turnRate(profile, body.width));
        body.renderYawOffset = body.rotationYaw;
    }

    /** The most a body this wide turns a tick: the profile's limit, or less for a big body. */
    static float turnRate(Profile profile, float width) {
        return Math.min(profile.yawTurn, WalkProfile.NATURAL.turnRate(width));
    }

    /** The most it pitches a tick. */
    static float pitchRate(Profile profile) {
        return profile.pitchTurn;
    }

    /**
     * The push a tick of swimming with these inputs gives: modern's moveRelative, the inputs at most one long, times
     * the speed they ask for.
     */
    static double push(double inputs) {
        return inputs * 0.02D / Math.max(1.0D, inputs) * inputs;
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
        body.setJumping(false);
    }

    /** How it swims. Immutable; the {@code with} methods return copies. */
    public static final class Profile {

        private final float yawTurn;
        private final float pitchTurn;
        private final boolean lava;
        private final double verticalPush;
        private final boolean floats;
        private final float speedMulti;
        private final boolean climbs;

        private Profile(float yawTurn, float pitchTurn, boolean lava, double verticalPush, boolean floats,
            float speedMulti, boolean climbs) {
            this.yawTurn = yawTurn;
            this.pitchTurn = pitchTurn;
            this.lava = lava;
            this.verticalPush = verticalPush;
            this.floats = floats;
            this.speedMulti = speedMulti;
            this.climbs = climbs;
        }

        /**
         * Vanilla's {@code DolphinMoveControl} and Alex's Mobs' orca: 10 degrees of yaw and 5 of pitch a tick, in
         * water. Its yaw turn is also kept to what a body of its width turns naturally.
         */
        public static Profile dolphin() {
            return new Profile(10f, 5f, false, 0, true, 1f, false);
        }

        /** Alex's Mobs' {@code AnimalSwimMoveControllerSink(mob, speedMulti, ySpeedMod)}: see the next. */
        public static Profile sinking(float speedMulti, float ySpeedMod) {
            return sinking(speedMulti, ySpeedMod, 10f);
        }

        /**
         * Alex's Mobs' {@code AnimalSwimMoveControllerSink(mob, speedMulti, ySpeedMod, yawLimit)}, for its platypus,
         * terrapin, mudskipper and the like: the dolphin's control three times as fast and times {@code speedMulti},
         * pushing up or down by its speed times the height left times 0.6 and {@code ySpeedMod}, and over a wall it
         * swims up against; it neither floats nor sinks of itself.
         */
        public static Profile sinking(float speedMulti, float ySpeedMod, float yawLimit) {
            return new Profile(yawLimit, 5f, false, 0.6D * ySpeedMod, false, 3f * speedMulti, true);
        }

        /** Swims in lava as well as water, as Alex's Mobs' bone serpent does. */
        public Profile throughLava() {
            return new Profile(yawTurn, pitchTurn, true, verticalPush, floats, speedMulti, climbs);
        }

        public Profile withPitchTurn(float degrees) {
            return new Profile(yawTurn, degrees, lava, verticalPush, floats, speedMulti, climbs);
        }

        /**
         * Also pushes up or down by its speed times the height left to go times {@code factor} each tick, as Alex's
         * Mobs' bone serpent does with 0.6.
         */
        public Profile pushingVertically(double factor) {
            return new Profile(yawTurn, pitchTurn, lava, factor, floats, speedMulti, climbs);
        }

        /**
         * Doesn't float up. The originals' float and sink don't cancel: 1.7.10, like modern, zeroes a body's motion
         * below a threshold each tick, which takes the sink and leaves the float, so they rise to the surface while
         * idle, as a dolphin does to breathe. Give the body's {@link DolphinMotor#travel} no sink either, for a
         * swimmer that keeps its depth.
         */
        public Profile holdingDepth() {
            return new Profile(yawTurn, pitchTurn, lava, verticalPush, false, speedMulti, climbs);
        }
    }
}
