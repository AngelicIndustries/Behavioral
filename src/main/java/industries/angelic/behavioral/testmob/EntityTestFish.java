package industries.angelic.behavioral.testmob;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/**
 * A probe for swimmers ported from modern versions: a body that doesn't steer itself, like a modern
 * {@code WaterAnimal}, so the brain's motor is the only thing moving it. It breathes water and dries out on land,
 * unless {@link #breathesAir} is set, when it drowns under water instead, like a dolphin. Tests drive it.
 */
public class EntityTestFish extends EntityCreature {

    public boolean breathesAir;

    public EntityTestFish(World world) {
        super(world);
        setSize(0.6F, 0.5F);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(10.0D);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.15D);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return !breathesAir;
    }

    @Override
    public boolean isPushedByWater() {
        return false;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public void onEntityUpdate() {
        int air = getAir();
        super.onEntityUpdate();
        if (breathesAir || !isEntityAlive()) {
            return;
        }
        if (isInWater()) {
            setAir(300);
        } else {
            setAir(--air);
            if (getAir() == -20) {
                setAir(0);
                attackEntityFrom(DamageSource.drown, 2.0F);
            }
        }
    }
}
