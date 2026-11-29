package industries.angelic.behavioral.entity.act;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.entity.nav.Navigator;

/**
 * Going for dropped items: a grazer to fallen wheat, a raccoon to food, a crow to seeds. Finds the nearest item on
 * the ground within range that passes the test and that the mob can see, walks to it, and takes it with
 * {@code take}, which decides what eating or picking up means (heal, breed, hold it) and how much of the stack to
 * use. Succeeds after taking something; fails when there is nothing to go for or it can't be reached.
 */
public class Forage<E extends EntityLiving> extends Task<E> {

    private final Predicate<ItemStack> wanted;
    private final double range;
    private final float speed;
    private final BiConsumer<E, EntityItem> take;
    private final Navigator navigator;
    private EntityItem target;

    /** @param take what taking the item does; it should shrink or remove the item */
    public Forage(String path, NavProfile nav, Predicate<ItemStack> wanted, double range, float speed,
        BiConsumer<E, EntityItem> take) {
        super(path);
        this.wanted = wanted;
        this.range = range;
        this.speed = speed;
        this.take = take;
        this.navigator = new Navigator(nav);
    }

    /** A {@code take} that eats one item of the stack. */
    public static <E extends EntityLiving> BiConsumer<E, EntityItem> eatOne(BiConsumer<E, ItemStack> eaten) {
        return (mob, item) -> {
            ItemStack stack = item.getEntityItem();
            ItemStack one = stack.splitStack(1);
            if (stack.stackSize <= 0) {
                item.setDead();
            } else {
                item.setEntityItemStack(stack);
            }
            mob.playSound("random.eat", 0.5F, 1.0F);
            eaten.accept(mob, one);
        };
    }

    @Override
    protected void onStart(Agent<E> agent) {
        target = nearest(agent.host());
        if (target != null) {
            navigator.follow(target, 1.0);
        }
    }

    @Override
    protected Status onTick(Agent<E> agent) {
        E mob = agent.host();
        if (target == null || target.isDead) {
            return Status.FAILURE;
        }
        if (mob.getDistanceSqToEntity(target) < 2.25D) {
            take.accept(mob, target);
            return Status.SUCCESS;
        }
        Navigator.State state = navigator.update(agent, path());
        if (state == Navigator.State.FAILED || state == Navigator.State.UNREACHABLE) {
            return Status.FAILURE;
        }
        Move move = navigator.move(speed);
        request(agent, Walker.MOVE, move != null ? move : Move.toward(target.posX, target.posY, target.posZ, speed));
        request(agent, Walker.LOOK, Look.at(target.posX, target.posY, target.posZ));
        return Status.RUNNING;
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        navigator.stop();
        target = null;
    }

    /** Whether there is an item to go for now, for scoring the activity that runs this. */
    public static boolean anyNear(EntityLiving mob, Predicate<ItemStack> wanted, double range) {
        return nearest(mob, wanted, range) != null;
    }

    private EntityItem nearest(E mob) {
        return nearest(mob, wanted, range);
    }

    private static EntityItem nearest(EntityLiving mob, Predicate<ItemStack> wanted, double range) {
        List<?> items = mob.worldObj
            .getEntitiesWithinAABB(EntityItem.class, mob.boundingBox.expand(range, range / 2, range));
        EntityItem best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Object o : items) {
            EntityItem item = (EntityItem) o;
            double distance = mob.getDistanceSqToEntity(item);
            if (!item.isDead && distance < bestDistance
                && wanted.test(item.getEntityItem())
                && mob.getEntitySenses()
                    .canSee(item)) {
                best = item;
                bestDistance = distance;
            }
        }
        return best;
    }
}
