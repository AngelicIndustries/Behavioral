package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Function;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.alexsmobs.HerdPanic;
import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code AnimalAIHerdPanic}: when hurt by something alive, a herd animal that {@code canPanic} spreads the fright to
 * the herd within 15 blocks, which then flees too, and runs up to 16 blocks away from the attacker over land. One that
 * can't panic just runs about; a burning one heads for water within 5 blocks. Flags: move.
 */
public class AnimalAIHerdPanic<E extends EntityCreature> extends ModernGoal<E> {

    protected final double speed;
    private final Function<E, HerdPanic> view;
    private Vec3 wanted;

    public AnimalAIHerdPanic(String path, NavProfile nav, double speed) {
        this(path, nav, speed, AnimalAIHerdPanic::own);
    }

    /** For a mob that can't implement {@link HerdPanic}: {@code view} gives it for each of the herd. */
    public AnimalAIHerdPanic(String path, NavProfile nav, double speed, Function<E, HerdPanic> view) {
        super(path, nav);
        this.speed = speed;
        this.view = view;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    private static HerdPanic own(EntityCreature mob) {
        return mob instanceof HerdPanic ? (HerdPanic) mob : null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean canUse() {
        EntityLivingBase attacker = mob.getAITarget();
        if (attacker == null || !attacker.isEntityAlive()) {
            return false;
        }
        if (mob.isBurning() && !mob.isImmuneToFire()) {
            wanted = RandomPos.nearestWater(mob, 5, 4);
            if (wanted != null) {
                return true;
            }
        }
        HerdPanic self = view.apply(mob);
        if (self == null || !self.canPanic()) {
            wanted = RandomPos.find(mob, navProfile(), 5, 4, RandomPos.Where.LAND);
            return wanted != null;
        }
        AxisAlignedBB area = AxisAlignedBB
            .getBoundingBox(
                mob.posX + 0.5,
                mob.posY + 0.5,
                mob.posZ + 0.5,
                mob.posX + 0.5,
                mob.posY + 0.5,
                mob.posZ + 0.5)
            .expand(15.0D, 15.0D, 15.0D);
        List<?> herd = mob.worldObj.getEntitiesWithinAABB(mob.getClass(), area);
        for (Object o : herd) {
            E other = (E) o;
            HerdPanic panic = view.apply(other);
            if (other != mob && panic != null && panic.canPanic()) {
                other.setRevengeTarget(attacker);
            }
        }
        wanted = RandomPos.away(mob, navProfile(), 16, 7, RandomPos.Where.LAND, attacker.posX, attacker.posZ);
        return wanted != null;
    }

    @Override
    public void start() {
        HerdPanic self = view.apply(mob);
        if (self != null) {
            self.onPanic();
        }
        navigation().moveTo(wanted.xCoord, wanted.yCoord, wanted.zCoord, speed);
    }

    @Override
    public boolean canContinueToUse() {
        return !navigation().isDone();
    }
}
