package industries.angelic.behavioral.vanilla.ai;

import java.util.List;

import net.minecraft.command.IEntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code EntityAIAvoidEntity}: runs from a visible entity of a class within a distance to a random spot farther
 * from it, faster once it is within 7 blocks. Flags: move.
 */
public class AvoidEntity<E extends EntityCreature> extends MoverGoal<E> {

    private final Class<?> feared;
    private final float distance;
    private final double farSpeed;
    private final double nearSpeed;
    private Entity closest;
    private Vec3 refuge;

    public AvoidEntity(String path, NavProfile nav, Class<?> feared, float distance, double farSpeed,
        double nearSpeed) {
        super(path, nav);
        this.feared = feared;
        this.distance = distance;
        this.farSpeed = farSpeed;
        this.nearSpeed = nearSpeed;
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        E entity = agent.host();
        if (feared == EntityPlayer.class) {
            if (entity instanceof EntityTameable && ((EntityTameable) entity).isTamed()) {
                return false;
            }
            closest = entity.worldObj.getClosestPlayerToEntity(entity, distance);
            if (closest == null) {
                return false;
            }
        } else {
            IEntitySelector visible = candidate -> candidate.isEntityAlive() && entity.getEntitySenses()
                .canSee(candidate);
            List<?> list = entity.worldObj
                .selectEntitiesWithinAABB(feared, entity.boundingBox.expand(distance, 3.0D, distance), visible);
            if (list.isEmpty()) {
                return false;
            }
            closest = (Entity) list.get(0);
        }
        refuge = RandomPositions
            .awayFrom(entity, 16, 7, Vec3.createVectorHelper(closest.posX, closest.posY, closest.posZ));
        if (refuge == null || closest.getDistanceSq(refuge.xCoord, refuge.yCoord, refuge.zCoord)
            < closest.getDistanceSqToEntity(entity)) {
            return false;
        }
        return mover.tryMoveTo(agent, path(), refuge.xCoord + 0.5, refuge.yCoord, refuge.zCoord + 0.5, farSpeed)
            && mover.path() != null
            && mover.path()
                .isComplete();
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        return !mover.noPath();
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        closest = null;
        super.onHalt(agent);
    }

    @Override
    protected void update(Agent<E> agent) {
        mover.setSpeed(
            agent.host()
                .getDistanceSqToEntity(closest) < 49.0D ? nearSpeed : farSpeed);
        walk(agent);
    }
}
