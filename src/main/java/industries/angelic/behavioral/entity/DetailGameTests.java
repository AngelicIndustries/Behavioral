package industries.angelic.behavioral.entity;

import java.util.EnumSet;

import net.minecraft.entity.passive.EntityCow;
import net.minecraft.util.DamageSource;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Free;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.testmob.EntityTestBird;
import industries.angelic.behavioral.vanilla.VanillaReplacements;

public final class DetailGameTests {

    private static long thoughts(TestContext t, EntityCow cow) {
        return t.brain(cow)
            .agent()
            .currentTick();
    }

    private static EntityCow cow(TestContext t) {
        t.levelsOfDetail();
        t.replace(VanillaReplacements.COW);
        return t.spawn(EntityCow::new, 0, 0);
    }

    @GameTest(
        timeout = 400,
        description = "a brain thinks every tick near a player, every fourth tick 70 blocks off and once a second 150 off")
    public static void farBrainsThinkLess(TestContext t) {
        EntityCow cow = cow(t);
        TestPlayer player = t.player("Watcher", 5, 0);
        long[] mark = new long[1];
        t.sequence()
            .waitTicks(30)
            .then(() -> mark[0] = thoughts(t, cow))
            .waitTicks(40)
            .then(() -> {
                long n = thoughts(t, cow) - mark[0];
                t.check(n >= 38, "5 blocks off, it thought " + n + " times in 40 ticks");
                player.entity()
                    .setPositionAndUpdate(t.x(70), t.y(0), t.z(0));
            })
            // Past the next distance check, which comes once a second.
            .waitTicks(30)
            .then(() -> mark[0] = thoughts(t, cow))
            .waitTicks(40)
            .then(() -> {
                long n = thoughts(t, cow) - mark[0];
                t.check(n >= 8 && n <= 12, "70 blocks off, it thought " + n + " times in 40 ticks, not about 10");
                player.entity()
                    .setPositionAndUpdate(t.x(150), t.y(0), t.z(0));
            })
            .waitTicks(30)
            .then(() -> mark[0] = thoughts(t, cow))
            .waitTicks(60)
            .then(() -> {
                long n = thoughts(t, cow) - mark[0];
                t.check(n >= 2 && n <= 4, "150 blocks off, it thought " + n + " times in 60 ticks, not about 3");
            })
            .succeed();
    }

    @GameTest(timeout = 200, description = "a far brain thinks every tick while it is hurt")
    public static void hurtBrainsThinkEveryTick(TestContext t) {
        EntityCow cow = cow(t);
        t.player("Watcher", 70, 0);
        long[] mark = new long[1];
        t.sequence()
            .waitTicks(30)
            .then(() -> {
                cow.attackEntityFrom(DamageSource.generic, 1);
                mark[0] = thoughts(t, cow);
            })
            .waitTicks(8)
            .then(() -> {
                long n = thoughts(t, cow) - mark[0];
                t.check(n >= 7, "hurt, it thought " + n + " times in 8 ticks");
            })
            .succeed();
    }

    @GameTest(timeout = 200, description = "a dormant brain's mob doesn't walk on blind between its thoughts")
    public static void dormantMobsStandStill(TestContext t) {
        EntityCow cow = cow(t);
        t.player("Watcher", 150, 0);
        t.sequence()
            .waitTicks(30)
            .then(
                () -> t.check(
                    t.brain(cow)
                        .detail() == Detail.DORMANT,
                    "150 blocks off, it isn't dormant but " + t.brain(cow)
                        .detail()))
            // As if it had decided to walk on its last thought.
            .then(() -> cow.moveForward = 1)
            .waitUntil("it stops walking", () -> cow.moveForward == 0, 21)
            .succeed();
    }

    @GameTest(timeout = 600, description = "a far brain's mob moves only as its motor drives it, between thoughts too")
    public static void farBrainsHaveNoForeignWrites(TestContext t) {
        EntityCow cow = cow(t);
        t.player("Watcher", 60, 0);
        t.always(
            "nothing but its motor turns or moves it",
            () -> t.brain(cow)
                .foreignWrites() == 0);
        t.always(
            "its brain runs",
            () -> !t.brain(cow)
                .hasFailed());
        t.sequence()
            .waitTicks(500)
            .succeed();
    }

