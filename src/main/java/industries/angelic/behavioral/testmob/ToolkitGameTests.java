package industries.angelic.behavioral.testmob;

import java.util.function.Function;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.GoalSelector.Flags;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Region;
import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.act.Carry;
import industries.angelic.behavioral.entity.act.Minions;
import industries.angelic.behavioral.entity.act.Projectiles;
import industries.angelic.behavioral.entity.act.RiderControl;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.vanilla.ai.MoverGoal;
import industries.angelic.behavioral.vanilla.ai.VanillaAi;

/** The boss and mount toolkit on vanilla mobs driven by test behaviours. */
public final class ToolkitGameTests {

    private static final Key<Minions> MINIONS = Minions.key("minions");
    private static final Key<Entity> HELD = Key.of("held", Entity.class, Persistence.REDERIVE);

    private ToolkitGameTests() {}

    /** A behaviour whose only node is a task made per mob. */
    private static <E extends EntityLiving> Behavior<E> just(Function<String, Task<E>> task) {
        return Behavior.<E>builder(Nodes.action("test", task::apply))
            .build();
    }

    @GameTest(timeout = 700, description = "a mob wandering in an arena never leaves it")
    public static void arenasKeepMobsIn(TestContext t) {
        Region arena = Region.cylinder(t.x(0), t.z(0), 5, 0, 255);
        NavProfile nav = NavProfile.WALKER.within(arena);
        EntityZombie zombie = t.spawn(EntityZombie::new, 0, 0);
        t.player("Watcher", 0, 20)
            .gameMode(WorldSettings.GameType.CREATIVE);
        // Keeps heading for points 12 blocks off in random directions, well outside the arena.
        Node<EntityZombie> wander = VanillaAi.<EntityZombie>tasks()
            .add(1, Flags.MOVE, "escape", p -> new MoverGoal<EntityZombie>(p, nav) {

                @Override
                public boolean canStart(Agent<EntityZombie> agent) {
                    EntityZombie self = agent.host();
                    double angle = self.getRNG()
                        .nextDouble() * Math.PI
                        * 2;
                    return mover.tryMoveTo(
                        agent,
                        path(),
                        t.x(0) + Math.cos(angle) * 12,
                        self.posY,
                        t.z(0) + Math.sin(angle) * 12,
                        1.0D);
                }

                @Override
                public boolean canContinue(Agent<EntityZombie> agent) {
                    return !mover.noPath();
                }

                @Override
                protected void update(Agent<EntityZombie> agent) {
                    walk(agent);
                }
            });
        double[] farthest = { 0 };
        t.always("inside the arena", () -> {
            double dx = zombie.posX - t.x(0);
            double dz = zombie.posZ - t.z(0);
            farthest[0] = Math.max(farthest[0], Math.sqrt(dx * dx + dz * dz));
            return farthest[0] < 6.5;
        });
        t.sequence()
            .then(
                () -> Hosts.drive(
                    zombie,
                    Behavior.builder(wander)
                        .walk(WalkProfile.VANILLA)
                        .build()))
            .waitTicks(600)
            .then(() -> Behavioral.LOG.info("[gametest] farthest from the arena centre {}", farthest[0]))
            .succeed();
    }

    @GameTest(timeout = 200, description = "minions are capped and vanish when their master dies")
    public static void minionsAreCappedAndDismissed(TestContext t) {
        EntityZombie master = t.spawn(EntityZombie::new, 0, 0);
        Behavior<EntityZombie> summoner = Behavior
            .<EntityZombie>builder(Nodes.action("summon", p -> new Task<EntityZombie>(p) {

                @Override
                protected Status onTick(Agent<EntityZombie> agent) {
                    Minions.of(agent, MINIONS)
                        .summon(agent.host(), EntityZombie::new, 5, 3, 4);
                    return Status.RUNNING;
                }
            }))
            .onDeath(Minions.dismissOnDeath(MINIONS))
            .build();
        t.sequence()
            .then(() -> Hosts.drive(master, summoner))
            .waitTicks(20)
            .then(() -> t.check(minions(t, master) == 3, "summoned " + minions(t, master) + ", not 3"))
            .then(() -> master.attackEntityFrom(DamageSource.outOfWorld, 1000f))
            .waitTicks(2)
            .then(() -> t.check(minions(t, master) == 0, "minions outlived their master"))
            .succeed();
    }

    private static int minions(TestContext t, EntityZombie master) {
        int n = 0;
        for (Object o : t.world().loadedEntityList) {
            if (o instanceof EntityZombie && o != master
                && ((EntityZombie) o).isEntityAlive()
                && ((EntityZombie) o).getDistanceToEntity(master) < 12) {
                n++;
            }
        }
        return n;
    }

