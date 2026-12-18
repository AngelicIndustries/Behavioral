package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemDoor;
import net.minecraft.item.ItemStack;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.GoalSelector.Flags;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.vanilla.ai.Doors;
import industries.angelic.behavioral.vanilla.ai.MoverGoal;
import industries.angelic.behavioral.vanilla.ai.VanillaAi;

/** The villager port, and doors on paths: villagers opening them, zombies breaking them. */
public final class VillageGameTests {

    private VillageGameTests() {}

    /** A wall across the arena at x = 0, with a closed wooden door at z = 0. */
    private static void doorInAWall(TestContext t) {
        t.fill(0, 0, -8, 0, 2, 8, Blocks.stonebrick);
        t.setBlock(0, 0, 0, Blocks.air);
        t.setBlock(0, 1, 0, Blocks.air);
        ItemDoor.placeDoorBlock(
            t.world(),
            (int) Math.floor(t.x(0)),
            (int) t.y(0),
            (int) Math.floor(t.z(0)),
            0,
            Blocks.wooden_door);
    }

    private static boolean doorIsOpen(TestContext t) {
        int x = (int) Math.floor(t.x(0));
        int y = (int) t.y(0);
        int z = (int) Math.floor(t.z(0));
        return t.world()
            .getBlock(x, y, z) == Blocks.wooden_door
            && ((net.minecraft.block.BlockDoor) Blocks.wooden_door).func_150015_f(t.world(), x, y, z);
    }

    private static EntityZombie helmetedZombie(World world) {
        EntityZombie zombie = new EntityZombie(world);
        zombie.setCurrentItemOrArmor(4, new ItemStack(Items.diamond_helmet));
        return zombie;
    }

