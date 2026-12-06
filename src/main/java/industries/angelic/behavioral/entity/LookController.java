package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.channel.ChannelSink;
import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.entity.body.BodyClearance;
import industries.angelic.behavioral.entity.body.BodyPose;

/**
 * The only writer of head yaw and pitch. With no request the head returns to the body's heading. The head never
 * turns further from the body than the profile allows; it must be committed after the body yaw. With a
 * {@link BodyClearance} guarding the head, it turns only as far as keeps the body's parts out of blocks and, with a
 * block where it would look, looks the nearest clear way past it.
 */
public final class LookController<E extends EntityLiving> implements ChannelSink<Look> {

    /** The turns a guarded head tries, either side of the body, degrees apart. */
    private static final float SCAN_STEP = 5f;

    private final E body;
    private final WalkProfile profile;
    private final BodyClearance<E> clearance;

    public LookController(E body, WalkProfile profile) {
        this(body, profile, null);
    }

    public LookController(E body, WalkProfile profile, BodyClearance<E> clearance) {
        this.body = body;
        this.profile = profile;
        this.clearance = clearance != null && clearance.guards(BodyClearance.Guard.HEAD) ? clearance : null;
    }

    @Override
    public void commit(Look look) {
        float bodyYaw = body.rotationYaw;
        float targetYaw = bodyYaw;
        float targetPitch = 0f;
        float yawRate = profile.headYawRate();
        float pitchRate = profile.headPitchRate();
        if (look != null) {
            if (look.yawRate() > 0f) {
                yawRate = look.yawRate();
            }
            if (look.pitchRate() > 0f) {
                pitchRate = look.pitchRate();
            }
            double eyeY = body.posY + body.getEyeHeight();
            targetYaw = look.yawFrom(body.posX, body.posZ);
            targetPitch = Math.max(-90f, Math.min(90f, look.pitchFrom(body.posX, eyeY, body.posZ)));
        }
        float limit = profile.maxHeadOffset();
        float pitch = Angles.approach(body.rotationPitch, targetPitch, pitchRate);
        if (clearance != null) {
            guarded(bodyYaw, targetYaw, yawRate, limit, pitch);
            return;
        }
        float head = Angles.approach(body.rotationYawHead, targetYaw, yawRate);
        float offset = Angles.difference(bodyYaw, head);
        offset = Math.max(-limit, Math.min(limit, offset));
        body.rotationYawHead = bodyYaw + offset;
        body.rotationPitch = pitch;
    }

    /**
     * Turns toward the clearest turn nearest the one it wants: where that is clear, the turn it wants. A step or a
     * pitch that would put a part in blocks that isn't already is not taken.
     */
    private void guarded(float bodyYaw, float targetYaw, float yawRate, float limit, float pitch) {
        float offset = clamp(Angles.difference(bodyYaw, body.rotationYawHead), limit);
        float wanted = clamp(Angles.difference(bodyYaw, targetYaw), limit);
        BodyPose now = clearance.pose(body)
            .withHeadYaw(offset);
        BodyClearance.Fit blocked = clearance.measure(body, now);
        float goal = wanted;
        BodyClearance.Fit best = clearance.measure(body, now.withHeadYaw(wanted));
        if (best.count() > 0) {
            for (float turn = -limit; turn <= limit; turn += SCAN_STEP) {
                BodyClearance.Fit fit = clearance.measure(body, now.withHeadYaw(turn));
                boolean clearer = fit.count() < best.count()
                    || fit.count() == best.count() && fit.overlap < best.overlap - 1e-9;
                boolean asClearNearer = fit.count() == best.count() && Math.abs(fit.overlap - best.overlap) <= 1e-9
                    && Math.abs(turn - wanted) < Math.abs(goal - wanted);
                if (clearer || asClearNearer) {
                    best = fit;
                    goal = turn;
                }
            }
        }
        float step = offset + Math.max(-yawRate, Math.min(yawRate, goal - offset));
        if (clearance.fits(body, now.withHeadYaw(step), blocked)) {
            offset = step;
        }
        body.rotationYawHead = bodyYaw + offset;
        BodyPose turned = now.withHeadYaw(offset);
        if (clearance.fits(body, turned.withPitch(pitch), clearance.measure(body, turned))) {
            body.rotationPitch = pitch;
        }
    }

    private static float clamp(float turn, float limit) {
        return Math.max(-limit, Math.min(limit, turn));
    }
}
