package industries.angelic.behavioral.vanilla;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.Parity;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityTameable;

/** The skeleton, cow and wolf ports: ranged combat, farm animals and pets. */
public final class PetAndFarmGameTests {

    private PetAndFarmGameTests() {}

    @GameTest(timeout = 500, description = "replaced skeletons shoot as well as vanilla ones")
    public static void skeletonsShootLikeVanilla(TestContext t) {
        t.replace(VanillaReplacements.SKELETON);
        LegacyGameTests.laneDuel(t, LegacyGameTests::archer, -6, 6, 400, 20, 0.25);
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
}
