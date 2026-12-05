package industries.angelic.behavioral.vanilla;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.Parity;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityTameable;

/** The skeleton, witch, cow, chicken, pig and wolf ports: ranged combat, farm animals, mounts and pets. */
public final class PetAndFarmGameTests {

    private PetAndFarmGameTests() {}

    @GameTest(timeout = 500, description = "replaced skeletons shoot as well as vanilla ones")
    public static void skeletonsShootLikeVanilla(TestContext t) {
        t.replace(VanillaReplacements.SKELETON);
        LegacyGameTests.laneDuel(t, LegacyGameTests::archer, -6, 6, 400, 20, 0.25);
    }

    @GameTest(timeout = 500, description = "replaced witches throw potions as well as vanilla ones")
    public static void witchesThrowLikeVanilla(TestContext t) {
        t.replace(VanillaReplacements.WITCH);
        LegacyGameTests.laneDuel(t, EntityWitch::new, -6, 6, 400, 20, 0.25);
    }

    @GameTest(timeout = 1300, description = "replaced chickens wander about as far as vanilla ones")
    public static void chickensWanderLikeVanilla(TestContext t) {
        t.replace(VanillaReplacements.CHICKEN);
        LegacyGameTests.chickensWander(t, chicken -> {});
    }

    @GameTest(
        timeout = 300,
        description = "a replaced pig ridden with a carrot on a stick goes as fast as a vanilla one, and boosts")
    public static void pigsSteerLikeVanilla(TestContext t) {
        t.replace(VanillaReplacements.PIG);
        int[] lanes = t.lanes(8, 18);
        List<EntityPig> pigs = new ArrayList<>();
        List<TestPlayer> riders = new ArrayList<>();
        double[] start = new double[lanes.length];
        double[] cruised = new double[lanes.length];
        for (int i = 0; i < lanes.length; i++) {
            EntityPig pig = i % 2 == 0 ? t.spawnVanilla(EntityPig::new, -16, lanes[i])
                : t.spawn(EntityPig::new, -16, lanes[i]);
            pig.setSaddled(true);
            pig.rotationYaw = pig.rotationYawHead = pig.renderYawOffset = -90f;
            if (i % 2 == 0) {
                // A vanilla pig rides at the move speed it last walked at; this is what a wander leaves.
                pig.setAIMoveSpeed(0.25F);
            }
            TestPlayer rider = t.player("Rider" + i, -16, lanes[i]);
            rider.entity()
                .setCurrentItemOrArmor(0, new ItemStack(Items.carrot_on_a_stick));
            rider.ride(pig)
                .steer(0f, -90f);
            pigs.add(pig);
            riders.add(rider);
        }
        t.always("no foreign writes", () -> {
            for (int i = 1; i < pigs.size(); i += 2) {
                if (t.brain(pigs.get(i))
                    .foreignWrites() > 0) {
                    return false;
                }
            }
            return true;
        });
        Parity cruise = t.parity("blocks ridden in the first 80 ticks");
        Parity boosted = t.parity("blocks ridden in the 60 ticks after a boost");
        t.sequence()
            .then(() -> {
                for (int i = 0; i < pigs.size(); i++) {
                    start[i] = pigs.get(i).posX;
                }
            })
            .waitTicks(80)
            .then(() -> {
                for (int i = 0; i < pigs.size(); i++) {
                    EntityPig pig = pigs.get(i);
                    cruised[i] = pig.posX - start[i];
                    if (i % 2 == 0) {
                        cruise.vanilla(cruised[i]);
                    } else {
                        cruise.port(cruised[i]);
                    }
                    TestPlayer rider = riders.get(i);
                    ItemStack rod = rider.entity()
                        .getHeldItem();
                    // Riding at speed sometimes wears the rod by a point; a boost costs seven.
                    int worn = rod.getItemDamage();
                    Items.carrot_on_a_stick.onItemRightClick(rod, t.world(), rider.entity());
                    t.check(rod.getItemDamage() == worn + 7, "pig " + i + " didn't take the boost");
                    start[i] = pig.posX;
                }
                cruise.check(1.0, 0.2);
            })
            .waitTicks(60)
            .then(() -> {
                for (int i = 0; i < pigs.size(); i++) {
                    double distance = pigs.get(i).posX - start[i];
                    if (i % 2 == 0) {
                        boosted.vanilla(distance);
                    } else {
                        boosted.port(distance);
                        t.check(distance > cruised[i] * 60 / 80, "pig " + i + " didn't speed up: " + distance);
                    }
                }
                // The boost lasts a random 7 to 49 seconds and peaks in its middle, so the spread is wide.
                boosted.report();
            })
            .succeed();
    }

    @GameTest(timeout = 400, description = "replaced cows follow a player holding wheat as closely as vanilla ones")
    public static void cowsFollowWheatLikeVanilla(TestContext t) {
        t.replace(VanillaReplacements.COW);
        int[] lanes = t.lanes(6, 14);
        List<EntityCow> cows = new ArrayList<>();
        List<TestPlayer> players = new ArrayList<>();
        for (int i = 0; i < lanes.length; i++) {
            // Within the 10 blocks a cow notices wheat from.
            cows.add(i % 2 == 0 ? t.spawnVanilla(EntityCow::new, -4, lanes[i]) : t.spawn(EntityCow::new, -4, lanes[i]));
            TestPlayer player = t.player("Farmer" + i, 3, lanes[i]);
            player.entity().inventory.setInventorySlotContents(0, new ItemStack(Items.wheat));
            player.entity().inventory.currentItem = 0;
            players.add(player);
        }
        double[] distance = new double[lanes.length];
        t.always("measuring", () -> {
            if (t.tick() > 100) {
                for (int i = 0; i < lanes.length; i++) {
                    distance[i] += cows.get(i)
                        .getDistanceToEntity(
                            players.get(i)
                                .entity());
                }
            }
            return true;
        });
        Parity closeness = t.parity("mean distance to the farmer after 5 s");
        t.sequence()
            .waitTicks(300)
            .then(() -> {
                for (int i = 0; i < lanes.length; i++) {
                    double mean = distance[i] / 200;
                    if (i % 2 == 0) {
                        closeness.vanilla(mean);
                    } else {
                        closeness.port(mean);
                    }
                }
                closeness.check(1.0, 0.25);
                for (int i = 1; i < lanes.length; i += 2) {
                    t.check(distance[i] / 200 < 5, "a replaced cow didn't follow the wheat");
                }
            })
            .succeed();
    }

