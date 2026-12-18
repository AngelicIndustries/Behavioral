package industries.angelic.behavioral.compat.alexsmobs;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import industries.angelic.behavioral.compat.alexsmobs.goal.AIFlyIdle;
import industries.angelic.behavioral.compat.alexsmobs.goal.AnimalAIHerdPanic;
import industries.angelic.behavioral.compat.alexsmobs.goal.AnimalAIHurtByTargetNotBaby;
import industries.angelic.behavioral.compat.alexsmobs.goal.AnimalAIPanicBaby;
import industries.angelic.behavioral.compat.alexsmobs.goal.AnimalAIRideParent;
import industries.angelic.behavioral.compat.alexsmobs.goal.AnimalAIWanderRanged;
import industries.angelic.behavioral.compat.alexsmobs.goal.AnimatedMeleeGoal;
import industries.angelic.behavioral.compat.alexsmobs.goal.CreatureAITargetItems;
import industries.angelic.behavioral.compat.alexsmobs.goal.EntityAINearestTarget3D;
import industries.angelic.behavioral.compat.alexsmobs.goal.FlyingAIFollowOwner;
import industries.angelic.behavioral.compat.alexsmobs.goal.LayEggGoal;
import industries.angelic.behavioral.compat.alexsmobs.goal.MateGoal;
import industries.angelic.behavioral.compat.alexsmobs.goal.TameableAIFollowOwner;
import industries.angelic.behavioral.compat.alexsmobs.goal.TameableAITempt;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.AvoidEntityGoal;
import industries.angelic.behavioral.compat.modern.goal.BreedGoal;
import industries.angelic.behavioral.compat.modern.goal.FollowParentGoal;
import industries.angelic.behavioral.compat.modern.goal.MeleeAttackGoal;
import industries.angelic.behavioral.compat.modern.goal.PanicGoal;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.compat.modern.goal.SitWhenOrderedToGoal;
import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.compat.modern.goal.TemptGoal;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.HopMotor;
import industries.angelic.behavioral.entity.SteerMotor;
import industries.angelic.behavioral.entity.SwitchMotor;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.entity.nav.Navigator;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.Parity;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityTameable;
import industries.angelic.behavioral.testmob.EntityTestBird;
import industries.angelic.behavioral.testmob.EntityTestBiter;
import industries.angelic.behavioral.testmob.EntityTestGazelle;
import industries.angelic.behavioral.testmob.EntityTestTurtle;

/**
 * Alex's Mobs' shared land goals and the modern ones they build on, each on a vanilla body driven by a brain made
 * the way a port's {@code registerGoals} would make it.
 */
public final class AlexsMobsGameTests {

    static final NavProfile NAV = NavProfile.MODERN_WALKER;

    private AlexsMobsGameTests() {}

    /** A brain of modern goal and target selectors on a walker's body. */
    static <E extends EntityLiving> Behavior<E> brain(ModernGoals.Builder<E> goals, ModernGoals.Builder<E> targets) {
        return Behavior.builder(Nodes.parallel("ai", targets.build(), goals.build(), ModernGoals.controls()))
            .walk(WalkProfile.NATURAL)
            .build();
    }

    static <E extends EntityLiving> Behavior<E> brain(ModernGoals.Builder<E> goals) {
        return brain(goals, ModernGoals.<E>targetSelector());
    }

    static double horizontal(EntityLiving a, double x, double z) {
        return Math.hypot(a.posX - x, a.posZ - z);
    }

    @GameTest(timeout = 300, description = "two pigs in love on BreedGoal have a piglet")
    public static void breedGoalBreeds(TestContext t) {
        EntityPig first = t.spawn(EntityPig::new, -3, 0);
        EntityPig second = t.spawn(EntityPig::new, 3, 0);
        TestPlayer farmer = t.player("Farmer", 0, 8);
        t.sequence()
            .then(() -> {
                for (EntityPig pig : new EntityPig[] { first, second }) {
                    Hosts.drive(
                        pig,
                        brain(
                            ModernGoals.<EntityPig>goalSelector()
                                .add(2, "breed", p -> new BreedGoal<>(p, NAV, 1.0D))));
                    pig.func_146082_f(farmer.entity());
                }
            })
            .waitUntil(
                "a piglet is born",
                () -> t.world().loadedEntityList.stream()
                    .anyMatch(o -> o instanceof EntityPig && ((EntityAnimal) o).isChild()),
                280)
            .succeed();
    }

    @GameTest(timeout = 500, description = "a pig on TemptGoal follows a player holding a carrot, and not one without")
    public static void temptGoalFollowsCarrot(TestContext t) {
        EntityPig pig = t.spawn(EntityPig::new, 0, 0);
        TestPlayer player = t.player("Farmer", 4, 0);
        t.sequence()
            .then(() -> {
                Hosts.drive(
                    pig,
                    brain(
                        ModernGoals.<EntityPig>goalSelector()
                            .add(
                                4,
                                "tempt",
                                p -> new TemptGoal<>(p, NAV, 1.2D, TemptGoal.anyOf(Items.carrot), false))));
                player.entity().inventory.setInventorySlotContents(0, new ItemStack(Items.carrot));
                player.entity().inventory.currentItem = 0;
                player.walkTo(t.x(9), t.z(6));
            })
            .waitUntil("the player has walked off", () -> !player.isWalking(), 200)
            .waitUntil("the pig follows to within 4 blocks", () -> player.distanceTo(pig) < 4, 200)
            .then(() -> {
                player.entity().inventory.setInventorySlotContents(0, null);
                player.walkTo(t.x(9), t.z(-7));
            })
            .waitUntil("the player has walked off again", () -> !player.isWalking(), 200)
            .waitTicks(60)
            .then(() -> t.check(player.distanceTo(pig) > 8, "the pig followed an empty hand"))
            .succeed();
    }

