package industries.angelic.behavioral.vanilla.ai;

import java.util.List;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.AxisAlignedBB;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** {@code EntityAIHurtByTarget}: targets whoever last hurt the mob, and optionally rallies its kind nearby. */
public class HurtByTarget<E extends EntityCreature> extends TargetGoal<E> {

    private final boolean callsForHelp;
    private int lastRevenge;

    public HurtByTarget(String path, NavProfile nav, boolean callsForHelp) {
        super(path, nav, false, false);
        this.callsForHelp = callsForHelp;
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        E entity = agent.host();
        return entity.func_142015_aE() != lastRevenge && isSuitableTarget(agent, entity.getAITarget(), false);
    }

    @Override
    protected void onStart(Agent<E> agent) {
        E entity = agent.host();
        entity.setAttackTarget(entity.getAITarget());
        lastRevenge = entity.func_142015_aE();
        if (callsForHelp) {
            double range = targetDistance(entity);
            List<?> kin = entity.worldObj.getEntitiesWithinAABB(
                entity.getClass(),
                AxisAlignedBB
                    .getBoundingBox(
                        entity.posX,
                        entity.posY,
                        entity.posZ,
                        entity.posX + 1.0D,
                        entity.posY + 1.0D,
                        entity.posZ + 1.0D)
                    .expand(range, 10.0D, range));
            for (Object o : kin) {
                EntityCreature other = (EntityCreature) o;
                if (other != entity && other.getAttackTarget() == null && !other.isOnSameTeam(entity.getAITarget())) {
                    other.setAttackTarget(entity.getAITarget());
                }
            }
        }
        super.onStart(agent);
    }
}
