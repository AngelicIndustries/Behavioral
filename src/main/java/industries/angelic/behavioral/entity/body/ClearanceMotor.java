package industries.angelic.behavioral.entity.body;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.entity.Motor;

/**
 * Any motor, with its turns kept from swinging a rigid body's parts into blocks: after the motor turns or pitches the
 * body, a turn that puts a clear part in blocks shrinks to half, then to the turn or pitch alone, then to none. Held up
 * a while turning one way, it turns the other way round instead, as far as that is clear.
 */
public final class ClearanceMotor<E extends EntityLiving> implements Motor {

    /** Ticks held up before it tries the long way round. */
    private static final int LONG_WAY_AFTER = 10;

    private final E body;
    private final Motor motor;
    private final BodyClearance<E> clearance;
    private int heldUp;
    /** The way it turns the long way round, -1 or 1; 0 the short way. */
    private int longWay;

    public ClearanceMotor(E body, Motor motor, BodyClearance<E> clearance) {
        this.body = body;
        this.motor = motor;
        this.clearance = clearance;
    }

    @Override
    public void commit(Move move) {
        float yaw = body.rotationYaw, pitch = body.rotationPitch;
        motor.commit(move);
        guard(yaw, pitch, body.rotationYaw, body.rotationPitch);
    }

    @Override
    public void rest() {
        motor.rest();
    }

    private void guard(float yaw, float pitch, float toYaw, float toPitch) {
        if (yaw == toYaw && pitch == toPitch) {
            return;
        }
        BodyPose before = clearance.pose(body)
            .withYaw(yaw)
            .withPitch(pitch);
        BodyClearance.Fit blocked = clearance.measure(body, before);
        float turn = Angles.difference(yaw, toYaw);
        // Going the long way round, it keeps on that way until the short way is that way too.
        if (longWay != 0 && (turn == 0 || Math.signum(turn) == longWay)) {
            longWay = 0;
        }
        if (longWay != 0) {
            float round = yaw + longWay * Math.abs(turn);
            if (clearance.fits(body, before.withYaw(round), blocked)) {
                set(round, pitch);
                return;
            }
            longWay = 0;
        }
        float[][] tries = { { toYaw, toPitch }, { yaw + turn / 2, pitch + (toPitch - pitch) / 2 }, { toYaw, pitch },
            { yaw, toPitch } };
        for (float[] t : tries) {
            if ((t[0] != yaw || t[1] != pitch) && clearance.fits(
                body,
                before.withYaw(t[0])
                    .withPitch(t[1]),
                blocked)) {
                set(t[0], t[1]);
                heldUp = 0;
                return;
            }
        }
        set(yaw, pitch);
        if (turn != 0 && ++heldUp > LONG_WAY_AFTER) {
            float round = yaw - turn;
            if (clearance.fits(body, before.withYaw(round), blocked)) {
                body.rotationYaw = round;
                longWay = (int) -Math.signum(turn);
                heldUp = 0;
            }
        }
    }

    private void set(float yaw, float pitch) {
        body.rotationYaw = yaw;
        body.rotationPitch = pitch;
    }
}