    @GameTest(timeout = 300, description = "a piglet on FollowParentGoal walks to an adult 7 blocks off")
    public static void followParentGoalFollows(TestContext t) {
        // FollowParentGoal looks 8 blocks across.
        EntityPig adult = t.spawn(EntityPig::new, 3.5, 0);
        EntityPig piglet = t.spawn(EntityPig::new, -3.5, 0);
        t.player("Watcher", 0, 16);
        t.sequence()
            .then(() -> {
                piglet.setGrowingAge(-24000);
                Hosts.drive(
                    piglet,
                    brain(
                        ModernGoals.<EntityPig>goalSelector()
                            .add(5, "followParent", p -> new FollowParentGoal<>(p, NAV, 1.1D))));
                Hosts.drive(adult, brain(ModernGoals.<EntityPig>goalSelector()));
            })
            .waitUntil("the piglet is within 3.5 blocks", () -> piglet.getDistanceToEntity(adult) < 3.5, 280)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a piglet on AnimalAIRideParent climbs onto an adult")
    public static void rideParentClimbsOn(TestContext t) {
        EntityPig adult = t.spawn(EntityPig::new, 4, 0);
        EntityPig piglet = t.spawn(EntityPig::new, -4, 0);
        t.player("Watcher", 0, 16);
        t.sequence()
            .then(() -> {
                piglet.setGrowingAge(-24000);
                Hosts.drive(
                    piglet,
                    brain(
                        ModernGoals.<EntityPig>goalSelector()
                            .add(3, "rideParent", p -> new AnimalAIRideParent<>(p, NAV, 1.2D))));
                Hosts.drive(adult, brain(ModernGoals.<EntityPig>goalSelector()));
            })
            .waitUntil("the piglet rides the adult", () -> piglet.ridingEntity == adult, 280)
            .succeed();
    }

    @GameTest(timeout = 300, description = "with AnimalAIPanicBaby a hit piglet runs and a hit adult doesn't")
    public static void panicBabyOnlyBabiesRun(TestContext t) {
        EntityPig adult = t.spawn(EntityPig::new, -3, 0);
        EntityPig piglet = t.spawn(EntityPig::new, 3, 0);
        TestPlayer player = t.player("Bully", 0, 2);
        double[] start = new double[4];
        t.sequence()
            .then(() -> {
                piglet.setGrowingAge(-24000);
                for (EntityPig pig : new EntityPig[] { adult, piglet }) {
                    Hosts.drive(
                        pig,
                        brain(
                            ModernGoals.<EntityPig>goalSelector()
                                .add(1, "panicBaby", p -> new AnimalAIPanicBaby<>(p, NAV, 1.25D))));
                }
            })
            .waitTicks(5)
            .then(() -> {
                player.attack(adult);
                player.attack(piglet);
            })
            // Measured once the knockback is over.
            .waitTicks(15)
            .then(() -> {
                start[0] = adult.posX;
                start[1] = adult.posZ;
                start[2] = piglet.posX;
                start[3] = piglet.posZ;
            })
            .waitUntil("the piglet runs", () -> horizontal(piglet, start[2], start[3]) > 2.5, 200)
            .waitTicks(20)
            .then(() -> t.check(horizontal(adult, start[0], start[1]) < 1.0, "the adult ran too"))
            .succeed();
    }

    /** A herd that can always panic, for pigs, which can't implement {@link HerdPanic}. */
    private static final HerdPanic ALWAYS = new HerdPanic() {

        @Override
        public void onPanic() {}

        @Override
        public boolean canPanic() {
            return true;
        }
    };

    @GameTest(
        timeout = 400,
        description = "hitting one pig on AnimalAIHerdPanic sends its herd running from the player")
    public static void herdPanicSpreads(TestContext t) {
        List<EntityPig> herd = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            herd.add(t.spawn(EntityPig::new, -2 + i, 3 + (i % 2)));
        }
        TestPlayer player = t.player("Bully", 0, 0);
        double[] before = new double[1];
        t.sequence()
            .then(() -> {
                for (EntityPig pig : herd) {
                    Hosts.drive(
                        pig,
                        brain(
                            ModernGoals.<EntityPig>goalSelector()
                                .add(1, "herdPanic", p -> new AnimalAIHerdPanic<>(p, NAV, 1.5D, mob -> ALWAYS))));
                }
            })
            .waitTicks(5)
            .then(() -> {
                before[0] = meanDistance(herd, player.entity());
                player.attack(herd.get(0));
            })
            .waitTicks(100)
            .then(() -> {
                int ran = 0;
                for (EntityPig pig : herd) {
                    if (pig.getDistanceToEntity(player.entity()) > 6) {
                        ran++;
                    }
                }
                t.check(ran >= 4, "only " + ran + " of 5 pigs ran from the player");
                t.check(
                    meanDistance(herd, player.entity()) > before[0] + 4,
                    "the herd didn't get farther from the player");
            })
            .succeed();
    }

    private static double meanDistance(List<? extends EntityLiving> mobs, EntityPlayer player) {
        double sum = 0;
        for (EntityLiving mob : mobs) {
            sum += mob.getDistanceToEntity(player);
        }
        return sum / mobs.size();
    }