    @GameTest(timeout = 300, description = "a replaced villager runs from a zombie")
    public static void villagersFleeZombies(TestContext t) {
        // Fleeing picks a spot 16 blocks off, so this needs open ground rather than lanes; the avoid goal itself has
        // a parity test on the ocelot.
        t.replace(VanillaReplacements.VILLAGER);
        // Hosts.setNoAI only pauses mobs with an active Behavioral replacement.
        t.replace(VanillaReplacements.ZOMBIE);
        EntityZombie zombie = t.spawn(VillageGameTests::helmetedZombie, -4, 0);
        Hosts.setNoAI(zombie, true);
        EntityVillager villager = t.spawn(EntityVillager::new, 0, 0);
        t.sequence()
            .then(() -> t.check(Hosts.isReplaced(villager), "the villager isn't replaced"))
            .waitUntil("the villager is 8 blocks from the zombie", () -> villager.getDistanceToEntity(zombie) > 8, 280)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a villager opens a door on its path, walks through and shuts it")
    public static void villagersOpenDoorsOnTheirWay(TestContext t) {
        doorInAWall(t);
        EntityVillager villager = t.spawn(EntityVillager::new, -5, 0);
        t.player("Watcher", 0, 20)
            .gameMode(WorldSettings.GameType.CREATIVE);
        // The villager's door goal, and a goal that walks it to the far side of the wall.
        Hosts.drive(
            villager,
            Behavior.builder(
                VanillaAi.<EntityVillager>tasks()
                    .add(4, 0, "openDoor", p -> new Doors.Open<>(p, true))
                    .add(5, Flags.MOVE, "cross", p -> new MoverGoal<EntityVillager>(p, VillagerBehavior.NAV) {

                        @Override
                        public boolean canStart(Agent<EntityVillager> agent) {
                            return agent.host().posX < t.x(5)
                                && mover.tryMoveTo(agent, path(), t.x(5), t.y(0), t.z(0), 0.6D);
                        }

                        @Override
                        public boolean canContinue(Agent<EntityVillager> agent) {
                            return !mover.noPath();
                        }

                        @Override
                        protected void update(Agent<EntityVillager> agent) {
                            walk(agent);
                        }
                    }))
                .walk(industries.angelic.behavioral.core.motion.WalkProfile.VANILLA)
                .build());
        boolean[] opened = { false };
        t.always("watching the door", () -> {
            opened[0] |= doorIsOpen(t);
            return true;
        });
        t.sequence()
            .then(() -> t.check(!doorIsOpen(t), "the door starts open"))
            .waitUntil("the villager is through the door", () -> villager.posX > t.x(2), 250)
            .then(() -> t.check(opened[0], "the door never opened"))
            .waitUntil("the door is shut again", () -> !doorIsOpen(t), 40)
            .succeed();
    }

    @GameTest(
        timeout = 600,
        description = "on hard, a replaced zombie that can break doors breaks one to reach a villager")
    public static void zombiesBreakDoorsOnHard(TestContext t) {
        t.replace(VanillaReplacements.ZOMBIE);
        EnumDifficulty difficulty = t.world().difficultySetting;
        String griefing = t.world()
            .getGameRules()
            .getGameRuleStringValue("mobGriefing");
        t.world().difficultySetting = EnumDifficulty.HARD;
        t.world()
            .getGameRules()
            .setOrCreateGameRule("mobGriefing", "true");
        t.onEnd(() -> {
            t.world().difficultySetting = difficulty;
            t.world()
                .getGameRules()
                .setOrCreateGameRule("mobGriefing", griefing);
        });
        doorInAWall(t);
        EntityZombie zombie = t.spawn(VillageGameTests::helmetedZombie, -6, 0);
        zombie.func_146070_a(true);
        // Zombies go for villagers without needing to see them, which is how doors get broken in villages.
        t.replace(VanillaReplacements.VILLAGER);
        EntityVillager villager = t.spawn(EntityVillager::new, 4, 0);
        Hosts.setNoAI(villager, true);
        t.always("the villager stays behind the door", () -> villager.getDistanceSq(t.x(4), t.y(0), t.z(0)) < .25);
        int x = (int) Math.floor(t.x(0));
        int y = (int) t.y(0);
        int z = (int) Math.floor(t.z(0));
        t.sequence()
            .then(() -> t.check(Hosts.isReplaced(zombie), "the zombie isn't replaced"))
            .waitUntil(
                "the door is broken",
                () -> t.world()
                    .getBlock(x, y, z) != Blocks.wooden_door,
                560)
            .succeed();
    }

    @GameTest(timeout = 200, description = "a replaced villager stands still and looks at a player trading with it")
    public static void villagersStandStillToTrade(TestContext t) {
        t.replace(VanillaReplacements.VILLAGER);
        EntityVillager villager = t.spawn(EntityVillager::new, 0, 0);
        TestPlayer customer = t.player("Customer", 3, 0);
        double[] start = new double[2];
        double[] drift = { 0 };
        int[] looking = { 0, 0 };
        t.always("tracking", () -> {
            if (villager.getCustomer() != null) {
                drift[0] = Math.max(drift[0], Math.hypot(villager.posX - start[0], villager.posZ - start[1]));
                double toward = Math.toDegrees(
                    Math.atan2(customer.entity().posZ - villager.posZ, customer.entity().posX - villager.posX)) - 90;
                float off = net.minecraft.util.MathHelper
                    .wrapAngleTo180_float((float) (villager.rotationYawHead - toward));
                looking[1]++;
                if (Math.abs(off) < 20) {
                    looking[0]++;
                }
            }
            return true;
        });
        t.sequence()
            .waitTicks(20)
            .then(() -> {
                start[0] = villager.posX;
                start[1] = villager.posZ;
                villager.setCustomer(customer.entity());
            })
            .waitTicks(120)
            .then(() -> {
                t.check(drift[0] < 0.3, "the villager walked off while trading: " + drift[0]);
                // Vanilla's look goal stops when its look time runs out and starts again a moment later.
                t.check(
                    looking[0] > looking[1] * 0.7,
                    "the villager looked at its customer for only " + looking[0] + " of " + looking[1] + " ticks");
                villager.setCustomer(null);
            })
            .succeed();
    }
}
