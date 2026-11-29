package industries.angelic.behavioral.testmob;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.alexsmobs.HerdPanic;
import industries.angelic.behavioral.compat.alexsmobs.goal.AnimalAIHerdPanic;
import industries.angelic.behavioral.compat.alexsmobs.goal.AnimalAIWanderRanged;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.BreedGoal;
import industries.angelic.behavioral.compat.modern.goal.FloatGoal;
import industries.angelic.behavioral.compat.modern.goal.FollowParentGoal;
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.compat.modern.goal.TemptGoal;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * A sample port of Alex's Mobs' gazelle: its body and numbers from the 1.20.1 catalogue (0.85 by 1.25, 8 health,
 * speed 0.25), its interface ({@code IHerdPanic}), and its {@code registerGoals} line for line in {@link #BEHAVIOR}.
 * Wheat stands in for its breeding tag. Tests drive it; it never spawns naturally.
 */
public class EntityTestGazelle extends EntityAnimal implements HerdPanic {

    static final NavProfile NAV = NavProfile.MODERN_WALKER;

    /**
     * Alex's Mobs' {@code EntityGazelle.registerGoals}:
     *
     * <pre>
     * goalSelector.addGoal(0, new FloatGoal(this));
     * goalSelector.addGoal(1, new AnimalAIHerdPanic(this, 1.1D));
     * goalSelector.addGoal(2, new BreedGoal(this, 1.0D));
     * goalSelector.addGoal(4, new FollowParentGoal(this, 1.1D));
     * goalSelector.addGoal(4, new TemptGoal(this, 1.1D, Ingredient.of(AMTagRegistry.GAZELLE_BREEDABLES), false));
     * goalSelector.addGoal(5, new AnimalAIWanderRanged(this, 100, 1.0D, 25, 7));
     * goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 15.0F));
     * goalSelector.addGoal(7, new RandomLookAroundGoal(this));
     * </pre>
     */
    public static final Behavior<EntityTestGazelle> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityTestGazelle>targetSelector()
                    .build(),
                ModernGoals.<EntityTestGazelle>goalSelector()
                    .add(0, "float", p -> new FloatGoal<>(p, NAV))
                    .add(1, "herdPanic", p -> new AnimalAIHerdPanic<>(p, NAV, 1.1D))
                    .add(2, "breed", p -> new BreedGoal<>(p, NAV, 1.0D))
                    .add(4, "followParent", p -> new FollowParentGoal<>(p, NAV, 1.1D))
                    .add(4, "tempt", p -> new TemptGoal<>(p, NAV, 1.1D, TemptGoal.anyOf(Items.wheat), false))
                    .add(5, "wander", p -> new AnimalAIWanderRanged<>(p, NAV, 100, 1.0D, 25, 7))
                    .add(6, "lookAtPlayer", p -> new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 15.0F))
                    .add(7, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NAV))
                    .build(),
                ModernGoals.controls()))
        .walk(WalkProfile.NATURAL)
        .build();

    public int panics;

    public EntityTestGazelle(World world) {
        super(world);
        setSize(0.85F, 1.25F);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(8.0D);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.25D);
    }

    @Override
    public boolean isAIEnabled() {
        return true;
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return stack != null && stack.getItem() == Items.wheat;
    }

    @Override
    public EntityAgeable createChild(EntityAgeable mate) {
        return new EntityTestGazelle(worldObj);
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public void onPanic() {
        panics++;
    }

    @Override
    public boolean canPanic() {
        return true;
    }
}
