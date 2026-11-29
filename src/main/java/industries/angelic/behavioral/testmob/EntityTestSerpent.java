package industries.angelic.behavioral.testmob;

import net.minecraft.entity.Entity;
import net.minecraft.entity.IEntityMultiPart;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

import industries.angelic.behavioral.entity.BehavioralCreature;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.entity.body.SegmentedBody;

/** A probe for multipart bodies: a head with eight segments trailing it. Its tail takes half damage. */
public class EntityTestSerpent extends BehavioralCreature implements IEntityMultiPart {

    private final SegmentedBody body = new SegmentedBody(this, 8, 0.8, 0.7f, 0.7f, 35).withDamageFactor(5, 0.5f);

    public EntityTestSerpent(World world) {
        super(world);
        setSize(0.8f, 0.8f);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(40);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.25);
    }

    @Override
    protected Brain<?> createBrain() {
        return new Brain<>(this, TestSerpentBehavior.BEHAVIOR);
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        body.update(this);
    }

    @Override
    public Entity[] getParts() {
        return body.parts();
    }

    public SegmentedBody body() {
        return body;
    }

    @Override
    public World func_82194_d() {
        return worldObj;
    }

    @Override
    public boolean attackEntityFromPart(EntityDragonPart part, DamageSource source, float amount) {
        return attackEntityFrom(source, amount * body.damageFactor(part));
    }
}
