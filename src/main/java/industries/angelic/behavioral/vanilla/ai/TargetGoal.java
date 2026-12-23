package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.MathHelper;

import org.apache.commons.lang3.StringUtils;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.nav.Path;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code EntityAITarget}: the shared rules of target goals. A target is kept while it lives, stays within the follow
 * range and, for goals that check sight, isn't out of sight for more than 3 seconds. Target goals set the mob's
 * vanilla attack target, which attack goals and vanilla mechanics read; they request no channels.
 */
public abstract class TargetGoal<E extends EntityCreature> extends Goal<E> {

    protected final boolean checkSight;
    private final boolean nearbyOnly;
    private final NavProfile nav;
    private int searchStatus;
    private int searchDelay;
    private int unseenTicks;
    private IAttributeInstance followRange;

    protected TargetGoal(String path, NavProfile nav, boolean checkSight, boolean nearbyOnly) {
        super(path);
        this.nav = nav;
        this.checkSight = checkSight;
        this.nearbyOnly = nearbyOnly;
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        E entity = agent.host();
        EntityLivingBase target = entity.getAttackTarget();
        if (target == null || !target.isEntityAlive()) {
            return false;
        }
        double range = targetDistance(entity);
        if (entity.getDistanceSqToEntity(target) > range * range) {
            return false;
        }
        if (checkSight) {
            if (entity.getEntitySenses()
                .canSee(target)) {
                unseenTicks = 0;
            } else if (++unseenTicks > 60) {
                return false;
            }
        }
        return !(target instanceof EntityPlayerMP) || !((EntityPlayerMP) target).theItemInWorldManager.isCreative();
    }

    protected final double targetDistance(EntityCreature entity) {
        if (followRange == null) {
            followRange = entity.getEntityAttribute(SharedMonsterAttributes.followRange);
        }
        return followRange == null ? 16.0D : followRange.getAttributeValue();
    }

    @Override
    protected void onStart(Agent<E> agent) {
        searchStatus = 0;
        searchDelay = 0;
        unseenTicks = 0;
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        agent.host()
            .setAttackTarget(null);
    }

    protected boolean isSuitableTarget(Agent<E> agent, EntityLivingBase target, boolean includeInvincible) {
        E entity = agent.host();
        if (target == null || target == entity || !target.isEntityAlive()) {
            return false;
        }
        if (!entity.canAttackClass(target.getClass())) {
            return false;
        }
        if (entity instanceof IEntityOwnable && StringUtils.isNotEmpty(((IEntityOwnable) entity).func_152113_b())) {
            if (target instanceof IEntityOwnable && ((IEntityOwnable) entity).func_152113_b()
                .equals(((IEntityOwnable) target).func_152113_b())) {
                return false;
            }
            if (target == ((IEntityOwnable) entity).getOwner()) {
                return false;
            }
        } else if (target instanceof EntityPlayer && !includeInvincible
            && ((EntityPlayer) target).capabilities.disableDamage) {
                return false;
            }
        if (!entity.isWithinHomeDistance(
            MathHelper.floor_double(target.posX),
            MathHelper.floor_double(target.posY),
            MathHelper.floor_double(target.posZ))) {
            return false;
        }
        if (checkSight && !entity.getEntitySenses()
            .canSee(target)) {
            return false;
        }
        if (nearbyOnly) {
            if (--searchDelay <= 0) {
                searchStatus = 0;
            }
            if (searchStatus == 0) {
                searchStatus = canEasilyReach(agent, target) ? 1 : 2;
            }
            if (searchStatus == 2) {
                return false;
            }
        }
        return true;
    }

    /** Whether a path gets within a block and a half of the target. */
    private boolean canEasilyReach(Agent<E> agent, EntityLivingBase target) {
        searchDelay = 10 + agent.host()
            .getRNG()
            .nextInt(5);
        PathMover probe = new PathMover(nav);
        Path path = probe.pathNow(agent, path(), target.posX, target.boundingBox.minY, target.posZ);
        if (path == null) {
            return false;
        }
        int dx = path.endX() - MathHelper.floor_double(target.posX);
        int dz = path.endZ() - MathHelper.floor_double(target.posZ);
        return dx * dx + dz * dz <= 2.25D;
    }
}
