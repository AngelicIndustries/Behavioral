package industries.angelic.behavioral.vanilla;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.entity.act.Teleport;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityCreature;

/** The creeper and the old-AI monsters, and the teleport helper. */
public final class MonsterGameTests {

    private MonsterGameTests() {}

    @GameTest(timeout = 300, description = "a replaced creeper sneaks up on a player and blows up")
    public static void creeperBlowsUp(TestContext t) {
        t.replace(VanillaReplacements.CREEPER);
        EntityCreeper creeper = t.spawn(EntityCreeper::new, -6, 0);
        TestPlayer player = t.player("Victim", 6, 0)
            .undying();
        t.sequence()
            .then(() -> t.check(Hosts.isReplaced(creeper), "the creeper isn't replaced"))
            .waitUntil("the creeper swells", () -> creeper.getCreeperState() > 0, 200)
            .waitUntil("it explodes and hurts the player", () -> creeper.isDead && player.wasHurt(), 80)
            .succeed();
    }

    @GameTest(timeout = 300, description = "hitting one replaced zombie pigman turns the others on the player too")
    public static void pigmenRally(TestContext t) {
        t.replace(VanillaReplacements.PIG_ZOMBIE);
        List<EntityPigZombie> pigmen = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            pigmen.add(t.spawn(EntityPigZombie::new, -4, -3 + 3 * i));
        }
        TestPlayer player = t.player("Hothead", -2, -3)
            .undying();
        t.sequence()
            .waitTicks(10)
            .then(() -> t.check(!player.wasHurt(), "pigmen attacked unprovoked"))
            .then(() -> player.attack(pigmen.get(0)))
            .waitUntil(
                "every pigman is angry at the player",
                () -> pigmen.stream()
                    .allMatch(p -> ((AccessorEntityCreature) p).behavioral$getEntityToAttack() == player.entity()),
                40)
            .waitUntil("they hit back", player::wasHurt, 200)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a replaced blaze shoots a player")
    public static void blazeShoots(TestContext t) {
        t.replace(VanillaReplacements.BLAZE);
        // Well inside the 16 blocks a blaze notices players from.
        EntityBlaze blaze = t.spawn(EntityBlaze::new, -5, 0);
        TestPlayer player = t.player("Target", 5, 0)
            .undying();
        t.sequence()
            .then(() -> t.check(Hosts.isReplaced(blaze), "the blaze isn't replaced"))
            .waitUntil("the player is hit", player::wasHurt, 380)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a replaced cave spider hunts in the dark and bites")
    public static void caveSpiderBites(TestContext t) {
        t.replace(VanillaReplacements.CAVE_SPIDER);
        int[] lanes = t.lanes(1, 10);
        t.fill(-11, 3, -3, 11, 3, 3, Blocks.stonebrick);
        EntityCaveSpider spider = t.spawn(EntityCaveSpider::new, -7, lanes[0]);
        TestPlayer player = t.player("Victim", 7, lanes[0])
            .undying();
        t.sequence()
            .then(() -> t.check(Hosts.isReplaced(spider), "the cave spider isn't replaced"))
            .waitUntil("the player is bitten", player::wasHurt, 380)
            .succeed();
    }

    @GameTest(
        timeout = 400,
        description = "a replaced enderman goes for a player who stares at it, turning only by its brain")
    public static void endermanAnswersAStare(TestContext t) {
        t.replace(VanillaReplacements.ENDERMAN);
        EntityEnderman enderman = t.spawn(EntityEnderman::new, -8, 0);
        TestPlayer player = t.player("Starer", 8, 0)
            .undying();
        t.always("the player stares", () -> {
            player.lookAt(enderman);
            return true;
        });
        t.always(
            "no foreign writes",
            () -> t.brain(enderman)
                .foreignWrites() == 0);
        t.sequence()
            .waitUntil(
                "the enderman is angry",
                () -> ((AccessorEntityCreature) enderman).behavioral$getEntityToAttack() == player.entity(),
                200)
            .waitTicks(100)
            .succeed();
    }

    @GameTest(timeout = 500, description = "replaced slimes hop and hit as well as vanilla ones")
    public static void slimesHitLikeVanilla(TestContext t) {
        t.replace(VanillaReplacements.SLIME);
        LegacyGameTests.laneDuel(t, LegacyGameTests::slime, -6, 6, 400, 20, 0.25);
    }

    @GameTest(timeout = 40, description = "teleports only land on open, dry ground")
    public static void teleportsLandOnOpenGround(TestContext t) {
        EntityZombie zombie = t.spawn(EntityZombie::new, 0, 0);
        t.fill(2, 0, -6, 6, 3, 6, Blocks.stonebrick);
        t.fill(-6, 0, -6, -2, 0, 6, Blocks.water);
        t.sequence()
            .then(() -> {
                int landed = 0;
                for (int i = 0; i < 40; i++) {
                    if (Teleport.randomly(zombie, 8, 3, 8, null)) {
                        landed++;
                        t.check(
                            zombie.worldObj.getCollidingBoundingBoxes(zombie, zombie.boundingBox)
                                .isEmpty(),
                            "landed inside blocks");
                        t.check(!zombie.worldObj.isAnyLiquid(zombie.boundingBox), "landed in water");
                        int below = MathHelper.floor_double(zombie.boundingBox.minY) - 1;
                        t.check(
                            zombie.worldObj
                                .getBlock(
                                    MathHelper.floor_double(zombie.posX),
                                    below,
                                    MathHelper.floor_double(zombie.posZ))
                                .getMaterial()
                                .blocksMovement(),
                            "landed in the air");
                    }
                }
                t.check(landed > 20, "only " + landed + " of 40 teleports landed");
            })
            .succeed();
    }
}