    /** The server's mean tick time over its last 100 ticks, in milliseconds. */
    private static double meanTickMillis() {
        long[] times = net.minecraft.server.MinecraftServer.getServer().tickTimeArray;
        long sum = 0;
        for (long time : times) sum += time;
        return sum / (double) times.length / 1e6;
    }

    @GameTest(
        timeout = 600,
        description = "a crowd of 300 far from the only player costs the server less with levels of detail on")
    public static void farCrowdsCostLess(TestContext t) {
        t.levelsOfDetail();
        t.replace(VanillaReplacements.COW);
        for (int i = 0; i < 300; i++) t.spawn(EntityCow::new, (i % 20) - 10, (i / 20) - 8);
        t.player("Watcher", 70, 0);
        double[] millis = new double[2];
        t.sequence()
            .then(() -> Detail.enabled = false)
            .waitTicks(140)
            .then(() -> millis[0] = meanTickMillis())
            .then(() -> Detail.enabled = true)
            .waitTicks(140)
            .then(() -> millis[1] = meanTickMillis())
            .then(() -> {
                industries.angelic.behavioral.Behavioral.LOG.info(
                    "[gametest] 300 cows 70 blocks from the player: {} ms a tick thinking every tick, {} ms with levels of detail",
                    String.format(java.util.Locale.ROOT, "%.2f", millis[0]),
                    String.format(java.util.Locale.ROOT, "%.2f", millis[1]));
                t.check(
                    millis[1] < millis[0],
                    "levels of detail cost more: " + millis[1] + " against " + millis[0] + " ms");
            })
            .succeed();
    }

    /** Flies the bird to a point by its navigation. */
    private static final class FlyTo extends ModernGoal<EntityTestBird> {

        private final double x, y, z;

        FlyTo(String path, double x, double y, double z) {
            super(path, NavProfile.of(Free.flyer()));
            this.x = x;
            this.y = y;
            this.z = z;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return true;
        }

        @Override
        public void tick() {
            navigation().moveTo(x, y, z, 1.0D);
        }
    }

    @GameTest(
        timeout = 300,
        description = "a far flyer keeps flying between its thoughts and gets where it is going as fast")
    public static void farFlyersKeepFlying(TestContext t) {
        t.levelsOfDetail();
        EntityTestBird bird = t.spawn(EntityTestBird::new, -10, 0);
        bird.setFlying(true);
        bird.setPosition(bird.posX, bird.posY + 3, bird.posZ);
        t.player("Watcher", 70, 0);
        double x = t.x(10), y = t.y(3), z = t.z(0);
        Hosts.drive(
            bird,
            Behavior.builder(
                Nodes.parallel(
                    "ai",
                    ModernGoals.<EntityTestBird>goalSelector()
                        .add(1, "flyTo", p -> new FlyTo(p, x, y, z))
                        .build(),
                    ModernGoals.controls()))
                .walk(WalkProfile.NATURAL)
                .motor(FlightMotor.of(FlightMotor.Profile.hovering(0.8F, 20F)))
                .build());
        int[] grounded = new int[1];
        boolean[] far = new boolean[1];
        t.always("tracking", () -> {
            if (bird.onGround) grounded[0]++;
            far[0] |= t.brain(bird)
                .detail() == Detail.FAR;
            return true;
        });
        t.sequence()
            // About 140 ticks; a bird that only held its inputs between thoughts took 340.
            .waitUntil("the bird gets there at its usual pace", () -> bird.getDistanceSq(x, y, z) < 2.25, 220)
            .then(() -> {
                t.check(far[0], "it never thought at the far level");
                t.check(grounded[0] < 20, "the bird sat on the ground for " + grounded[0] + " ticks");
            })
            .succeed();
    }

    /** Counts a mob's updates by the living update event its own update posts. */
    public static final class UpdateCounter {

        private final net.minecraft.entity.EntityLiving mob;
        private int count;

        UpdateCounter(net.minecraft.entity.EntityLiving mob) {
            this.mob = mob;
        }

        @cpw.mods.fml.common.eventhandler.SubscribeEvent
        public void onUpdate(net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent event) {
            if (event.entityLiving == mob) count++;
        }
    }