    @GameTest(
        timeout = 1300,
        description = "a pig on AnimalAIWanderRanged roams past the 10 blocks a plain stroll reaches")
    public static void wanderRangedRoamsFar(TestContext t) {
        EntityPig pig = t.spawn(EntityPig::new, 0, 0);
        t.player("Watcher", 0, 30)
            .gameMode(net.minecraft.world.WorldSettings.GameType.CREATIVE);
        double[] farthest = new double[1];
        t.always("tracking", () -> {
            farthest[0] = Math.max(farthest[0], horizontal(pig, t.x(0), t.z(0)));
            return true;
        });
        t.sequence()
            .then(
                () -> Hosts.drive(
                    pig,
                    brain(
                        ModernGoals.<EntityPig>goalSelector()
                            .add(5, "wander", p -> new AnimalAIWanderRanged<>(p, NAV, 20, 1.0D, 18, 7)))))
            .waitUntil("the pig is 12 blocks from where it started", () -> farthest[0] > 12, 1250)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a pig on AvoidEntityGoal keeps away from a zombie walking at it")
    public static void avoidEntityGoalFlees(TestContext t) {
        EntityPig pig = t.spawn(EntityPig::new, 0, 0);
        EntityZombie zombie = t.spawn(EntityZombie::new, -6, 0);
        TestPlayer target = t.player("Bait", 14, 0)
            .undying()
            .gameMode(net.minecraft.world.WorldSettings.GameType.CREATIVE);
        double[] closest = { Double.MAX_VALUE };
        t.always("tracking", () -> {
            if (t.tick() > 40) {
                closest[0] = Math.min(closest[0], pig.getDistanceToEntity(zombie));
            }
            return true;
        });
        t.sequence()
            .then(() -> {
                Hosts.drive(
                    pig,
                    brain(
                        ModernGoals.<EntityPig>goalSelector()
                            .add(
                                1,
                                "avoid",
                                p -> new AvoidEntityGoal<EntityPig, EntityZombie>(
                                    p,
                                    NAV,
                                    EntityZombie.class,
                                    8.0F,
                                    1.0D,
                                    1.4D))));
                zombie.setAttackTarget(null);
            })
            .then(
                () -> zombie.getNavigator()
                    .tryMoveToXYZ(t.x(14), t.y(0), t.z(0), 1.0D))
            .waitTicks(200)
            .then(() -> t.check(closest[0] > 2.5, "the zombie got within " + closest[0] + " blocks of the pig"))
            .succeed();
    }

    /** A pig that eats carrots off the ground, the way an Alex's Mobs mob takes items. */
    private static final class CarrotEater implements TargetsDroppedItems {

        int eaten;

        @Override
        public boolean canTargetItem(ItemStack stack) {
            return stack.getItem() == Items.carrot;
        }

        @Override
        public void onGetItem(EntityItem item) {
            eaten++;
        }
    }

    @GameTest(timeout = 80, description = "a creative drop still waits for the item goal's pickup threshold")
    public static void creativeDropWaitsForPickup(TestContext t) {
        EntityPig pig = t.spawn(EntityPig::new, 0, 0);
        t.player("Watcher", 0, 16);
        CarrotEater eater = new CarrotEater();
        EntityItem carrot = new EntityItem(t.world(), t.x(0), t.y(0), t.z(0), new ItemStack(Items.carrot));
        carrot.motionX = carrot.motionY = carrot.motionZ = 0;
        carrot.setAgeToCreativeDespawnTime();
        t.world()
            .spawnEntityInWorld(carrot);
        t.onEnd(carrot::setDead);
        t.sequence()
            .then(
                () -> Hosts.drive(
                    pig,
                    brain(
                        ModernGoals.<EntityPig>goalSelector(),
                        ModernGoals.<EntityPig>targetSelector()
                            .add(
                                1,
                                "items",
                                p -> new CreatureAITargetItems<>(p, NAV, 1, 30, 9, i -> true, mob -> eater)))))
            .waitUntil("the pig takes the carrot", () -> eater.eaten > 0, 60)
            .then(() -> t.check(carrot.ticksExisted > 30, "took a creative drop at tick " + carrot.ticksExisted))
            .succeed();
    }

    @GameTest(
        timeout = 400,
        description = "a pig on CreatureAITargetItems walks to a carrot on the ground and takes it")
    public static void targetItemsTakesCarrot(TestContext t) {
        EntityPig pig = t.spawn(EntityPig::new, -4, 0);
        t.player("Watcher", 0, 16);
        CarrotEater eater = new CarrotEater();
        EntityItem[] carrot = new EntityItem[1];
        t.sequence()
            .then(() -> {
                carrot[0] = new EntityItem(t.world(), t.x(4), t.y(0), t.z(2), new ItemStack(Items.carrot, 2));
                carrot[0].motionX = carrot[0].motionY = carrot[0].motionZ = 0;
                t.world()
                    .spawnEntityInWorld(carrot[0]);
                Hosts.drive(
                    pig,
                    brain(
                        ModernGoals.<EntityPig>goalSelector(),
                        ModernGoals.<EntityPig>targetSelector()
                            .add(
                                1,
                                "items",
                                p -> new CreatureAITargetItems<>(p, NAV, 10, 0, 9, i -> true, mob -> eater))));
            })
            .waitUntil("the pig eats both carrots", () -> eater.eaten == 2, 380)
            .then(() -> t.check(!carrot[0].isEntityAlive(), "the carrots are still on the ground"))
            .succeed();
    }

    @GameTest(
        timeout = 200,
        description = "EntityAINearestTarget3D finds a player 8 blocks overhead that the 2D goal misses")
    public static void nearestTarget3DLooksUp(TestContext t) {
        t.fill(-2, 7, 6, 2, 7, 10, Blocks.glass);
        EntityWolf flat = t.spawn(EntityWolf::new, -2, 8);
        EntityWolf full = t.spawn(EntityWolf::new, 2, 8);
        TestPlayer player = t.player("Overhead", 0, 8);
        t.sequence()
            .then(() -> {
                player.entity()
                    .setPositionAndUpdate(t.x(0), t.y(8), t.z(8));
                Hosts.drive(
                    flat,
                    brain(
                        ModernGoals.<EntityWolf>goalSelector(),
                        ModernGoals.<EntityWolf>targetSelector()
                            .add(
                                1,
                                "nearest",
                                p -> new TargetGoals.NearestAttackable<>(
                                    p,
                                    NAV,
                                    EntityPlayer.class,
                                    1,
                                    false,
                                    x -> true))));
                Hosts.drive(
                    full,
                    brain(
                        ModernGoals.<EntityWolf>goalSelector(),
                        ModernGoals.<EntityWolf>targetSelector()
                            .add(
                                1,
                                "nearest3D",
                                p -> new EntityAINearestTarget3D<>(
                                    p,
                                    NAV,
                                    EntityPlayer.class,
                                    1,
                                    false,
                                    false,
                                    x -> true))));
            })
            .waitUntil("the 3D wolf targets the player", () -> full.getAttackTarget() == player.entity(), 100)
            .waitTicks(40)
            .then(() -> t.check(flat.getAttackTarget() == null, "the 2D goal found the player too"))
            .succeed();
    }

    @GameTest(
        timeout = 300,
        description = "with AnimalAIHurtByTargetNotBaby a hit piglet calls the adults and stays out of it")
    public static void hurtByNotBabyCallsAdults(TestContext t) {
        EntityPig piglet = t.spawn(EntityPig::new, 0, 0);
        EntityPig first = t.spawn(EntityPig::new, -4, 2);
        EntityPig second = t.spawn(EntityPig::new, 4, 2);
        EntityPig other = t.spawn(EntityPig::new, 0, 5);
        TestPlayer player = t.player("Bully", 0, -3);
        t.sequence()
            .then(() -> {
                piglet.setGrowingAge(-24000);
                other.setGrowingAge(-24000);
                for (EntityPig pig : new EntityPig[] { piglet, first, second, other }) {
                    Hosts.drive(
                        pig,
                        brain(
                            ModernGoals.<EntityPig>goalSelector(),
                            ModernGoals.<EntityPig>targetSelector()
                                .add(1, "hurtBy", p -> new AnimalAIHurtByTargetNotBaby<>(p, NAV, true))));
                }
            })
            .waitTicks(5)
            .then(() -> player.attack(piglet))
            .waitUntil(
                "both adults target the player",
                () -> first.getAttackTarget() == player.entity() && second.getAttackTarget() == player.entity(),
                100)
            .waitTicks(5)
            .then(() -> {
                t.check(piglet.getAttackTarget() == null, "the piglet targets the player");
                t.check(other.getAttackTarget() == null, "another piglet was called");
            })
            .succeed();
    }

    @GameTest(
        timeout = 400,
        description = "a tamed wolf on the owner target goals fights what its owner hits, unless sitting")
    public static void ownerTargetsFollowTheOwner(TestContext t) {
        EntityWolf wolf = t.spawn(EntityWolf::new, 0, 0);
        EntityPig pig = t.spawn(EntityPig::new, 4, 3);
        EntityPig spared = t.spawn(EntityPig::new, -4, 3);
        TestPlayer owner = t.player("Owner", 0, 2);
        t.sequence()
            .then(() -> {
                wolf.setTamed(true);
                wolf.func_152115_b(
                    owner.entity()
                        .getUniqueID()
                        .toString());
                Hosts.drive(
                    wolf,
                    brain(
                        ModernGoals.<EntityWolf>goalSelector()
                            .add(2, "sit", p -> new SitWhenOrderedToGoal<>(p, NAV))
                            .add(4, "melee", p -> new MeleeAttackGoal<>(p, NAV, 1.0D, true)),
                        ModernGoals.<EntityWolf>targetSelector()
                            .add(1, "ownerHurtBy", p -> new TargetGoals.OwnerHurtBy<>(p, NAV))
                            .add(2, "ownerHurt", p -> new TargetGoals.OwnerHurt<>(p, NAV))));
                for (EntityPig p : new EntityPig[] { pig, spared }) {
                    Hosts.drive(p, brain(ModernGoals.<EntityPig>goalSelector()));
                }
            })
            .then(() -> owner.attack(pig))
            .waitUntil("the wolf targets the pig", () -> wolf.getAttackTarget() == pig, 60)
            .waitUntil("the wolf hurts the pig", () -> pig.getHealth() < pig.getMaxHealth() - 2, 200)
            .then(() -> {
                ((AccessorEntityTameable) wolf).behavioral$getSitGoal()
                    .setSitting(true);
                wolf.setAttackTarget(null);
            })
            .waitTicks(30)
            .then(() -> owner.attack(spared))
            .waitTicks(40)
            .then(() -> t.check(wolf.getAttackTarget() != spared, "a sitting wolf took up its owner's fight"))
            .succeed();
    }

    @GameTest(timeout = 500, description = "TameableAITempt draws a wild wolf to a bone and stops once it is tamed")
    public static void tameableTemptOnlyWild(TestContext t) {
        EntityWolf wolf = t.spawn(EntityWolf::new, 0, 0);
        TestPlayer player = t.player("Tamer", 4, 0);
        t.sequence()
            .then(() -> {
                Hosts.drive(
                    wolf,
                    brain(
                        ModernGoals.<EntityWolf>goalSelector()
                            .add(
                                3,
                                "tempt",
                                p -> new TameableAITempt<>(p, NAV, 1.1D, TemptGoal.anyOf(Items.bone), false))));
                player.entity().inventory.setInventorySlotContents(0, new ItemStack(Items.bone));
                player.entity().inventory.currentItem = 0;
                player.walkTo(t.x(9), t.z(6));
            })
            .waitUntil("the player has walked off", () -> !player.isWalking(), 200)
            .waitUntil("the wolf follows to within 4 blocks", () -> player.distanceTo(wolf) < 4, 200)
            .then(() -> {
                wolf.setTamed(true);
                player.walkTo(t.x(9), t.z(-7));
            })
            .waitUntil("the player has walked off again", () -> !player.isWalking(), 200)
            .waitTicks(60)
            .then(() -> t.check(player.distanceTo(wolf) > 8, "the tamed wolf was still tempted"))
            .succeed();
    }

    /** A pet whose wish to follow the test switches. */
    private static final class Switch implements Follower {

        boolean follow = true;

        @Override
        public boolean shouldFollow() {
            return follow;
        }
    }

    @GameTest(
        timeout = 900,
        description = "a wolf on TameableAIFollowOwner keeps up, teleports from far behind, and stays when it shouldn't follow")
    public static void tameableFollowOwnerFollows(TestContext t) {
        EntityWolf wolf = t.spawn(EntityWolf::new, 0, 0);
        TestPlayer owner = t.player("Owner", 2, 0);
        Switch follower = new Switch();
        t.sequence()
            .then(() -> {
                wolf.setTamed(true);
                wolf.func_152115_b(
                    owner.entity()
                        .getUniqueID()
                        .toString());
                Hosts.drive(
                    wolf,
                    brain(
                        ModernGoals.<EntityWolf>goalSelector()
                            .add(
                                6,
                                "follow",
                                p -> new TameableAIFollowOwner<>(p, NAV, 1.0D, 10.0F, 2.0F, false, mob -> follower))));
                owner.walkTo(t.x(16), t.z(10));
            })
            .waitUntil("the owner is far off", () -> !owner.isWalking(), 200)
            .waitUntil("the wolf catches up", () -> owner.distanceTo(wolf) < 5, 200)
            .then(
                () -> owner.entity()
                    .setPositionAndUpdate(t.x(-20), t.y(0), t.z(-14)))
            .waitUntil("the wolf teleports to the owner", () -> owner.distanceTo(wolf) < 5, 100)
            .then(() -> {
                follower.follow = false;
                owner.walkTo(t.x(0), t.z(12));
            })
            .waitUntil("the owner is far off again", () -> !owner.isWalking(), 300)
            .waitTicks(40)
            .then(() -> t.check(owner.distanceTo(wolf) > 15, "the wolf followed although it shouldn't"))
            .succeed();
    }

    @GameTest(timeout = 400, description = "a herd of sample gazelles runs when one is hit, as in Alex's Mobs")
    public static void gazelleHerdRuns(TestContext t) {
        List<EntityTestGazelle> herd = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            herd.add(t.spawn(EntityTestGazelle::new, -4 + 2 * i, 4 + (i % 2)));
        }
        TestPlayer player = t.player("Hunter", 0, 0);
        double[] swiftest = new double[1];
        t.always("tracking", () -> {
            for (EntityTestGazelle gazelle : herd) {
                swiftest[0] = Math.max(swiftest[0], Math.hypot(gazelle.motionX, gazelle.motionZ));
            }
            return true;
        });
        t.sequence()
            .then(() -> t.check(Hosts.isReplaced(herd.get(0)), "the gazelle has no brain"))
            .waitTicks(5)
            .then(() -> player.attack(herd.get(2)))
            .waitTicks(100)
            .then(() -> {
                int ran = 0;
                int panicked = 0;
                for (EntityTestGazelle gazelle : herd) {
                    if (gazelle.getDistanceToEntity(player.entity()) > 8) {
                        ran++;
                    }
                    panicked += gazelle.panics > 0 ? 1 : 0;
                }
                t.check(ran >= 4, "only " + ran + " of 5 gazelles ran");
                t.check(panicked == 5, "only " + panicked + " of 5 gazelles panicked");
                // Reference from the 1.20.1 trace: panicking gazelles moved at 0.53 blocks a tick. A reference,
                // not a target.
                Parity speed = t.parity("fastest gazelle, blocks per tick");
                speed.vanilla(0.53);
                speed.port(swiftest[0]);
                speed.report();
            })
            .succeed();
    }

