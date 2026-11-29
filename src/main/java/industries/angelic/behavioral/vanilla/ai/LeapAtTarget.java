package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.entity.Walker;

/** {@code EntityAILeapAtTarget}: from 2 to 4 blocks away, now and then leaps at the target. Flags: move and jump. */
public class LeapAtTarget<E extends EntityLiving> extends Goal<E> {

    private final float motionY;
    private EntityLivingBase target;
    private boolean leapt;

    public LeapAtTarget(String path, float motionY) {
        super(path);
        this.motionY = motionY;
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        E leaper = agent.host();
        target = leaper.getAttackTarget();
        if (target == null) {
            return false;
        }
        double distance = leaper.getDistanceSqToEntity(target);
        return distance >= 4.0D && distance <= 16.0D
            && leaper.onGround
            && leaper.getRNG()
                .nextInt(5) == 0;
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        return !leapt || !agent.host().onGround;
    }

    @Override
    protected void onStart(Agent<E> agent) {
        leapt = false;
    }

    @Override
    protected void update(Agent<E> agent) {
        if (leapt) {
            return;
        }
        leapt = true;
        E leaper = agent.host();
        double dx = target.posX - leaper.posX;
        double dz = target.posZ - leaper.posZ;
        float length = MathHelper.sqrt_double(dx * dx + dz * dz);
        request(
            agent,
            Walker.MOVE,
            Move.launch(
                leaper.motionX + dx / length * 0.5D * 0.8D + leaper.motionX * 0.2D,
                motionY,
                leaper.motionZ + dz / length * 0.5D * 0.8D + leaper.motionZ * 0.2D));
    }
}