    private static UpdateCounter counter(TestContext t, net.minecraft.entity.EntityLiving mob) {
        UpdateCounter counter = new UpdateCounter(mob);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(counter);
        t.onEnd(() -> net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(counter));
        return counter;
    }

    @GameTest(
        timeout = 300,
        description = "a dormant animal skips most of its own update, and updates every tick with sleeping off")
    public static void dormantAnimalsSleep(TestContext t) {
        EntityCow cow = cow(t);
        t.player("Watcher", 150, 0);
        UpdateCounter updates = counter(t, cow);
        int[] mark = new int[1];
        t.onEnd(() -> Detail.dormantSleep = true);
        t.sequence()
            .waitTicks(30)
            .then(() -> mark[0] = updates.count)
            .waitTicks(60)
            .then(() -> {
                int n = updates.count - mark[0];
                t.check(n >= 2 && n <= 5, "asleep, it updated " + n + " times in 60 ticks, not about 3");
                Detail.dormantSleep = false;
                mark[0] = updates.count;
            })
            .waitTicks(60)
            .then(() -> {
                int n = updates.count - mark[0];
                t.check(n >= 58, "with sleeping off, it updated " + n + " times in 60 ticks");
            })
            .succeed();
    }

    /** A zombie that can despawn, as a naturally spawned one can; test mobs are spawned persistent. */
    private static net.minecraft.entity.monster.EntityZombie despawnableZombie(TestContext t, double x, double z) {
        net.minecraft.entity.monster.EntityZombie zombie = t
            .spawn(net.minecraft.entity.monster.EntityZombie::new, x, z);
        net.minecraft.nbt.NBTTagCompound tag = new net.minecraft.nbt.NBTTagCompound();
        zombie.writeToNBT(tag);
        tag.setBoolean("PersistenceRequired", false);
        zombie.readFromNBT(tag);
        // Burning in daylight would hurt it, and a hurt mob thinks every tick.
        zombie.setCurrentItemOrArmor(4, new net.minecraft.item.ItemStack(net.minecraft.init.Items.diamond_helmet));
        return zombie;
    }

    @GameTest(
        timeout = 300,
        description = "a dormant mob that can despawn sleeps too, yet despawns as soon as vanilla would")
    public static void despawnableSleepersStillDespawn(TestContext t) {
        t.levelsOfDetail();
        t.replace(VanillaReplacements.ZOMBIE);
        net.minecraft.entity.monster.EntityZombie zombie = despawnableZombie(t, 0, 0);
        // Past dormant range but within 128 blocks, where vanilla despawns a mob at once.
        TestPlayer player = t.player("Watcher", 110, 0);
        UpdateCounter updates = counter(t, zombie);
        int[] mark = new int[1];
        t.sequence()
            .waitTicks(30)
            .then(() -> {
                t.check(
                    t.brain(zombie)
                        .detail() == Detail.DORMANT,
                    "110 blocks off, it isn't dormant");
                mark[0] = updates.count;
            })
            .waitTicks(60)
            .then(() -> {
                int n = updates.count - mark[0];
                t.check(n >= 2 && n <= 5, "asleep, it updated " + n + " times in 60 ticks, not about 3");
                t.check(zombie.isEntityAlive(), "it despawned within 128 blocks of a player");
                player.entity()
                    .setPositionAndUpdate(t.x(140), t.y(0), t.z(0));
            })
            // Asleep, it would only notice at its next update, up to a second later.
            .waitUntil("it despawns", () -> zombie.isDead, 3)
            .succeed();
    }