    @GameTest(
        timeout = 200,
        description = "a carried player is held in front of the carrier and dropped when it's done")
    public static void carriedPlayersAreHeldAndDropped(TestContext t) {
        EntityCow carrier = t.spawn(EntityCow::new, 0, 0);
        TestPlayer victim = t.player("Victim", 3, 0);
        t.sequence()
            .then(() -> {
                // Carry once, then stand: a behaviour's root starts again when it finishes.
                Node<EntityCow> once = Nodes.sequenceWithMemory(
                    "once",
                    Nodes.<EntityCow>action("carry", p -> new Carry<EntityCow>(p, HELD, 1.2, 2.0, 40)),
                    Nodes.<EntityCow>action("rest", p -> new Task<EntityCow>(p) {

                        @Override
                        protected Status onTick(Agent<EntityCow> agent) {
                            return Status.RUNNING;
                        }
                    }));
                Hosts.drive(
                    carrier,
                    Behavior.builder(once)
                        .build())
                    .agent()
                    .memory()
                    .set(HELD, victim.entity());
            })
            .waitTicks(20)
            .then(() -> {
                double dy = victim.entity().posY - carrier.posY;
                t.check(Math.abs(dy - 2.0) < 0.6, "not held up: " + dy);
                t.check(victim.distanceTo(carrier) < 3, "not held close");
            })
            .waitTicks(60)
            .then(() -> t.check(victim.entity().posY - carrier.posY < 0.5, "not dropped"))
            .succeed();
    }

    @GameTest(timeout = 200, description = "a rider steers a mount along where they look")
    public static void ridersSteerMounts(TestContext t) {
        EntityCow mount = t.spawn(EntityCow::new, -10, 0);
        TestPlayer rider = t.player("Rider", -10, 1);
        double[] start = new double[1];
        t.sequence()
            .then(() -> {
                Hosts.drive(
                    mount,
                    Behavior.<EntityCow>builder(Nodes.action("ride", p -> new RiderControl<EntityCow>(p, 1.0f, false)))
                        .walk(WalkProfile.VANILLA)
                        .build());
                rider.ride(mount)
                    // Yaw -90 faces +x.
                    .steer(1f, -90f);
                start[0] = mount.posX;
            })
            .waitUntil("the mount carries the rider east", () -> mount.posX - start[0] > 8, 180)
            .succeed();
    }

    /** Shoots at the target every second, leading it or not. */
    private static Behavior<EntityZombie> archer(EntityPlayer target, boolean lead) {
        return just(p -> new Task<EntityZombie>(p) {

            private int ticks;

            @Override
            protected Status onTick(Agent<EntityZombie> agent) {
                if (++ticks % 20 == 0) {
                    Projectiles.arrow(agent.host(), target, 1.6f, 0.5f, 2.0, lead);
                }
                return Status.RUNNING;
            }
        });
    }

    @GameTest(timeout = 500, description = "leading arrows hit a player walking sideways more often than aimed ones")
    public static void leadingArrowsHitMoreOften(TestContext t) {
        int[] lanes = t.lanes(2, 20);
        EntityZombie leading = t.spawn(EntityZombie::new, -14, lanes[0]);
        EntityZombie aiming = t.spawn(EntityZombie::new, -14, lanes[1]);
        TestPlayer leadTarget = t.player("Dodger1", 6, lanes[0])
            .undying();
        TestPlayer aimTarget = t.player("Dodger2", 6, lanes[1])
            .undying();
        boolean[] east = { true };
        t.always("pacing", () -> {
            if (!leadTarget.isWalking()) {
                east[0] = !east[0];
                double dz = east[0] ? 2 : -2;
                leadTarget.walkTo(t.x(6), t.z(lanes[0] + dz));
                aimTarget.walkTo(t.x(6), t.z(lanes[1] + dz));
            }
            return true;
        });
        t.sequence()
            .then(() -> {
                Hosts.drive(leading, archer(leadTarget.entity(), true));
                Hosts.drive(aiming, archer(aimTarget.entity(), false));
            })
            .waitTicks(400)
            .then(() -> {
                Behavioral.LOG.info("[gametest] hits leading {} aiming {}", leadTarget.hits(), aimTarget.hits());
                t.check(
                    leadTarget.hits() > aimTarget.hits(),
                    "leading " + leadTarget.hits() + " hits, aiming " + aimTarget.hits());
            })
            .succeed();
    }
}
