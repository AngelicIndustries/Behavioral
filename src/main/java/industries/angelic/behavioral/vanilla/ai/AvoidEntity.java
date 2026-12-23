package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.nav.Mobility;
import industries.angelic.behavioral.core.nav.Path;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.entity.nav.WorldTerrain;

/**
 * {@code EntityAIAvoidEntity}: runs from a visible entity of a class within a distance to a random spot farther
 * from it, faster once it is within 7 blocks. Flags: move.
 *
 * <p>
 * Vanilla plans to the random block as it is, at a random height, and gives up unless the path ends exactly there,
 * so on open ground most of its tries end in the air and fail. Here the spot is first moved to the nearest height
 * the body can stand at.
 */
public class AvoidEntity<E extends EntityCreature> extends MoverGoal<E> {

    private final NavProfile nav;
    private final Class<?> feared;
    private final float distance;
    private final double farSpeed;
    private final double nearSpeed;
    private Entity closest;
    private Vec3 refuge;

    public AvoidEntity(String path, NavProfile nav, Class<?> feared, float distance, double farSpeed,
        double nearSpeed) {
        super(path, nav);
        this.nav = nav;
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
            closest = null;
            for (Object o : entity.worldObj
                .getEntitiesWithinAABB(feared, entity.boundingBox.expand(distance, 3.0D, distance))) {
                Entity candidate = (Entity) o;
                if (candidate.isEntityAlive() && entity.getEntitySenses()
                    .canSee(candidate)) {
                    closest = candidate;
                    break;
                }
            }
            if (closest == null) {
                return false;
            }
        }
        refuge = RandomPositions
            .awayFrom(entity, 16, 7, Vec3.createVectorHelper(closest.posX, closest.posY, closest.posZ));
        refuge = refuge == null ? null : onGround(entity, refuge);
        if (refuge == null || closest.getDistanceSq(refuge.xCoord, refuge.yCoord, refuge.zCoord)
            < closest.getDistanceSqToEntity(entity)) {
            return false;
        }
        Path escape = mover.pathNow(agent, path(), refuge.xCoord + .5, refuge.yCoord, refuge.zCoord + .5);
        return escape != null && escape.isComplete();
    }

    /** The spot moved to the nearest height within 7 blocks that the body can stand at, or null if there is none. */
    private Vec3 onGround(E entity, Vec3 spot) {
        Mobility mobility = nav.forBody(entity);
        WorldTerrain terrain = new WorldTerrain(entity.worldObj);
        int x = MathHelper.floor_double(spot.xCoord);
        int y = MathHelper.floor_double(spot.yCoord);
        int z = MathHelper.floor_double(spot.zCoord);
        for (int d = 0; d <= 7; d++) {
            if (mobility.valid(terrain, x, y - d, z)) {
                return Vec3.createVectorHelper(x, y - d, z);
            }
            if (d > 0 && mobility.valid(terrain, x, y + d, z)) {
                return Vec3.createVectorHelper(x, y + d, z);
            }
        }
        return null;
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
