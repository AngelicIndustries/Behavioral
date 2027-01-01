package industries.angelic.behavioral.testmob;

import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.common.ForgeHooks;

import cpw.mods.fml.common.registry.GameRegistry;
import industries.angelic.behavioral.entity.ItemMobSpawnEgg;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.GameTests;
import industries.angelic.behavioral.gametest.TestContext;

/** Headless fixtures only. The test creatures have no egg items in normal games. */
public final class PickEggGameTests {

    private PickEggGameTests() {}

    private static boolean enabled = true;
    private static final ItemMobSpawnEgg EGG = new ItemMobSpawnEgg(
        "behavioral",
        "TestGazelle",
        0,
        0,
        EntityTestGazelle::new,
        () -> enabled) {};

    public static void register() {
        GameRegistry.registerItem(EGG, "custom_test_egg");
        GameTests.register(PickEggGameTests.class);
    }

    @GameTest(description = "creative pick finds a custom egg, reuses the hotbar and respects availability")
    public static void creative(TestContext t) {
        EntityTestGazelle mob = t.spawn(EntityTestGazelle::new, 0, 0);
        EntityPlayerMP p = t.player("Picker", 0, 2)
            .entity();
        MovingObjectPosition hit = new MovingObjectPosition(mob);
        p.capabilities.isCreativeMode = false;
        t.check(!ForgeHooks.onPickBlock(hit, p, t.world()), "survival picked a mob");
        p.capabilities.isCreativeMode = true;
        t.check(ForgeHooks.onPickBlock(hit, p, t.world()), "no egg");
        ItemStack first = p.getHeldItem();
        t.check(
            first != null && first.getItem() == EGG && first.stackSize == 1 && !first.hasTagCompound(),
            "wrong egg");
        int slot = p.inventory.currentItem;
        p.inventory.currentItem = (slot + 1) % 9;
        t.check(ForgeHooks.onPickBlock(hit, p, t.world()) && p.getHeldItem() == first, "hotbar duplicate");
        try {
            enabled = false;
            t.check(!ForgeHooks.onPickBlock(hit, p, t.world()), "picked disabled egg");
        } finally {
            enabled = true;
        }
        ItemStack fresh = mob.getPickedResult(hit);
        t.check(fresh != null && fresh != first && fresh.getItem() == EGG, "shared mutable stack");
        t.sequence()
            .succeed();
    }

    @GameTest(description = "a vanilla egg and a mod mob without an egg keep their own results")
    public static void fallback(TestContext t) {
        EntityCow cow = t.spawn(EntityCow::new, -1, 0);
        ItemStack vanilla = cow.getPickedResult(new MovingObjectPosition(cow));
        t.check(vanilla != null && vanilla.getItem() == Items.spawn_egg && vanilla.getItemDamage() == 92, "cow");
        EntityTestFish fish = t.spawn(EntityTestFish::new, 1, 0);
        t.check(fish.getPickedResult(new MovingObjectPosition(fish)) == null, "invented egg");
        t.sequence()
            .succeed();
    }
}
