package industries.angelic.behavioral.vanilla.ai;

import java.util.Random;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityCreature;

/**
 * The old AI of {@code EntityCreature}, which spiders, endermen, pigmen, silverfish and many mods' mobs run: find a
 * target, path to it and attack when it is in sight, otherwise sometimes stroll to a nearby spot, and when there is
 * no path, spin and glance at nearby players like {@code EntityLiving}'s old AI. The target lives in the mob's own
 * {@code entityToAttack}, which vanilla mechanics also set. Finding and attacking are policies; by default they call
 * the mob's own {@code findPlayerToAttack} and {@code attackEntity}, so a mod's old-AI mob can run here unchanged
 * before it is ported piece by piece.
 */
public class CreatureOldAi<E extends EntityCreature> extends Task<E> {

    /** Picks a target when the mob has none. */
    @FunctionalInterface
    public interface Targeting<E extends EntityCreature> {

        Entity find(Agent<E> agent);
    }

    /** Attacks a target in sight; may return a move, such as a leap, that overrides this tick's movement. */
    @FunctionalInterface
    public interface Attack<E extends EntityCreature> {

        Move attack(Agent<E> agent, Entity target, float distance);
    }

    private static final float LOOK_RANGE = 8.0F;

    private final PathMover mover;
    private final Targeting<E> targeting;
    private final Attack<E> attack;
    private Entity glanceTarget;
    private int glanceTicks;
    private float randomYawVelocity;

    public CreatureOldAi(String path, NavProfile nav) {
        this(
            path,
            nav,
            agent -> ((AccessorEntityCreature) agent.host()).behavioral$findPlayerToAttack(),
            (agent, target, distance) -> {
                ((AccessorEntityCreature) agent.host()).behavioral$attackEntity(target, distance);
                return null;
            });
    }

    public CreatureOldAi(String path, NavProfile nav, Targeting<E> targeting, Attack<E> attack) {
        super(path);
        this.mover = new PathMover(nav);
        this.targeting = targeting;
        this.attack = attack;
    }

    @Override
    protected Status onTick(Agent<E> agent) {
        E entity = agent.host();
        AccessorEntityCreature creature = (AccessorEntityCreature) entity;
        Random random = entity.getRNG();
        boolean ceased = creature.behavioral$isMovementCeased();
        Entity target = creature.behavioral$getEntityToAttack();
        Move override = null;
        if (target == null) {
            target = targeting.find(agent);
            creature.behavioral$setEntityToAttack(target);
            if (target != null) {
                mover.tryMoveTo(agent, path(), target, 1.0);
            }
        } else if (target.isEntityAlive()) {
            float distance = target.getDistanceToEntity(entity);
            if (entity.canEntityBeSeen(target)) {
                override = attack.attack(agent, target, distance);
            }
        } else {
            target = null;
            creature.behavioral$setEntityToAttack(null);
        }
        // An attack may have dropped the target.
        target = creature.behavioral$getEntityToAttack();
        if (target instanceof EntityPlayerMP && ((EntityPlayerMP) target).theItemInWorldManager.isCreative()) {
            target = null;
            creature.behavioral$setEntityToAttack(null);
        }
        if (!ceased && target != null && (mover.noPath() || random.nextInt(20) == 0)) {
            mover.tryMoveTo(agent, path(), target, 1.0);
        } else if (!ceased && (mover.noPath() && random.nextInt(180) == 0 || random.nextInt(120) == 0)
            && entity.getAge() < 100) {
                stroll(agent);
            }
        if (!mover.noPath() && random.nextInt(100) != 0) {
            Move move = mover.update(agent, path());
            if (move != null) {
                if (ceased && target != null) {
                    move = move.facing(Angles.yawToward(target.posX - entity.posX, target.posZ - entity.posZ));
                }
                request(agent, Walker.MOVE, move);
            }
            if (target != null) {
                request(
                    agent,
                    Walker.LOOK,
                    Look.at(target.posX, target.posY + target.getEyeHeight(), target.posZ)
                        .withRates(30.0F, 30.0F));
            }
        } else {
            idle(agent);
            mover.clear();
        }
        if (override != null) {
            request(agent, Walker.MOVE, 1, override);
        }
        return Status.RUNNING;
    }

    /** Whether the mob has a path to follow, like {@code EntityCreature.hasPath}. */
    protected boolean hasPath() {
        return !mover.noPath();
    }

    /** {@code updateWanderPath}: the best of ten spots within 6 blocks by the mob's path weight. */
    protected void stroll(Agent<E> agent) {
        E entity = agent.host();
        Random random = entity.getRNG();
        boolean found = false;
        int bestX = 0;
        int bestY = 0;
        int bestZ = 0;
        float bestWeight = -99999.0F;
        for (int attempt = 0; attempt < 10; ++attempt) {
            int x = MathHelper.floor_double(entity.posX + random.nextInt(13) - 6.0D);
            int y = MathHelper.floor_double(entity.posY + random.nextInt(7) - 3.0D);
            int z = MathHelper.floor_double(entity.posZ + random.nextInt(13) - 6.0D);
            float weight = entity.getBlockPathWeight(x, y, z);
            if (weight > bestWeight) {
                bestWeight = weight;
                bestX = x;
                bestY = y;
                bestZ = z;
                found = true;
            }
        }
        if (found) {
            mover.tryMoveTo(agent, path(), bestX + 0.5, bestY, bestZ + 0.5, 1.0);
        }
    }

    /** {@code EntityLiving}'s old AI: glance at a player nearby now and then, otherwise turn slowly on the spot. */
    private void idle(Agent<E> agent) {
        E entity = agent.host();
        Random random = entity.getRNG();
        if (random.nextFloat() < 0.02F) {
            EntityPlayer player = entity.worldObj.getClosestPlayerToEntity(entity, LOOK_RANGE);
            if (player != null) {
                glanceTarget = player;
                glanceTicks = 10 + random.nextInt(20);
            } else {
                randomYawVelocity = (random.nextFloat() - 0.5F) * 20.0F;
            }
        }
        if (glanceTarget != null) {
            request(
                agent,
                Walker.LOOK,
                Look.at(glanceTarget.posX, glanceTarget.posY + glanceTarget.getEyeHeight(), glanceTarget.posZ)
                    .withRates(10.0F, entity.getVerticalFaceSpeed()));
            request(agent, Walker.MOVE, Move.faceToward(glanceTarget.posX, glanceTarget.posY, glanceTarget.posZ));
            if (glanceTicks-- <= 0 || glanceTarget.isDead
                || glanceTarget.getDistanceSqToEntity(entity) > LOOK_RANGE * LOOK_RANGE) {
                glanceTarget = null;
            }
        } else {
            if (random.nextFloat() < 0.05F) {
                randomYawVelocity = (random.nextFloat() - 0.5F) * 20.0F;
            }
            request(agent, Walker.MOVE, Move.face(entity.rotationYaw + randomYawVelocity));
        }
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        mover.clear();
        glanceTarget = null;
    }
}
