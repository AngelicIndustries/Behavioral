package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code EntityAIFollowOwner}: a pet more than {@code minDist} from its owner walks to them, wading if it must, and
 * teleports next to them when it is 12 blocks behind and can't find a path. Flags: move and look.
 */
public class FollowOwner<E extends EntityTameable> extends MoverGoal<E> {

    private final double speed;
    private final float minDist;
    private final float maxDist;
    private EntityLivingBase owner;
    private int repath;

    public FollowOwner(String path, NavProfile nav, double speed, float minDist, float maxDist) {
        super(path, nav.avoidingWater(false));
        this.speed = speed;
        this.minDist = minDist;
        this.maxDist = maxDist;
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        E pet = agent.host();
        EntityLivingBase found = pet.getOwner();
        if (found == null || pet.isSitting() || pet.getDistanceSqToEntity(found) < minDist * minDist) {
            return false;
        }
        owner = found;
        return true;
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        E pet = agent.host();
        return !mover.noPath() && pet.getDistanceSqToEntity(owner) > maxDist * maxDist && !pet.isSitting();
    }

    @Override
    protected void onStart(Agent<E> agent) {
        repath = 0;
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        owner = null;
        super.onHalt(agent);
    }

    @Override
    protected void update(Agent<E> agent) {
        E pet = agent.host();
        request(
            agent,
            Walker.LOOK,
            Look.at(owner.posX, owner.posY + owner.getEyeHeight(), owner.posZ)
                .withRates(10.0F, pet.getVerticalFaceSpeed()));
        if (!pet.isSitting() && --repath <= 0) {
            repath = 10;
            if (!mover.tryMoveTo(agent, path(), owner, speed) && !pet.getLeashed()
                && pet.getDistanceSqToEntity(owner) >= 144.0D) {
                teleportNearOwner(pet);
                mover.clear();
                return;
            }
        }
        walk(agent);
    }

    /** Vanilla's catch-up: the first standable block of the ring around the owner. */
    private void teleportNearOwner(E pet) {
        World world = pet.worldObj;
        int x = MathHelper.floor_double(owner.posX) - 2;
        int z = MathHelper.floor_double(owner.posZ) - 2;
        int y = MathHelper.floor_double(owner.boundingBox.minY);
        for (int dx = 0; dx <= 4; ++dx) {
            for (int dz = 0; dz <= 4; ++dz) {
                if ((dx < 1 || dz < 1 || dx > 3 || dz > 3)
                    && World.doesBlockHaveSolidTopSurface(world, x + dx, y - 1, z + dz)
                    && !world.getBlock(x + dx, y, z + dz)
                        .isNormalCube()
                    && !world.getBlock(x + dx, y + 1, z + dz)
                        .isNormalCube()) {
                    pet.setLocationAndAngles(x + dx + 0.5F, y, z + dz + 0.5F, pet.rotationYaw, pet.rotationPitch);
                    return;
                }
            }
        }
    }
}
