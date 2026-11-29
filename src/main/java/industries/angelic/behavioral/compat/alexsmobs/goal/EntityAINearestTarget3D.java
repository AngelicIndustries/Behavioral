package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.function.Predicate;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;

import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** {@code EntityAINearestTarget3D}: {@code NearestAttackableTargetGoal} looking as far up and down as across. */
public class EntityAINearestTarget3D<E extends EntityCreature, T extends EntityLivingBase>
    extends TargetGoals.NearestAttackable<E, T> {

    public EntityAINearestTarget3D(String path, NavProfile nav, Class<T> targetType, boolean checkSight) {
        this(path, nav, targetType, 10, checkSight, false, target -> true);
    }

    public EntityAINearestTarget3D(String path, NavProfile nav, Class<T> targetType, boolean checkSight,
        boolean nearbyOnly) {
        this(path, nav, targetType, 10, checkSight, nearbyOnly, target -> true);
    }

    public EntityAINearestTarget3D(String path, NavProfile nav, Class<T> targetType, int chance, boolean checkSight,
        boolean nearbyOnly, Predicate<T> condition) {
        super(path, nav, targetType, chance, checkSight, nearbyOnly, condition);
    }

    @Override
    protected AxisAlignedBB getTargetSearchArea(double range) {
        return mob.boundingBox.expand(range, range, range);
    }
}