    @GameTest(
        timeout = 1300,
        description = "sample gazelles roam the way Alex's Mobs' do, compared with the 1.20.1 trace")
    public static void gazellesRoam(TestContext t) {
        List<EntityTestGazelle> herd = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            double angle = Math.PI * i / 2;
            herd.add(t.spawn(EntityTestGazelle::new, Math.cos(angle) * 10, Math.sin(angle) * 10));
        }
        t.player("Watcher", 0, 0)
            .gameMode(net.minecraft.world.WorldSettings.GameType.CREATIVE)
            .entity()
            .setPosition(t.x(0), t.y(12), t.z(0));
        double[] walked = new double[herd.size()];
        int[] moving = new int[herd.size()];
        double[][] last = new double[herd.size()][];
        t.always("tracking", () -> {
            for (int i = 0; i < herd.size(); i++) {
                EntityTestGazelle gazelle = herd.get(i);
                if (last[i] != null) {
                    double step = Math.hypot(gazelle.posX - last[i][0], gazelle.posZ - last[i][1]);
                    walked[i] += step;
                    if (step > 0.01) {
                        moving[i]++;
                    }
                }
                last[i] = new double[] { gazelle.posX, gazelle.posZ };
            }
            return true;
        });
        t.sequence()
            .waitTicks(1200)
            .then(() -> {
                Parity distance = t.parity("gazelle blocks walked a minute");
                Parity share = t.parity("gazelle share of ticks moving");
                // Reference from the 1.20.1 trace of the wander scenario.
                distance.vanilla(57.3);
                share.vanilla(0.389);
                for (int i = 0; i < herd.size(); i++) {
                    distance.port(walked[i]);
                    share.port(moving[i] / 1200.0);
                    t.check(walked[i] > 10, "a gazelle walked only " + Math.round(walked[i]) + " blocks");
                }
                distance.report();
                share.report();
            })
            .succeed();
    }

    @GameTest(
        timeout = 400,
        description = "a biter on AnimatedMeleeGoal chases a player and lands its blows on the strike tick")
    public static void animatedMeleeStrikesOnTime(TestContext t) {
        EntityTestBiter biter = t.spawn(EntityTestBiter::new, -8, 0);
        TestPlayer player = t.player("Victim", 8, 0)
            .undying();
        t.sequence()
            .then(
                () -> Hosts.drive(
                    biter,
                    brain(
                        ModernGoals.<EntityTestBiter>goalSelector()
                            .add(
                                1,
                                "melee",
                                p -> new AnimatedMeleeGoal<>(
                                    p,
                                    NAV,
                                    1.0D,
                                    EntityTestBiter.NONE,
                                    java.util.Arrays.asList("bite", "swipe"),
                                    7)),
                        ModernGoals.<EntityTestBiter>targetSelector()
                            .add(
                                1,
                                "nearest",
                                p -> new TargetGoals.NearestAttackable<>(
                                    p,
                                    NAV,
                                    EntityPlayer.class,
                                    1,
                                    false,
                                    x -> true)))))
            .waitUntil("three blows land", () -> biter.blows >= 3, 380)
            .then(() -> {
                t.check(biter.lastBlowTick == 7, "a blow landed on tick " + biter.lastBlowTick + ", not 7");
                t.check(player.wasHurt(), "the player wasn't hurt");
            })
            .succeed();
    }

    @GameTest(timeout = 2050, description = "a bird on AIFlyIdle takes off, flies about in the open, lands and walks")
    public static void flyIdleFliesAndLands(TestContext t) {
        EntityTestBird bird = t.spawn(EntityTestBird::new, 0, 0);
        t.player("Watcher", 0, 30)
            .gameMode(net.minecraft.world.WorldSettings.GameType.CREATIVE);
        double[] flown = new double[1];
        double[] highest = new double[1];
        int[] stuck = new int[1];
        double[] last = new double[3];
        t.always("tracking", () -> {
            if (bird.isFlying()) {
                flown[0] += Math.sqrt(bird.getDistanceSq(last[0], last[1], last[2]));
                highest[0] = Math.max(highest[0], bird.posY - t.y(0));
                if (bird.isCollidedHorizontally) {
                    stuck[0]++;
                }
            }
            last[0] = bird.posX;
            last[1] = bird.posY;
            last[2] = bird.posZ;
            return true;
        });
        t.sequence()
            .then(
                () -> Hosts.drive(
                    bird,
                    Behavior.builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityTestBird>targetSelector()
                                .build(),
                            ModernGoals.<EntityTestBird>goalSelector()
                                .add(3, "flyIdle", p -> new AIFlyIdle<>(p, NAV, 20, 200))
                                .build(),
                            ModernGoals.controls()))
                        .walk(WalkProfile.NATURAL)
                        .motor(SwitchMotor.flying(EntityTestBird::isFlying, SteerMotor.Profile.FLYER))
                        .build()))
            // Twice the slowest run seen, 970 ticks: its flights are random.
            .waitUntil("the bird has taken off and landed twice", () -> bird.landings >= 2, 2000)
            .then(() -> {
                t.check(flown[0] > 30, "the bird flew only " + Math.round(flown[0]) + " blocks");
                t.check(highest[0] < 16, "the bird climbed to " + Math.round(highest[0]) + " blocks");
                t.check(stuck[0] < 20, "the bird flew into walls for " + stuck[0] + " ticks");
            })
            .succeed();
    }

    @GameTest(timeout = 900, description = "egg layers on MateGoal and LayEggGoal mate into an egg and lay it on sand")
    public static void eggLayersLayOnSand(TestContext t) {
        t.fill(6, -1, -2, 9, -1, 2, Blocks.sand);
        EntityTestTurtle first = t.spawn(EntityTestTurtle::new, -3, 0);
        EntityTestTurtle second = t.spawn(EntityTestTurtle::new, -1, 1);
        TestPlayer farmer = t.player("Farmer", -6, 6);
        t.sequence()
            .then(() -> {
                for (EntityTestTurtle turtle : new EntityTestTurtle[] { first, second }) {
                    Hosts.drive(
                        turtle,
                        brain(
                            ModernGoals.<EntityTestTurtle>goalSelector()
                                .add(1, "mate", p -> new MateGoal<>(p, NAV, 1.0D))
                                .add(2, "layEgg", p -> new LayEggGoal<>(p, NAV, 1.0D))));
                    turtle.func_146082_f(farmer.entity());
                }
            })
            .waitUntil("a turtle carries an egg", () -> first.hasEgg() || second.hasEgg(), 200)
            .then(
                () -> t.check(
                    !t.world().loadedEntityList.stream()
                        .anyMatch(o -> o instanceof EntityTestTurtle && ((EntityTestTurtle) o).isChild()),
                    "mating made a baby"))
            .waitUntil("the egg is laid on the sand", () -> !first.hasEgg() && !second.hasEgg(), 680)
            .then(() -> {
                boolean found = false;
                for (int x = 6; x <= 9; x++) {
                    for (int z = -2; z <= 2; z++) {
                        found |= t.world()
                            .getBlock((int) Math.floor(t.x(x)), (int) t.y(0), (int) Math.floor(t.z(z))) == Blocks.cake;
                    }
                }
                t.check(found, "no egg on the sand");
            })
            .succeed();
    }

    /** A flying pet that flies straight at its owner, the way Alex's Mobs' flying pets follow. */
    private static final class FliesToOwner implements Follower {

        @Override
        public boolean shouldFollow() {
            return true;
        }

        @Override
        public boolean followEntity(net.minecraft.entity.passive.EntityTameable self, EntityLivingBase owner,
            double speed, industries.angelic.behavioral.compat.modern.Controls controls) {
            ((EntityTestBird) self).setFlying(true);
            controls.move()
                .setWantedPosition(owner.posX, owner.posY + 2.5, owner.posZ, speed);
            return true;
        }
    }

    @GameTest(
        timeout = 700,
        description = "a flying pet on FlyingAIFollowOwner flies after its owner and teleports to them from afar")
    public static void flyingFollowOwnerFlies(TestContext t) {
        EntityTestBird bird = t.spawn(EntityTestBird::new, 0, 0);
        TestPlayer owner = t.player("Owner", 2, 0);
        NavProfile air = NavProfile.of(industries.angelic.behavioral.core.nav.Free.flyer());
        int[] flying = new int[1];
        t.always("tracking", () -> {
            if (bird.isFlying()) {
                flying[0]++;
            }
            return true;
        });
        t.sequence()
            .then(() -> {
                bird.setTamed(true);
                bird.func_152115_b(
                    owner.entity()
                        .getUniqueID()
                        .toString());
                Hosts.drive(
                    bird,
                    Behavior.builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityTestBird>targetSelector()
                                .build(),
                            ModernGoals.<EntityTestBird>goalSelector()
                                .add(
                                    2,
                                    "follow",
                                    p -> new FlyingAIFollowOwner<>(
                                        p,
                                        air,
                                        1.0D,
                                        6.0F,
                                        2.0F,
                                        true,
                                        mob -> new FliesToOwner()))
                                .build(),
                            ModernGoals.controls()))
                        .walk(WalkProfile.NATURAL)
                        .motor(SwitchMotor.flying(EntityTestBird::isFlying, SteerMotor.Profile.FLYER))
                        .build());
                owner.walkTo(t.x(16), t.z(10));
            })
            .waitUntil("the owner is far off", () -> !owner.isWalking(), 200)
            .waitUntil("the bird catches up", () -> owner.distanceTo(bird) < 5, 200)
            .then(
                () -> owner.entity()
                    .setPositionAndUpdate(t.x(-20), t.y(0), t.z(-14)))
            .waitUntil("the bird teleports to the owner", () -> owner.distanceTo(bird) < 6, 100)
            .then(() -> t.check(flying[0] > 20, "the bird flew for only " + flying[0] + " ticks"))
            .succeed();
    }

    @GameTest(
        timeout = 300,
        description = "a body two cells wide, a spider on MeleeAttackGoal, finds whole paths to a player in a block's middle")
    public static void wideBodiesReachBlockCentres(TestContext t) {
        EntitySpider spider = t.spawn(EntitySpider::new, -8, 0);
        TestPlayer player = t.player("Target", 8, 0)
            .undying();
        boolean[] partial = new boolean[1];
        t.sequence()
            .then(() -> {
                Hosts.drive(
                    spider,
                    brain(
                        ModernGoals.<EntitySpider>goalSelector()
                            .add(1, "melee", p -> new MeleeAttackGoal<>(p, NAV, 1.0D, true))));
                spider.setAttackTarget(player.entity());
                t.always("watching its paths", () -> {
                    Navigator following = Navigator.following(
                        Hosts.brainOf(spider)
                            .agent());
                    if (following != null && following.path() != null
                        && !following.path()
                            .isComplete()) {
                        partial[0] = true;
                    }
                    return true;
                });
            })
            .waitUntil("the player is hit", player::wasHurt, 200)
            .then(() -> t.check(!partial[0], "the spider followed a partial path on open ground"))
            .succeed();
    }

    @GameTest(timeout = 200, description = "a strafe straight sideways moves the mob sideways, as modern's does")
    public static void sidewaysStrafesMove(TestContext t) {
        EntityPig pig = t.spawn(EntityPig::new, 0, 0);
        double[] start = new double[3];
        t.sequence()
            .then(() -> {
                start[0] = pig.posX;
                start[1] = pig.posZ;
                start[2] = pig.rotationYaw;
                Hosts.drive(
                    pig,
                    brain(
                        ModernGoals.<EntityPig>goalSelector()
                            .add(1, "strafe", p -> new ModernGoal<EntityPig>(p, NAV) {

                                @Override
                                public boolean canUse() {
                                    return true;
                                }

                                @Override
                                public void tick() {
                                    moveControl().strafe(0.0F, 0.5F);
                                }
                            })));
            })
            .waitTicks(60)
            .then(() -> {
                double moved = horizontal(pig, start[0], start[1]);
                t.check(moved > 1.5, String.format("the pig strafed only %.2f blocks", moved));
                // Facing south at yaw 0, its left is east: modern's positive xxa
                double yaw = Math.toRadians(start[2]);
                double left = (pig.posX - start[0]) * Math.cos(yaw) + (pig.posZ - start[1]) * Math.sin(yaw);
                t.check(left > 1.0, String.format("the pig went %.2f blocks to its left", left));
            })
            .succeed();
    }

    @GameTest(timeout = 420, description = "a mob on HopMotor.bounding gets to its tempter by hops, not by walking")
    public static void boundingHopsGetThere(TestContext t) {
        EntityPig pig = t.spawn(EntityPig::new, -3, 0);
        TestPlayer player = t.player("Farmer", 6, 0);
        int[] hops = new int[2];
        t.sequence()
            .then(() -> {
                Hosts.drive(
                    pig,
                    Behavior.builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityPig>goalSelector()
                                .add(
                                    4,
                                    "tempt",
                                    p -> new TemptGoal<>(p, NAV, 2.0D, TemptGoal.anyOf(Items.carrot), false))
                                .build(),
                            ModernGoals.controls()))
                        .walk(WalkProfile.NATURAL)
                        .motor(HopMotor.bounding(mob -> true, 15.0F, mob -> hops[0]++))
                        .build());
                player.entity().inventory.setInventorySlotContents(0, new ItemStack(Items.carrot));
                player.entity().inventory.currentItem = 0;
                t.always("counting ground ticks with input", () -> {
                    if (pig.onGround && pig.moveForward != 0f) {
                        hops[1]++;
                    }
                    return true;
                });
            })
            .waitUntil("the pig comes to the carrot", () -> player.distanceTo(pig) < 3, 360)
            .then(() -> {
                t.check(hops[0] >= 3, "the pig hopped only " + hops[0] + " times");
                // Only the takeoff ticks give input on the ground.
                t.check(hops[1] <= hops[0] + 2, "the pig walked " + hops[1] + " ground ticks for " + hops[0] + " hops");
            })
            .succeed();
    }

    @GameTest(timeout = 260, description = "ModernGoals.controls(still) holds a tempted mob still until it lets go")
    public static void stillControlsHoldTheMob(TestContext t) {
        EntityPig pig = t.spawn(EntityPig::new, -4, 0);
        TestPlayer player = t.player("Farmer", 4, 0);
        boolean[] held = { true };
        double[] start = new double[2];
        t.sequence()
            .then(() -> {
                Hosts.drive(
                    pig,
                    Behavior.builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityPig>goalSelector()
                                .add(
                                    4,
                                    "tempt",
                                    p -> new TemptGoal<>(p, NAV, 1.2D, TemptGoal.anyOf(Items.carrot), false))
                                .build(),
                            ModernGoals.controls(mob -> held[0])))
                        .walk(WalkProfile.NATURAL)
                        .build());
                player.entity().inventory.setInventorySlotContents(0, new ItemStack(Items.carrot));
                player.entity().inventory.currentItem = 0;
                start[0] = pig.posX;
                start[1] = pig.posZ;
            })
            .waitTicks(80)
            .then(() -> {
                t.check(horizontal(pig, start[0], start[1]) < 0.5, "the held pig moved toward the carrot");
                held[0] = false;
            })
            .waitUntil("the pig comes once let go", () -> player.distanceTo(pig) < 3, 120)
            .succeed();
    }

    @GameTest(timeout = 200, description = "ModernGoals.onlyWhen keeps a goal from starting while its condition fails")
    public static void onlyWhenGatesAGoal(TestContext t) {
        EntityPig gated = t.spawn(EntityPig::new, -3, 0);
        EntityPig free = t.spawn(EntityPig::new, 3, 0);
        TestPlayer player = t.player("Farmer", 0, 4);
        boolean[] open = new boolean[1];
        t.sequence()
            .then(() -> {
                Hosts.drive(
                    gated,
                    brain(
                        ModernGoals.<EntityPig>goalSelector()
                            .add(
                                4,
                                "tempt",
                                p -> ModernGoals.onlyWhen(
                                    mob -> open[0],
                                    new TemptGoal<>(p, NAV, 1.2D, TemptGoal.anyOf(Items.carrot), false)))));
                Hosts.drive(
                    free,
                    brain(
                        ModernGoals.<EntityPig>goalSelector()
                            .add(
                                4,
                                "tempt",
                                p -> new TemptGoal<>(p, NAV, 1.2D, TemptGoal.anyOf(Items.carrot), false))));
                player.entity().inventory.setInventorySlotContents(0, new ItemStack(Items.carrot));
                player.entity().inventory.currentItem = 0;
            })
            .waitUntil("the free pig comes to the carrot", () -> player.distanceTo(free) < 3, 120)
            .then(() -> {
                t.check(player.distanceTo(gated) > 4, "the gated pig came too");
                open[0] = true;
            })
            .waitUntil("the gated pig comes once the gate opens", () -> player.distanceTo(gated) < 3, 70)
            .succeed();
    }

    /**
     * The most a mob turned one way in any 40 ticks of a run in which it ended up less than 4 blocks from where it
     * started, in degrees: a full circle or more there means it ran around a spot instead of to it. A fast zigzag that
     * turns as much on its way somewhere isn't a loop.
     */
    static double maxLoop(List<Float> yaws, List<double[]> positions) {
        double worst = 0;
        for (int start = 0; start + 1 < yaws.size(); start++) {
            double sum = 0;
            for (int i = start + 1; i < Math.min(yaws.size(), start + 40); i++) {
                sum += net.minecraft.util.MathHelper.wrapAngleTo180_float(yaws.get(i) - yaws.get(i - 1));
                double[] a = positions.get(start);
                double[] b = positions.get(i);
                if (Math.hypot(b[0] - a[0], b[1] - a[1]) < 4.0) {
                    worst = Math.max(worst, Math.abs(sum));
                }
            }
        }
        return worst;
    }

    @GameTest(
        timeout = 400,
        description = "fast mobs on PanicGoal dash to random spots without running circles around them")
    public static void fastPanicDoesNotCircle(TestContext t) {
        fastPanic(t, false, 0.45D);
    }

    @GameTest(timeout = 400, description = "fast mobs panicking toward a wall turn along it instead of running circles")
    public static void fastPanicAtAWallDoesNotCircle(TestContext t) {
        fastPanic(t, true, 0.45D);
    }

    @GameTest(
        timeout = 400,
        description = "very fast mobs, at a roadrunner named meep's speed, panic without running circles either")
    public static void veryFastPanicDoesNotCircle(TestContext t) {
        fastPanic(t, false, 1.0D);
    }

    @GameTest(timeout = 400, description = "a dash along a wall keeps going instead of doubling back around the end")
    public static void panicAtWallEnd(TestContext t) {
        fastPanic(t, true, 0.45D, 12);
    }

    @GameTest(timeout = 400, description = "a very fast animal passing its panic destination keeps fleeing")
    public static void panicThroughDestination(TestContext t) {
        fastPanic(t, false, 1.0D, 38);
    }

    @GameTest(timeout = 120, description = "a burning pig continues into water even when it gets close to the bank")
    public static void panicReachesWater(TestContext t) {
        t.fill(3, -1, -2, 6, -1, 2, Blocks.water);
        EntityPig pig = t.spawn(EntityPig::new, 0, 0);
        t.player("Watcher", 0, 16);
        t.sequence()
            .then(() -> {
                Hosts.drive(
                    pig,
                    brain(
                        ModernGoals.<EntityPig>goalSelector()
                            .add(1, "panic", p -> new PanicGoal<>(p, NAV, 1.1D))));
                pig.setFire(10);
            })
            .waitUntil("it gets into the water", pig::isInWater, 90)
            .waitUntil("the fire goes out", () -> !pig.isBurning(), 10)
            .succeed();
    }

    static void fastPanic(TestContext t, boolean wall, double speed) {
        fastPanic(t, wall, speed, -1);
    }

    private static void fastPanic(TestContext t, boolean wall, double speed, int seed) {
        if (wall) {
            t.fill(-12, 0, 9, 12, 2, 9, Blocks.stone);
        }
        List<EntityPig> pigs = new ArrayList<>();
        List<List<Float>> yaws = new ArrayList<>();
        List<List<double[]>> positions = new ArrayList<>();
        List<List<String>> samples = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            pigs.add(t.spawn(EntityPig::new, -6 + 4 * i, 3));
            if (seed >= 0) pigs.get(i)
                .getRNG()
                .setSeed(seed * 4L + i);
            yaws.add(new ArrayList<>());
            positions.add(new ArrayList<>());
            samples.add(new ArrayList<>());
        }
        TestPlayer player = t.player("Bully", 0, 0);
        int[] targets = new int[1];
        t.always("tracking", () -> {
            for (int i = 0; i < pigs.size(); i++) {
                EntityPig pig = pigs.get(i);
                yaws.get(i)
                    .add(pig.rotationYaw);
                positions.get(i)
                    .add(new double[] { pig.posX, pig.posZ });
                industries.angelic.behavioral.entity.nav.Navigator nav = Hosts.isReplaced(
                    pig) ? industries.angelic.behavioral.entity.nav.Navigator.following(t.brain(pig)
                        .agent()) : null;
                industries.angelic.behavioral.core.nav.Path path = nav == null ? null : nav.path();
                samples.get(i)
                    .add(
                        String.format(
                            "t=%d %.1f %.1f yaw %.0f%s",
                            t.tick(),
                            pig.posX - t.x(0),
                            pig.posZ - t.z(0),
                            pig.rotationYaw,
                            path == null ? ""
                                : String.format(
                                    " path end %.1f %.1f",
                                    path.centerX(path.length() - 1) - t.x(0),
                                    path.centerZ(path.length() - 1) - t.z(0))));
            }
            return true;
        });
        t.sequence()
            .then(() -> {
                for (EntityPig pig : pigs) {
                    // A roadrunner's speed.
                    pig.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.movementSpeed)
                        .setBaseValue(speed);
                    Hosts.drive(
                        pig,
                        brain(
                            ModernGoals.<EntityPig>goalSelector()
                                .add(1, "panic", p -> new PanicGoal<EntityPig>(p, NAV, 1.1D) {

                                    @Override
                                    public void start() {
                                        super.start();
                                        targets[0]++;
                                    }
                                })));
                }
            })
            .waitTicks(5)
            .then(() -> {
                for (EntityPig pig : pigs) {
                    player.attack(pig);
                }
            })
            .waitTicks(120)
            .then(() -> {
                for (int i = 0; i < pigs.size(); i++) {
                    double winding = maxLoop(yaws.get(i), positions.get(i));
                    if (winding >= 360) {
                        // Its path, for whoever finds out why.
                        for (String sample : samples.get(i)) {
                            industries.angelic.behavioral.Behavioral.LOG.info("[gametest] circling pig {}", sample);
                        }
                    }
                    t.check(
                        winding < 360,
                        String.format(
                            "a pig turned %.0f degrees one way in 2 seconds without getting anywhere",
                            winding));
                }
                // Each dash is a few blocks, so a panic of 5 seconds takes several of them.
                t.check(targets[0] >= 4 * 4, "only " + targets[0] + " dashes for 4 pigs");
            })
            .succeed();
    }

    @GameTest(timeout = 50, description = "RandomPos spreads its spots evenly over the square it searches")
    public static void randomPosIsEven(TestContext t) {
        EntityPig pig = t.spawn(EntityPig::new, 0, 0);
        t.player("Watcher", 0, 16);
        t.sequence()
            .waitTicks(5)
            .then(() -> {
                int[] xs = new int[11];
                int[] zs = new int[11];
                int draws = 2200;
                for (int i = 0; i < draws; i++) {
                    net.minecraft.util.Vec3 v = industries.angelic.behavioral.compat.modern.RandomPos
                        .find(pig, NAV, 5, 4, industries.angelic.behavioral.compat.modern.RandomPos.Where.ANY);
                    t.check(v != null, "no spot on open ground");
                    xs[(int) Math.floor(v.xCoord - pig.posX + 0.5) + 5]++;
                    zs[(int) Math.floor(v.zCoord - pig.posZ + 0.5) + 5]++;
                }
                // 200 a column; a chi-squared test at the 0.001 level with 10 degrees of freedom allows 29.6.
                for (int[] counts : new int[][] { xs, zs }) {
                    double chi = 0;
                    for (int c : counts) {
                        chi += (c - 200.0) * (c - 200.0) / 200.0;
                    }
                    t.check(chi < 29.6, "uneven spots " + java.util.Arrays.toString(counts));
                }
            })
            .succeed();
    }

    @GameTest(timeout = 700, description = "walkers strolling beside a pond keep out of the water, as modern mobs do")
    public static void walkersKeepOutOfPonds(TestContext t) {
        t.fill(-3, -2, -3, 3, -1, 3, Blocks.water);
        t.player("Watcher", 0, 16)
            .gameMode(net.minecraft.world.WorldSettings.GameType.CREATIVE);
        List<EntityPig> pigs = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            double angle = Math.PI * i / 2;
            pigs.add(t.spawn(EntityPig::new, Math.cos(angle) * 5.5, Math.sin(angle) * 5.5));
        }
        int[] wet = new int[1];
        t.always("counting", () -> {
            for (EntityPig pig : pigs) {
                if (pig.isInWater()) {
                    wet[0]++;
                }
            }
            return true;
        });
        t.sequence()
            .then(() -> {
                for (EntityPig pig : pigs) {
                    Hosts.drive(
                        pig,
                        brain(
                            ModernGoals.<EntityPig>goalSelector()
                                .add(5, "stroll", p -> new RandomStrollGoal<>(p, NAV, 1.0D, 10))));
                }
            })
            .waitTicks(600)
            .then(() -> t.check(wet[0] == 0, "pigs were in the pond for " + wet[0] + " ticks"))
            .succeed();
    }
}
