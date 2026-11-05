package industries.angelic.behavioral.testmob;

import net.minecraft.block.Block;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.world.World;

import industries.angelic.behavioral.entity.BehavioralCreature;
import industries.angelic.behavioral.entity.Brain;

/** A development test mob with a cow's body. It never spawns naturally; {@code /behavioral spawn} places it. */
public class EntityTestCow extends BehavioralCreature {

    public EntityTestCow(World world) {
        super(world);
        setSize(0.9F, 1.3F);
    }

    @Override
    protected Brain<?> createBrain() {
        return new Brain<>(this, TestCowBehavior.BEHAVIOR);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(10.0D);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.2D);
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    protected String getLivingSound() {
        return "mob.cow.say";
    }

    @Override
    protected String getHurtSound() {
        return "mob.cow.hurt";
    }

    @Override
    protected String getDeathSound() {
        return "mob.cow.hurt";
    }

    @Override
    protected void func_145780_a(int x, int y, int z, Block block) {
        playSound("mob.cow.step", 0.15F, 1.0F);
    }

    @Override
    protected float getSoundVolume() {
        return 0.4F;
    }
}
