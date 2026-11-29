package industries.angelic.behavioral.compat.modern.brain;

import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;

/** Mobs written the modern way, with brains, memories and activities, run on 1.7.10 mobs. */
public final class ModernBrainGameTests {

    private static final NavProfile NAV = NavProfile.WALKER;

    private ModernBrainGameTests() {}

    /** A grazer the way a modern animal's brain is laid out: panic and the sinks in core, strolling when idle. */
    static Behavior<EntityCow> modernCow() {
        return Behavior.<EntityCow>builder(
            Nodes.action(
                "brain",
                p -> ModernBrain.<EntityCow>builder()
                    .sensor(Sensors.nearestLivingEntities())
                    .sensor(Sensors.hurtBy())
                    .core(0, new Tasks.AnimalPanic<>(2.0F))
                    .core(1, new Tasks.LookAtTargetSink<>(), new Tasks.MoveToTargetSink<>(NAV))
                    .activity(
                        "idle",
                        5,
                        new Tasks.SetEntityLookTarget<>(e -> e instanceof EntityPlayer, 6.0D, 0.05F),
                        new Tasks.RunOne<EntityCow>().or(2, new Tasks.RandomStroll<>(1.0F))
                            .or(1, new Tasks.DoNothing<>(30, 60)))
                    .startingWith("idle")
                    .build(p)))
            .walk(WalkProfile.NATURAL)
            .build();
    }

    /** A hunter the way a modern monster's brain is laid out: an idle activity that finds prey, a fight one. */
    static Behavior<EntityZombie> modernZombie() {
        return Behavior.<EntityZombie>builder(
            Nodes.action(
                "brain",
                p -> ModernBrain.<EntityZombie>builder()
                    .sensor(Sensors.nearestVisiblePlayer())
                    .core(0, new Tasks.LookAtTargetSink<>(), new Tasks.MoveToTargetSink<>(NAV))
                    .activity(
                        "fight",
                        10,
                        new Tasks.StopAttackingIfTargetInvalid<>(),
                        new Tasks.SetWalkTargetFromAttackTarget<>(1.0F),
                        new Tasks.MeleeAttack<>(20))
                    .requires("fight", ModernTask.conditions(Memories.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT))
                    .erasesOnExit("fight", Memories.WALK_TARGET)
                    .activity(
                        "idle",
                        10,
                        new Tasks.StartAttacking<EntityZombie>(
                            a -> a.memory()
                                .get(Memories.NEAREST_VISIBLE_PLAYER)),
                        new Tasks.RunOne<EntityZombie>().or(1, new Tasks.RandomStroll<>(1.0F))
                            .or(2, new Tasks.DoNothing<>(30, 60)))
                    .startingWith("idle")
                    .build(p)))
            .walk(WalkProfile.NATURAL)
            .build();
    }

    private static EntityZombie helmetedZombie(World world) {
        EntityZombie zombie = new EntityZombie(world);
        zombie.setCurrentItemOrArmor(4, new ItemStack(Items.diamond_helmet));
        return zombie;
    }

    @GameTest(timeout = 700, description = "a cow on a modern brain strolls, panics when hit, then calms down")
    public static void modernBrainsPanicAndCalmDown(TestContext t) {
        EntityCow cow = t.spawn(EntityCow::new, 0, 0);
        TestPlayer player = t.player("Prodder", 0, 3);
        double[] start = new double[2];
        double[] strolled = { 0 };
        t.always("tracking", () -> {
            strolled[0] = Math.max(strolled[0], Math.hypot(cow.posX - start[0], cow.posZ - start[1]));
            return true;
        });
        t.sequence()
            .then(() -> {
                Hosts.drive(cow, modernCow());
                start[0] = cow.posX;
                start[1] = cow.posZ;
            })
            .waitUntil("the cow strolls", () -> strolled[0] > 2, 300)
            .then(() -> cow.attackEntityFrom(DamageSource.causePlayerDamage(player.entity()), 0.5F))
            .waitUntil("the cow panics", () -> t.remembers(cow, "is_panicking"), 30)
            .waitUntil("the cow runs from the player", () -> player.distanceTo(cow) > 5, 100)
            .waitUntil("the cow calms down", () -> !t.remembers(cow, "is_panicking"), 260)
            .then(
                () -> t.check(
                    t.brain(cow)
                        .foreignWrites() == 0,
                    "foreign writes"))
            .succeed();
    }

    @GameTest(timeout = 400, description = "a zombie on a modern brain finds, chases and hits a player")
    public static void modernBrainsHunt(TestContext t) {
        // Within the 16 blocks the player sensor sees.
        EntityZombie zombie = t.spawn(ModernBrainGameTests::helmetedZombie, -7, 0);
        TestPlayer player = t.player("Prey", 7, 0)
            .undying();
        t.sequence()
            .then(() -> Hosts.drive(zombie, modernZombie()))
            .waitUntil("the zombie hits the player", () -> player.hits() > 0, 380)
            .then(
                () -> t.check(
                    t.brain(zombie)
                        .foreignWrites() == 0,
                    "foreign writes"))
            .succeed();
    }
}
