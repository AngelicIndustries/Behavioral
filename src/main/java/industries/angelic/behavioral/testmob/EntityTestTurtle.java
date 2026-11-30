package industries.angelic.behavioral.testmob;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.alexsmobs.EggLayer;

/**
 * A probe for Alex's Mobs' egg layers: mating leaves it carrying an egg, which it lays on sand as a cake, so tests
 * can see where it went. Tests drive it.
 */
public class EntityTestTurtle extends EntityAnimal implements EggLayer {

    private boolean egg;

    public EntityTestTurtle(World world) {
        super(world);
        setSize(0.9F, 0.5F);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(20.0D);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.2D);
    }

    @Override
    public boolean isAIEnabled() {
        return true;
    }

    @Override
    public EntityAgeable createChild(EntityAgeable mate) {
        return new EntityTestTurtle(worldObj);
    }

    @Override
    public boolean hasEgg() {
        return egg;
    }

    @Override
    public void setHasEgg(boolean egg) {
        this.egg = egg;
    }

    @Override
    public boolean isEggHabitat(World world, int x, int y, int z) {
        return world.getBlock(x, y, z) == Blocks.sand;
    }

    @Override
    public boolean layEgg(World world, int x, int y, int z) {
        return world.setBlock(x, y + 1, z, Blocks.cake);
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }
}
