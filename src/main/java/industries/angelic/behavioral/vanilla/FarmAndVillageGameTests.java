package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntitySnowman;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.host.LegacyAi;

/** The sheep, ocelot, horse and golem ports, and the bridged villager. */
public final class FarmAndVillageGameTests {

    private FarmAndVillageGameTests() {}

    @GameTest(timeout = 900, description = "a sheared lamb eats grass and grows its wool back")
    public static void lambsEatGrass(TestContext t) {
        t.replace(VanillaReplacements.SHEEP);
        EntitySheep lamb = t.spawn(EntitySheep::new, 0, 0);
        t.player("Shepherd", 0, 10)
            .gameMode(WorldSettings.GameType.CREATIVE);
        t.sequence()
            .then(() -> {
                lamb.setGrowingAge(-24000);
                lamb.setSheared(true);
                t.check(Hosts.isReplaced(lamb), "the lamb isn't replaced");
            })
            .waitUntil("the lamb has wool again", () -> !lamb.getSheared(), 880)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a vanilla goal another mod removes stays off in the port")
    public static void removedGoalsStayOff(TestContext t) {
        t.replace(VanillaReplacements.SHEEP);
        EntitySheep lamb = t.spawn(EntitySheep::new, 0, 0);
        lamb.setGrowingAge(-24000);
        lamb.setSheared(true);
        // What a mod does to put its own grass eating in vanilla's place.
        for (Object o : new java.util.ArrayList<>(lamb.tasks.taskEntries)) {
            net.minecraft.entity.ai.EntityAIBase action = ((net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry) o).action;
            if (action instanceof net.minecraft.entity.ai.EntityAIEatGrass) {
                lamb.tasks.removeTask(action);
            }
        }
        t.player("Shepherd", 0, 10)
            .gameMode(WorldSettings.GameType.CREATIVE);
        t.always("the lamb never eats grass", () -> {
            if (!Hosts.isReplaced(lamb)) {
                return true;
            }
            for (String leaf : t.brain(lamb)
                .agent()
                .runningLeaves()) {
                if (leaf.contains("eatGrass")) {
                    return false;
                }
            }
            return true;
        });
        // A sheared lamb eats about every few seconds; this is long enough to be sure it doesn't.
        t.sequence()
            .waitTicks(360)
            .then(() -> t.check(lamb.getSheared(), "the lamb grew its wool back, so it ate"))
            .succeed();
    }

    @GameTest(timeout = 200, description = "a wild ocelot keeps away from a player")
    public static void wildOcelotsAvoidPlayers(TestContext t) {
        t.replace(VanillaReplacements.OCELOT);
        EntityOcelot ocelot = t.spawn(EntityOcelot::new, 0, 0);
        TestPlayer player = t.player("Clumsy", 4, 0);
        t.sequence()
            .waitUntil("the ocelot is farther than 8 blocks", () -> player.distanceTo(ocelot) > 8, 180)
            .succeed();
    }

    @GameTest(timeout = 300, description = "an iron golem fights a zombie")
    public static void ironGolemsFightMonsters(TestContext t) {
        t.replace(VanillaReplacements.IRON_GOLEM);
        EntityIronGolem golem = t.spawn(EntityIronGolem::new, -4, 0);
        EntityZombie zombie = t.spawnVanilla(EntityZombie::new, 4, 0);
        t.sequence()
            .then(() -> t.check(Hosts.isReplaced(golem), "the golem isn't replaced"))
            // The zombie burns in the sun anyway, so check that the golem is what hit it.
            .waitUntil("the golem hits the zombie", () -> zombie.getAITarget() == golem, 280)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a snow golem pelts a zombie")
    public static void snowGolemsPeltMonsters(TestContext t) {
        t.replace(VanillaReplacements.SNOW_GOLEM);
        EntitySnowman golem = t.spawn(EntitySnowman::new, -5, 0);
        EntityZombie zombie = t.spawnVanilla(EntityZombie::new, 5, 0);
        t.sequence()
            .then(() -> t.check(Hosts.isReplaced(golem), "the snow golem isn't replaced"))
            .waitUntil("the zombie is hit", () -> zombie.getAITarget() == golem, 280)
            .succeed();
    }

    @GameTest(timeout = 600, description = "an untamed horse bucks its rider off or accepts them")
    public static void untamedHorsesBuck(TestContext t) {
        t.replace(VanillaReplacements.HORSE);
        EntityHorse horse = t.spawn(EntityHorse::new, 0, 0);
        TestPlayer rider = t.player("Rider", 1, 0);
        t.sequence()
            .then(() -> rider.ride(horse))
            .waitTicks(2)
            .then(() -> t.check(horse.riddenByEntity == rider.entity(), "couldn't mount"))
            .waitUntil("the horse decides", () -> horse.riddenByEntity == null || horse.isTame(), 580)
            .succeed();
    }

    @GameTest(timeout = 200, description = "a bridged villager runs its own goals inside a brain")
    public static void villagersRunTheirOwnGoals(TestContext t) {
        EntityVillager villager = t.spawn(EntityVillager::new, 0, 0);
        Hosts.drive(villager, LegacyAi.<EntityVillager>behavior());
        // Within the 3 blocks a villager always turns to look at a player from.
        t.player("Visitor", 2, 0);
        t.always(
            "no foreign writes",
            () -> !Hosts.isReplaced(villager) || t.brain(villager)
                .foreignWrites() == 0);
        t.sequence()
            .waitUntil(
                "a goal runs",
                () -> !LegacyAi.running(villager)
                    .isEmpty(),
                180)
            .succeed();
    }
}
