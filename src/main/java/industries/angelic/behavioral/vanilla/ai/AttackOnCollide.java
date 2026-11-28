package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.nav.Path;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code EntityAIAttackOnCollide} as Forge 1.7.10 has it: chases the attack target, re-pathing every 4 to 10
 * ticks (longer when far or when paths keep falling short), and hits it whenever it is within reach. Like vanilla, it
 * tries every tick in reach; the target's hurt cooldown limits how often that lands. Flags: move and look.
 */
public class AttackOnCollide<E extends EntityCreature> extends Goal<E> {

    private final PathMover mover;
    private final Class<?> targetClass;
    private final double speed;
    private final boolean longMemory;
    private int attackTick;
    private int delay;
    private double lastX;
    private double lastY;
    private double lastZ;
    private int failedPathPenalty;

    /** @param targetClass only attack targets of this class, or null for any */
    public AttackOnCollide(String path, NavProfile nav, Class<?> targetClass, double speed, boolean longMemory) {
        super(path);
        this.mover = new PathMover(nav);
        this.targetClass = targetClass;
        this.speed = speed;
        this.longMemory = longMemory;
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        EntityLivingBase target = agent.host()
            .getAttackTarget();
        if (target == null || !target.isEntityAlive()) {
            return false;
        }
        if (targetClass != null && !targetClass.isAssignableFrom(target.getClass())) {
            return false;
        }
        if (--delay <= 0) {
            boolean found = mover.tryMoveTo(agent, path(), target, speed);
            delay = 4 + agent.host()
                .getRNG()
                .nextInt(7);
            return found;
        }
        return true;
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        E entity = agent.host();
        EntityLivingBase target = entity.getAttackTarget();
        if (target == null || !target.isEntityAlive()) {
            return false;
        }
        if (!longMemory) {
            return !mover.noPath();
        }
        return entity.isWithinHomeDistance(
            MathHelper.floor_double(target.posX),
            MathHelper.floor_double(target.posY),
            MathHelper.floor_double(target.posZ));
    }

    @Override
    protected void onStart(Agent<E> agent) {
        if (mover.noPath()) {
            // Vanilla starts with the path from its last search, which can be stale or missing.
            EntityLivingBase target = agent.host()
                .getAttackTarget();
            mover.tryMoveTo(agent, path(), target, speed);
        }
        delay = 0;
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        mover.clear();
    }

    @Override
    protected void update(Agent<E> agent) {
        E entity = agent.host();
        EntityLivingBase target = entity.getAttackTarget();
        request(
            agent,
            Walker.LOOK,
            Look.at(target.posX, target.posY + target.getEyeHeight(), target.posZ)
                .withRates(30.0F, 30.0F));
        double distance = entity.getDistanceSq(target.posX, target.boundingBox.minY, target.posZ);
        double reach = entity.width * 2.0F * entity.width * 2.0F + target.width;
        --delay;
        boolean moved = lastX == 0.0D && lastY == 0.0D && lastZ == 0.0D
            || target.getDistanceSq(lastX, lastY, lastZ) >= 1.0D
            || entity.getRNG()
                .nextFloat() < 0.05F;
        if ((longMemory || entity.getEntitySenses()
            .canSee(target)) && delay <= 0 && moved) {
            lastX = target.posX;
            lastY = target.boundingBox.minY;
            lastZ = target.posZ;
            delay = failedPathPenalty + 4
                + entity.getRNG()
                    .nextInt(7);
            Path current = mover.path();
            if (current != null && target.getDistanceSq(current.endX(), current.endY(), current.endZ()) < 1) {
                failedPathPenalty = 0;
            } else {
                failedPathPenalty += 10;
            }
            if (distance > 1024.0D) {
                delay += 10;
            } else if (distance > 256.0D) {
                delay += 5;
            }
            if (!mover.tryMoveTo(agent, path(), target, speed)) {
                delay += 15;
            }
        }
        Move move = mover.update(agent, path());
        if (move != null) {
            request(agent, Walker.MOVE, move);
        }
        attackTick = Math.max(attackTick - 1, 0);
        if (distance <= reach && attackTick <= 20) {
            attackTick = 20;
            if (entity.getHeldItem() != null) {
                entity.swingItem();
            }
            entity.attackEntityAsMob(target);
        }
    }
}