    @GameTest(timeout = 300, description = "two replaced cows in love have a calf")
    public static void cowsBreed(TestContext t) {
        t.replace(VanillaReplacements.COW);
        EntityCow first = t.spawn(EntityCow::new, -2, 0);
        EntityCow second = t.spawn(EntityCow::new, 2, 0);
        TestPlayer farmer = t.player("Farmer", 0, 6);
        t.sequence()
            .then(() -> {
                first.func_146082_f(farmer.entity());
                second.func_146082_f(farmer.entity());
            })
            .waitUntil(
                "a calf is born",
                () -> t.world().loadedEntityList.stream()
                    .anyMatch(o -> o instanceof EntityCow && ((EntityAnimal) o).isChild()),
                280)
            .succeed();
    }

    @GameTest(timeout = 800, description = "a replaced tamed wolf follows its owner, and sits and stays when told")
    public static void tamedWolfFollowsAndSits(TestContext t) {
        t.replace(VanillaReplacements.WOLF);
        EntityWolf wolf = t.spawn(EntityWolf::new, 0, 0);
        TestPlayer owner = t.player("Owner", 2, 0);
        t.sequence()
            .then(() -> {
                wolf.setTamed(true);
                wolf.func_152115_b(
                    owner.entity()
                        .getUniqueID()
                        .toString());
                owner.walkTo(t.x(18), t.z(12));
            })
            .waitUntil("the owner is far off", () -> !owner.isWalking(), 200)
            .waitUntil("the wolf catches up", () -> owner.distanceTo(wolf) < 6, 200)
            .then(
                () -> ((AccessorEntityTameable) wolf).behavioral$getSitGoal()
                    .setSitting(true))
            .waitUntil("the wolf sits", wolf::isSitting, 40)
            .then(() -> owner.walkTo(t.x(2), t.z(-12)))
            .waitUntil("the owner is far off again", () -> !owner.isWalking(), 300)
            .then(() -> t.check(wolf.isSitting() && owner.distanceTo(wolf) > 15, "the wolf didn't stay"))
            .succeed();
    }

    @GameTest(
        timeout = 500,
        description = "a replaced cow on a lead walks after its holder, stands two blocks off, is yanked back from eight and breaks loose past ten")
    public static void leashedCowsFollowTheirHolder(TestContext t) {
        t.replace(VanillaReplacements.COW);
        TestPlayer holder = t.player("Holder", 0, 0);
        EntityCow cow = t.spawn(EntityCow::new, 3, 0);
        int[] stood = new int[1];
        t.always(
            "its brain runs",
            () -> !t.brain(cow)
                .hasFailed());
        t.sequence()
            .then(() -> cow.setLeashedToEntity(holder.entity(), true))
            .then(() -> holder.walkTo(t.x(-10), t.z(0)))
            .waitUntil("the holder walks off", () -> !holder.isWalking(), 150)
            .waitUntil("the cow follows", () -> cow.getDistanceToEntity(holder.entity()) < 3, 150)
            .waitTicks(10)
            .waitUntil("it stands off, close but not on its holder, for two seconds", () -> {
                double distance = cow.getDistanceToEntity(holder.entity());
                t.check(distance > 1.2 && distance < 3.5, "it stood " + distance + " from its holder");
                return ++stood[0] >= 40;
            }, 45)
            .then(
                () -> holder.entity()
                    .setPositionAndUpdate(cow.posX, t.y(0), cow.posZ + 8))
            .waitUntil("it is pulled back to its holder", () -> cow.getDistanceToEntity(holder.entity()) < 3, 150)
            .then(
                () -> holder.entity()
                    .setPositionAndUpdate(cow.posX, t.y(0), cow.posZ + 20))
            .waitUntil("the lead breaks", () -> !cow.getLeashed(), 10)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a replaced cow tied to a fence walks to it and waits there")
    public static void leashedCowsWalkToTheirFence(TestContext t) {
        t.replace(VanillaReplacements.COW);
        t.player("Watcher", 0, -12);
        t.setBlock(0, 0, 0, net.minecraft.init.Blocks.fence);
        EntityCow cow = t.spawn(EntityCow::new, 5, 0);
        net.minecraft.entity.EntityLeashKnot[] knot = new net.minecraft.entity.EntityLeashKnot[1];
        t.sequence()
            .then(() -> {
                knot[0] = net.minecraft.entity.EntityLeashKnot
                    .func_110129_a(t.world(), (int) Math.floor(t.x(0)), (int) t.y(0), (int) Math.floor(t.z(0)));
                cow.setLeashedToEntity(knot[0], true);
            })
            .waitUntil("it walks to the fence", () -> cow.getDistanceToEntity(knot[0]) < 3, 200)
            .waitTicks(40)
            .then(
                () -> t.check(
                    cow.getLeashed() && cow.getDistanceToEntity(knot[0]) < 3.5,
                    "it wandered " + cow.getDistanceToEntity(knot[0]) + " off"))
            .succeed();
    }
}
