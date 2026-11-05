package industries.angelic.behavioral.entity.reflex;

import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Activity;
import industries.angelic.behavioral.core.decide.Consideration;
import industries.angelic.behavioral.core.decide.Curve;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Reflex;
import industries.angelic.behavioral.entity.Walker;

/**
 * A walker's reflex: after {@value #WET_TICKS_TRIGGER} ticks in water or lava, swim to the nearest dry spot it can
 * stand on. It applies until the body stands on dry ground again, so a walker bobbing at the shore doesn't drop in
 * and out of it.
 */
public final class LeaveLiquid {

    public static final String NAME = "leaveLiquid";

    private static final Key<Integer> WET_TICKS = Key.of("wetTicks", Integer.class, Persistence.TRANSIENT);
    private static final int WET_TICKS_TRIGGER = 10;
    private static final int SEARCH_RADIUS = 10;
    private static final int GIVE_UP_TICKS = 300;
    private static final float SWIM_SPEED = 1.2f;

    private LeaveLiquid() {}

    public static <E extends EntityLiving> Reflex<E> reflex() {
        Activity<E> activity = Activity.<E>named(NAME)
            .rank(1)
            .score(Consideration.memory(WET_TICKS, Curve.step(WET_TICKS_TRIGGER)))
            .minTicks(0)
            .inertia(0f)
            .retryAfter(40)
            .run(Nodes.action("swim", SwimToShore<E>::new));
        return Reflex.of(activity, LeaveLiquid::sense);
    }

    private static <E extends EntityLiving> void sense(Agent<E> agent) {
        E body = agent.host();
        int wet = agent.memory()
            .get(WET_TICKS, 0);
        if (inLiquid(body)) {
            agent.memory()
                .set(WET_TICKS, wet + 1);
        } else if (body.onGround && wet > 0) {
            agent.memory()
                .remove(WET_TICKS);
        }
    }

    private static boolean inLiquid(EntityLiving body) {
        return body.isInWater() || body.handleLavaMovement();
    }

    private static final class SwimToShore<E extends EntityLiving> extends Task<E> {

        private double targetX;
        private double targetY;
        private double targetZ;
        private boolean found;
        private int ticks;

        SwimToShore(String path) {
            super(path);
        }

        @Override
        protected void onStart(Agent<E> agent) {
            ticks = 0;
            found = findShore(agent.host());
        }

        @Override
        protected Status onTick(Agent<E> agent) {
            E body = agent.host();
            if (!found || ++ticks > GIVE_UP_TICKS) {
                return Status.FAILURE;
            }
            if (!inLiquid(body) && body.onGround) {
                return Status.SUCCESS;
            }
            request(agent, Walker.MOVE, Move.toward(targetX, targetY, targetZ, SWIM_SPEED));
            return Status.RUNNING;
        }

        /** The nearest block within the search radius that is dry, has solid ground and room above. */
        private boolean findShore(E body) {
            World world = body.worldObj;
            int bx = MathHelper.floor_double(body.posX);
            int by = MathHelper.floor_double(body.boundingBox.minY);
            int bz = MathHelper.floor_double(body.posZ);
            double best = Double.MAX_VALUE;
            for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx++) {
                for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz++) {
                    for (int dy = -1; dy <= 2; dy++) {
                        int x = bx + dx;
                        int y = by + dy;
                        int z = bz + dz;
                        if (!standable(world, x, y, z)) {
                            continue;
                        }
                        double distance = dx * dx + dz * dz + dy * dy;
                        if (distance < best) {
                            best = distance;
                            targetX = x + 0.5;
                            targetY = y;
                            targetZ = z + 0.5;
                        }
                    }
                }
            }
            return best < Double.MAX_VALUE;
        }

        private static boolean standable(World world, int x, int y, int z) {
            Material ground = world.getBlock(x, y - 1, z)
                .getMaterial();
            Material feet = world.getBlock(x, y, z)
                .getMaterial();
            Material head = world.getBlock(x, y + 1, z)
                .getMaterial();
            return ground.isSolid() && !ground.isLiquid()
                && !feet.isLiquid()
                && !feet.blocksMovement()
                && !head.isLiquid()
                && !head.blocksMovement();
        }
    }
}
