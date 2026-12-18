package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;

import industries.angelic.behavioral.compat.alexsmobs.TargetsDroppedItems;
import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code CreatureAITargetItems}: with empty hands, goes for the nearest item within {@code radius} (9) blocks it
 * wants that has lain there longer than {@code tickThreshold}, checking with one chance in {@code chance} a check and
 * every half second, and takes one once within its reach. Flags: move.
 *
 * <p>
 * Better than the original: it keeps after an item that rolls away instead of walking to where it was for up to
 * three seconds, and taking an item doesn't clear the mob's attack target.
 */
public class CreatureAITargetItems<E extends EntityCreature> extends ModernGoal<E> {

    protected final int chance;
    private final int tickThreshold;
    private final float radius;
    private final Predicate<EntityItem> condition;
    private final Function<E, TargetsDroppedItems> view;
    protected EntityItem targetEntity;
    private boolean mustUpdate;

    public CreatureAITargetItems(String path, NavProfile nav, boolean checkSight) {
        this(path, nav, checkSight, 0);
    }

    public CreatureAITargetItems(String path, NavProfile nav, boolean checkSight, int tickThreshold) {
        this(path, nav, 10, tickThreshold, 9, item -> true, CreatureAITargetItems::own);
    }

    public CreatureAITargetItems(String path, NavProfile nav, boolean checkSight, boolean onlyNearby) {
        this(path, nav, 10, 0, 9, item -> true, CreatureAITargetItems::own);
    }

    /** Alex's Mobs' longest form: chance, sight, nearby, a condition on the item and how long it must have lain. */
    public CreatureAITargetItems(String path, NavProfile nav, int chance, boolean checkSight, boolean onlyNearby,
        Predicate<EntityItem> condition, int ticksExisted) {
        this(path, nav, chance, ticksExisted, 9, condition, CreatureAITargetItems::own);
    }

    public CreatureAITargetItems(String path, NavProfile nav, boolean checkSight, boolean onlyNearby, int tickThreshold,
        int radius) {
        this(path, nav, 10, tickThreshold, radius, item -> true, CreatureAITargetItems::own);
    }

    /** For a mob that can't implement {@link TargetsDroppedItems}: {@code view} gives it for the mob. */
    public CreatureAITargetItems(String path, NavProfile nav, int chance, int tickThreshold, int radius,
        Predicate<EntityItem> condition, Function<E, TargetsDroppedItems> view) {
        super(path, nav);
        this.chance = chance;
        this.tickThreshold = tickThreshold;
        this.radius = radius;
        this.condition = condition;
        this.view = view;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    private static TargetsDroppedItems own(EntityCreature mob) {
        return (TargetsDroppedItems) mob;
    }

    protected TargetsDroppedItems hunter() {
        return view.apply(mob);
    }

    @Override
    public boolean canUse() {
        if (mob.ridingEntity != null || mob.riddenByEntity != null || mob.getHeldItem() != null) {
            return false;
        }
        if (!mustUpdate) {
            boolean halfSecond = mob.worldObj.getTotalWorldTime() % 10L == 0L;
            if (!halfSecond && (mob.getAge() >= 100 || random().nextInt(Math.max(1, chance)) != 0)) {
                return false;
            }
        }
        targetEntity = nearestWanted();
        if (targetEntity == null) {
            return false;
        }
        mustUpdate = false;
        hunter().onFindTarget(targetEntity);
        return true;
    }

    private EntityItem nearestWanted() {
        AxisAlignedBB area = AxisAlignedBB.getBoundingBox(
            mob.posX + 0.5 - radius,
            mob.posY + 0.5 - radius,
            mob.posZ + 0.5 - radius,
            mob.posX + 0.5 + radius,
            mob.posY + 0.5 + radius,
            mob.posZ + 0.5 + radius);
        List<?> items = mob.worldObj.getEntitiesWithinAABB(EntityItem.class, area);
        TargetsDroppedItems hunter = hunter();
        EntityItem best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Object o : items) {
            EntityItem item = (EntityItem) o;
            ItemStack stack = item.getEntityItem();
            // Creative drops start with a despawn age of 4800. Alex's Mobs counts ticks since spawn.
            if (!item.isEntityAlive() || stack == null
                || stack.stackSize <= 0
                || item.ticksExisted <= tickThreshold
                || !hunter.canTargetItem(stack)
                || !condition.test(item)) {
                continue;
            }
            double distance = mob.getDistanceSqToEntity(item);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = item;
            }
        }
        return best;
    }

    /** {@code makeUpdate()}: look again at the next check, whatever the chance. */
    public void makeUpdate() {
        mustUpdate = true;
    }

    @Override
    public boolean canContinueToUse() {
        return (mob.width > 2.0F || !navigation().isDone()) && targetEntity != null && targetEntity.isEntityAlive();
    }

    @Override
    public void start() {
        navigation().moveTo(targetEntity.posX, targetEntity.posY, targetEntity.posZ, 1.0D);
    }

    @Override
    public void stop() {
        navigation().stop();
        targetEntity = null;
    }

    @Override
    public void tick() {
        if (targetEntity == null || !targetEntity.isEntityAlive()) {
            return;
        }
        navigation().moveTo(targetEntity.posX, targetEntity.posY, targetEntity.posZ, 1.0D);
        // Paths end short of an item under a wide body, so it walks the rest straight.
        if (mob.width > 2.0F && mob.onGround
            && mob.getEntitySenses()
                .canSee(targetEntity)) {
            moveControl().setWantedPosition(targetEntity.posX, targetEntity.posY, targetEntity.posZ, 1.0D);
        }
        TargetsDroppedItems hunter = hunter();
        if (mob.getDistanceSqToEntity(targetEntity) < hunter.getMaxDistToItem() && mob.getHeldItem() == null) {
            if (!hunter.mayTakeItem(targetEntity)) {
                targetEntity = null;
                navigation().stop();
                return;
            }
            hunter.onGetItem(targetEntity);
            ItemStack stack = targetEntity.getEntityItem();
            stack.stackSize--;
            if (stack.stackSize <= 0) {
                targetEntity.setDead();
            } else {
                targetEntity.setEntityItemStack(stack);
            }
            targetEntity = null;
            navigation().stop();
        }
    }
}
