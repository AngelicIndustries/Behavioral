package industries.angelic.behavioral.vanilla.ai;

import java.util.Collections;
import java.util.List;

import net.minecraft.command.IEntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code EntityAINearestAttackableTarget}: targets the nearest suitable entity of a class within the follow range
 * (and 4 blocks up or down), with one chance in {@code chance} per evaluation, or always when 0.
 */
public class NearestAttackableTarget<E extends EntityCreature> extends TargetGoal<E> {

    private final Class<?> targetClass;
    private final int chance;
    private final IEntitySelector filter;
    private EntityLivingBase found;

    public NearestAttackableTarget(String path, NavProfile nav, Class<?> targetClass, int chance, boolean checkSight) {
        this(path, nav, targetClass, chance, checkSight, false, null);
    }

    /** @param filter an extra test, or null */
    public NearestAttackableTarget(String path, NavProfile nav, Class<?> targetClass, int chance, boolean checkSight,
        boolean nearbyOnly, IEntitySelector filter) {
        super(path, nav, checkSight, nearbyOnly);
        this.targetClass = targetClass;
        this.chance = chance;
        this.filter = filter;
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        E entity = agent.host();
        if (chance > 0 && entity.getRNG()
            .nextInt(chance) != 0) {
            return false;
        }
        double range = targetDistance(entity);
        IEntitySelector selector = candidate -> candidate instanceof EntityLivingBase
            && (filter == null || filter.isEntityApplicable(candidate))
            && isSuitableTarget(agent, (EntityLivingBase) candidate, false);
        List<?> candidates = entity.worldObj
            .selectEntitiesWithinAABB(targetClass, entity.boundingBox.expand(range, 4.0D, range), selector);
        if (candidates.isEmpty()) {
            return false;
        }
        @SuppressWarnings("unchecked")
        List<Entity> sorted = (List<Entity>) candidates;
        Collections
            .sort(sorted, (a, b) -> Double.compare(entity.getDistanceSqToEntity(a), entity.getDistanceSqToEntity(b)));
        found = (EntityLivingBase) sorted.get(0);
        return true;
    }

    @Override
    protected void onStart(Agent<E> agent) {
        agent.host()
            .setAttackTarget(found);
        super.onStart(agent);
    }
}
