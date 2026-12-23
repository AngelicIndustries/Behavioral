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
        @SuppressWarnings("unchecked")
        List<Entity> candidates = (List<Entity>) (List<?>) entity.worldObj
            .getEntitiesWithinAABB(targetClass, entity.boundingBox.expand(range, 4.0D, range));
        Collections.sort(
            candidates,
            (a, b) -> Double.compare(entity.getDistanceSqToEntity(a), entity.getDistanceSqToEntity(b)));
        // Nearest first, so a mob in a crowd looks for a line of sight to one or two of them, not to each.
        for (Entity candidate : candidates) {
            if (candidate instanceof EntityLivingBase && (filter == null || filter.isEntityApplicable(candidate))
                && isSuitableTarget(agent, (EntityLivingBase) candidate, false)) {
                found = (EntityLivingBase) candidate;
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onStart(Agent<E> agent) {
        agent.host()
            .setAttackTarget(found);
        super.onStart(agent);
    }
}
