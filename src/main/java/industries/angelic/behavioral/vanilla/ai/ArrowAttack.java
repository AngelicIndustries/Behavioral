package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IRangedAttackMob;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code EntityAIArrowAttack}: walks into range and, after seeing the target for a second, stands and shoots it
 * through the mob's own ranged attack, more often the closer it is. Flags: move and look.
 */
public class ArrowAttack<E extends EntityLiving & IRangedAttackMob> extends MoverGoal<E> {

    private final double speed;
    private final int minInterval;
    private final int maxInterval;
    private final float range;
    private EntityLivingBase target;
    private int attackTime = -1;
    private int seenTicks;

    public ArrowAttack(String path, NavProfile nav, double speed, int minInterval, int maxInterval, float range) {
        super(path, nav);
        this.speed = speed;
        this.minInterval = minInterval;
        this.maxInterval = maxInterval;
        this.range = range;
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        EntityLivingBase found = agent.host()
            .getAttackTarget();
        if (found == null) {
            return false;
        }
        target = found;
        return true;
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        return canStart(agent) || !mover.noPath();
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        target = null;
        seenTicks = 0;
        attackTime = -1;
        super.onHalt(agent);
    }

    @Override
    protected void update(Agent<E> agent) {
        E entity = agent.host();
        double distance = entity.getDistanceSq(target.posX, target.boundingBox.minY, target.posZ);
        boolean seen = entity.getEntitySenses()
            .canSee(target);
        seenTicks = seen ? seenTicks + 1 : 0;
        if (distance <= range * range && seenTicks >= 20) {
            mover.clear();
        } else {
            mover.tryMoveTo(agent, path(), target, speed);
            walk(agent);
        }
        request(
            agent,
            Walker.LOOK,
            Look.at(target.posX, target.posY + target.getEyeHeight(), target.posZ)
                .withRates(30.0F, 30.0F));
        if (--attackTime == 0) {
            if (distance > range * range || !seen) {
                return;
            }
            float f = MathHelper.sqrt_double(distance) / range;
            entity.attackEntityWithRangedAttack(target, Math.max(0.1F, Math.min(1.0F, f)));
            attackTime = MathHelper.floor_float(f * (maxInterval - minInterval) + minInterval);
        } else if (attackTime < 0) {
            float f = MathHelper.sqrt_double(distance) / range;
            attackTime = MathHelper.floor_float(f * (maxInterval - minInterval) + minInterval);
        }
    }
}