    @GameTest(
        timeout = 600,
        description = "a horde of 300 despawnable zombies out of every player's range costs the server little")
    public static void dormantHordesCostLittle(TestContext t) {
        t.levelsOfDetail();
        t.replace(VanillaReplacements.ZOMBIE);
        for (int i = 0; i < 300; i++) despawnableZombie(t, (i % 20) - 10, (i / 20) - 8);
        t.player("Watcher", 110, 0);
        double[] millis = new double[2];
        t.sequence()
            .then(() -> Detail.enabled = false)
            .waitTicks(140)
            .then(() -> millis[0] = meanTickMillis())
            .then(() -> Detail.enabled = true)
            .waitTicks(140)
            .then(() -> millis[1] = meanTickMillis())
            .then(() -> {
                industries.angelic.behavioral.Behavioral.LOG.info(
                    "[gametest] 300 zombies 110 blocks from the player: {} ms a tick thinking every tick, {} ms dormant and asleep",
                    String.format(java.util.Locale.ROOT, "%.2f", millis[0]),
                    String.format(java.util.Locale.ROOT, "%.2f", millis[1]));
                t.check(millis[1] < millis[0] / 2, "asleep they cost " + millis[1] + " against " + millis[0] + " ms");
            })
            .succeed();
    }

    @GameTest(timeout = 200, description = "a sleeping animal wakes when it is hurt")
    public static void hurtSleepersWake(TestContext t) {
        EntityCow cow = cow(t);
        t.player("Watcher", 150, 0);
        UpdateCounter updates = counter(t, cow);
        int[] mark = new int[1];
        t.sequence()
            .waitTicks(30)
            .then(() -> {
                cow.attackEntityFrom(DamageSource.generic, 1);
                mark[0] = updates.count;
            })
            .waitTicks(8)
            .then(() -> {
                int n = updates.count - mark[0];
                t.check(n >= 7, "hurt, it updated " + n + " times in 8 ticks");
            })
            .succeed();
    }

    @GameTest(timeout = 200, description = "a sleeping calf still grows up on time")
    public static void sleepingCalvesGrowUp(TestContext t) {
        EntityCow cow = cow(t);
        t.player("Watcher", 150, 0);
        t.sequence()
            .waitTicks(30)
            .then(() -> cow.setGrowingAge(-60))
            .waitTicks(70)
            .then(() -> t.check(!cow.isChild(), "it is still a calf, age " + cow.getGrowingAge()))
            .succeed();
    }

    @GameTest(
        timeout = 600,
        description = "a crowd of 300 out of every player's range costs the server little with levels of detail on")
    public static void dormantCrowdsCostLittle(TestContext t) {
        t.levelsOfDetail();
        t.replace(VanillaReplacements.COW);
        for (int i = 0; i < 300; i++) t.spawn(EntityCow::new, (i % 20) - 10, (i / 20) - 8);
        t.player("Watcher", 150, 0);
        double[] millis = new double[2];
        t.sequence()
            .then(() -> Detail.enabled = false)
            .waitTicks(140)
            .then(() -> millis[0] = meanTickMillis())
            .then(() -> Detail.enabled = true)
            .waitTicks(140)
            .then(() -> millis[1] = meanTickMillis())
            .then(() -> {
                industries.angelic.behavioral.Behavioral.LOG.info(
                    "[gametest] 300 cows 150 blocks from the player: {} ms a tick thinking every tick, {} ms dormant and asleep",
                    String.format(java.util.Locale.ROOT, "%.2f", millis[0]),
                    String.format(java.util.Locale.ROOT, "%.2f", millis[1]));
                t.check(millis[1] < millis[0] / 2, "asleep they cost " + millis[1] + " against " + millis[0] + " ms");
            })
            .succeed();
    }

    @GameTest(timeout = 200, description = "a mob is awake near a player and not once dormant, brain or no brain")
    public static void awakeMeansNotDormant(TestContext t) {
        EntityCow cow = cow(t);
        // A vanilla mob with no brain.
        net.minecraft.entity.passive.EntityPig pig = t.spawnVanilla(net.minecraft.entity.passive.EntityPig::new, 2, 0);
        TestPlayer player = t.player("Watcher", 5, 0);
        t.sequence()
            .waitTicks(30)
            .then(() -> {
                t.check(Detail.awake(cow), "the cow isn't awake 5 blocks from a player");
                t.check(Detail.awake(pig), "the pig isn't awake 5 blocks from a player");
                player.entity()
                    .setPositionAndUpdate(t.x(150), t.y(0), t.z(0));
            })
            .waitTicks(30)
            .then(() -> {
                t.check(!Detail.awake(cow), "the cow is awake 150 blocks from a player");
                t.check(!Detail.awake(pig), "the pig is awake 150 blocks from a player");
            })
            .succeed();
    }
}
