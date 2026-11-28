package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.channel.ChannelSink;
import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.WalkProfile;

/**
 * The only writer of head yaw and pitch. With no request the head returns to the body's heading. The head never
 * turns further from the body than the profile allows; it must be committed after the body yaw.
 */
public final class LookController implements ChannelSink<Look> {

    private final EntityLiving body;
    private final WalkProfile profile;

    public LookController(EntityLiving body, WalkProfile profile) {
        this.body = body;
        this.profile = profile;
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
        float head = Angles.approach(body.rotationYawHead, targetYaw, yawRate);
        float offset = Angles.difference(bodyYaw, head);
        float limit = profile.maxHeadOffset();
        offset = Math.max(-limit, Math.min(limit, offset));
        body.rotationYawHead = bodyYaw + offset;
        body.rotationPitch = Angles.approach(body.rotationPitch, targetPitch, pitchRate);
    }
}
