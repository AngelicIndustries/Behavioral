package industries.angelic.behavioral.testmob;

import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.DamageFilters;
import industries.angelic.behavioral.entity.act.BlockEdits;
import industries.angelic.behavioral.entity.act.Forage;
import industries.angelic.behavioral.entity.act.Idle;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;

/** Items, blocks and blows: foraging, block breaking and damage filters. */
public final class InteractionGameTests {

    private InteractionGameTests() {}

    @GameTest(timeout = 300, description = "a forager walks to dropped wheat and eats it")
    public static void foragersEatDroppedItems(TestContext t) {
        EntityCow cow = t.spawn(EntityCow::new, -6, 0);
        int[] eaten = { 0 };
        EntityItem wheat = new EntityItem(t.world(), t.x(5), t.y(0), t.z(0), new ItemStack(Items.wheat, 2));
        t.sequence()
            .then(() -> {
                t.world()
                    .spawnEntityInWorld(wheat);
                Hosts.drive(
                    cow,
                    Behavior
                        .<EntityCow>builder(
                            Nodes.action(
                                "forage",
                                p -> new Forage<EntityCow>(
                                    p,
                                    NavProfile.WALKER,
                                    stack -> stack.getItem() == Items.wheat,
                                    16,
                                    1.0f,
                                    Forage.eatOne((mob, stack) -> eaten[0]++))))
                        .walk(WalkProfile.VANILLA)
                        .build());
            })
            .waitUntil("the cow ate both", () -> eaten[0] == 2 && wheat.isDead, 280)
            .succeed();
    }

    @GameTest(timeout = 20, description = "mobs only break blocks when mob griefing is on, and never bedrock")
    public static void blockBreakingObeysTheRules(TestContext t) {
        EntityZombie zombie = t.spawn(EntityZombie::new, 0, 0);
        t.setBlock(2, 0, 0, Blocks.planks);
        t.setBlock(3, 0, 0, Blocks.bedrock);
        int x = MathHelper.floor_double(t.x(2));
        int y = MathHelper.floor_double(t.y(0));
        int z = MathHelper.floor_double(t.z(0));
        String before = t.world()
            .getGameRules()
            .getGameRuleStringValue("mobGriefing");
        t.onEnd(
            () -> t.world()
                .getGameRules()
                .setOrCreateGameRule("mobGriefing", before));
        t.sequence()
            .then(() -> {
                t.world()
                    .getGameRules()
                    .setOrCreateGameRule("mobGriefing", "false");
                t.check(!BlockEdits.breakBlock(zombie, x, y, z, false), "broke a block without mob griefing");
                t.world()
                    .getGameRules()
                    .setOrCreateGameRule("mobGriefing", "true");
                t.check(BlockEdits.breakBlock(zombie, x, y, z, false), "couldn't break planks");
                t.check(
                    t.world()
                        .isAirBlock(x, y, z),
                    "the planks are still there");
                t.check(!BlockEdits.breakBlock(zombie, x + 1, y, z, false), "broke bedrock");
            })
            .succeed();
    }

    @GameTest(timeout = 100, description = "a front shield stops blows from the front but not from behind")
    public static void shieldsBlockFromTheFront(TestContext t) {
        EntityZombie zombie = t.spawn(EntityZombie::new, 0, 0);
        // A helmet keeps it from catching fire in the sun, which would hurt it whatever the shield does.
        zombie.setCurrentItemOrArmor(4, new net.minecraft.item.ItemStack(net.minecraft.init.Items.diamond_helmet));
        TestPlayer player = t.player("Swordsman", 0, 2);
        float[] health = new float[1];
        t.sequence()
            .then(() -> {
                Hosts.drive(
                    zombie,
                    Behavior.<EntityZombie>builder(Nodes.action("stand", p -> new Idle<EntityZombie>(p, 10000, 10001)))
                        .blocksDamage(DamageFilters.fromFront(120))
                        .build());
                Hosts.setNoAI(zombie, true);
                // Facing +z, toward the player. The head too: vanilla turns an idle body toward the head, and a new
                // mob's head points anywhere.
                zombie.rotationYaw = zombie.renderYawOffset = zombie.prevRenderYawOffset = 0f;
                zombie.rotationYawHead = zombie.prevRotationYawHead = 0f;
            })
            .waitTicks(2)
            .then(() -> {
                health[0] = zombie.getHealth();
                player.attack(zombie);
            })
            .waitTicks(15)
            .then(() -> t.check(zombie.getHealth() == health[0], "a blow from the front landed"))
            .then(
                () -> player.entity()
                    .setPositionAndUpdate(t.x(0), t.y(0), t.z(-2)))
            .waitTicks(2)
            .then(() -> player.attack(zombie))
            .waitTicks(2)
            .then(() -> t.check(zombie.getHealth() < health[0], "a blow from behind was blocked"))
            .succeed();
    }

    @GameTest(timeout = 40, description = "a block search finds the nearest block of a kind, however it is placed")
    public static void nearestBlockIsNearest(TestContext t) {
        EntityZombie zombie = t.spawn(EntityZombie::new, 0, 0);
        Hosts.setNoAI(zombie, true);
        t.setBlock(6, 0, 6, Blocks.melon_block);
        t.setBlock(-7, 0, 0, Blocks.melon_block);
        t.setBlock(1, 5, 0, Blocks.pumpkin);
        t.setBlock(3, 1, 0, Blocks.pumpkin);
        t.sequence()
            .waitTicks(1)
            .then(() -> {
                // Seven blocks straight out is nearer than six and six across.
                t.check(
                    Arrays.equals(find(zombie, Blocks.melon_block, 8), at(t, -7, 0, 0)),
                    "it found the farther melon");
                // Farther out sideways, but nearer than the one overhead.
                t.check(Arrays.equals(find(zombie, Blocks.pumpkin, 8), at(t, 3, 1, 0)), "it found the farther pumpkin");
                t.check(find(zombie, Blocks.melon_block, 5) == null, "it found a melon out of range");
            })
            .succeed();
    }

    private static int[] find(EntityZombie zombie, Block block, int range) {
        return BlockEdits.nearest(zombie, range, range, p -> zombie.worldObj.getBlock(p[0], p[1], p[2]) == block);
    }

    private static int[] at(TestContext t, int dx, int dy, int dz) {
        return new int[] { MathHelper.floor_double(t.x(dx)), MathHelper.floor_double(t.y(dy)),
            MathHelper.floor_double(t.z(dz)) };
    }
}
