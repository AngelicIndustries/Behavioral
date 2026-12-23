package industries.angelic.behavioral.testmob;

import java.util.ArrayList;
import java.util.List;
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
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Region;
import industries.angelic.behavioral.core.nav.SearchBudget;
import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.act.Carry;
import industries.angelic.behavioral.entity.act.Fling;
import industries.angelic.behavioral.entity.act.Idle;
import industries.angelic.behavioral.entity.act.Minions;
import industries.angelic.behavioral.entity.act.Projectiles;
import industries.angelic.behavioral.entity.act.RiderControl;
import industries.angelic.behavioral.entity.act.Squad;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.entity.nav.Navigator;
import industries.angelic.behavioral.entity.nav.SearchBudgets;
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
    private static final Key<Squad> SQUAD = Key.of("squad", Squad.class, Persistence.TRANSIENT);
    private static final Key<net.minecraft.entity.EntityLivingBase> SQUAD_TARGET = Key
        .of("squadTarget", net.minecraft.entity.EntityLivingBase.class, Persistence.TRANSIENT);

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

    @GameTest(timeout = 100, description = "a flung player is sent the throw and goes up")
    public static void flungPlayersFly(TestContext t) {
        TestPlayer victim = t.player("Tossed", 0, 0);
        double[] start = { 0 };
        double[] highest = { 0 };
        int[] packets = { 0 };
        t.always("tracking", () -> {
            highest[0] = Math.max(highest[0], victim.entity().posY - start[0]);
            return true;
        });
        t.sequence()
            .waitTicks(5)
            .then(() -> {
                start[0] = victim.entity().posY;
                packets[0] = victim.velocityPackets();
                Fling.launch(victim.entity(), 0.3, 1.0, 0);
            })
            .waitTicks(30)
            .then(() -> {
                t.check(victim.velocityPackets() > packets[0], "the client was never sent the throw");
                t.check(highest[0] > 3, "the player only rose " + highest[0] + " blocks");
            })
            .succeed();
    }

    @GameTest(timeout = 200, description = "a mob reels a player in, then lets go")
    public static void pulledPlayersAreReeledIn(TestContext t) {
        EntityCow puller = t.spawn(EntityCow::new, 0, 0);
        TestPlayer victim = t.player("Reeled", 10, 0);
        double[] reached = { -1 };
        t.sequence()
            .then(() -> {
                Node<EntityCow> once = Nodes.sequenceWithMemory(
                    "once",
                    Nodes.<EntityCow>action("pull", p -> new Fling.Pull<EntityCow>(p, HELD, 0.5, 1.5, 100)),
                    Nodes.<EntityCow>action("rest", p -> new Task<EntityCow>(p) {

                        @Override
                        protected Status onTick(Agent<EntityCow> agent) {
                            return Status.RUNNING;
                        }
                    }));
                Hosts.drive(
                    puller,
                    Behavior.builder(once)
                        .build())
                    .agent()
                    .memory()
                    .set(HELD, victim.entity());
            })
            .waitUntil("the player is reeled in", () -> victim.distanceTo(puller) < 2.5, 80)
            // The pull ends at 1.5 blocks; give what speed is left a moment to die down.
            .waitTicks(20)
            .then(() -> reached[0] = victim.entity().posX)
            .waitTicks(40)
            .then(() -> {
                t.check(
                    victim.velocityPackets() > 5,
                    "the client was hardly sent the pull: " + victim.velocityPackets());
                t.check(
                    Math.abs(victim.entity().posX - reached[0]) < 0.5,
                    "the player kept moving after the pull ended");
            })
            .succeed();
    }

    /** A squad member: in formation behind the leader, with the squad's alarm and target. */
    private static Behavior<EntityCow> squadMember() {
        return Behavior
            .<EntityCow>builder(
                Nodes.action("formation", p -> new Squad.Formation<EntityCow>(p, SQUAD, NavProfile.WALKER, 2.5, 1.2f)))
            .sense(Squad.alarmWhenHurt(SQUAD))
            .sensor(Squad.sharedTarget(SQUAD, SQUAD_TARGET))
            .build();
    }

    @GameTest(timeout = 600, description = "a squad keeps a wedge behind its leader and closes ranks when it dies")
    public static void squadsFollowTheirLeader(TestContext t) {
        Squad squad = Squad.of(t.world(), t.name());
        t.onEnd(() -> {
            for (EntityLiving member : new ArrayList<>(squad.members())) {
                squad.leave(member);
            }
        });
        t.player("Watcher", 0, 20)
            .gameMode(WorldSettings.GameType.CREATIVE);
        // The leader's walk stays within a cow's 16-block follow range, which bounds its path search.
        EntityCow leader = t.spawn(EntityCow::new, -6, 0);
        List<EntityCow> followers = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            followers.add(t.spawn(EntityCow::new, -8 - i, i % 2 == 0 ? 2 : -2));
        }
        t.sequence()
            .then(() -> {
                squad.join(leader);
                // The leader walks east and stops; the rest keep their places behind it.
                Hosts.drive(leader, just(p -> new Task<EntityCow>(p) {

                    private final industries.angelic.behavioral.entity.nav.Navigator navigator = new industries.angelic.behavioral.entity.nav.Navigator(
                        NavProfile.WALKER);

                    @Override
                    protected void onStart(Agent<EntityCow> agent) {
                        navigator.goTo(t.x(8), t.y(0), t.z(0), 0.8);
                    }

                    @Override
                    protected Status onTick(Agent<EntityCow> agent) {
                        navigator.update(agent, path());
                        industries.angelic.behavioral.core.motion.Move move = navigator.move(0.8f);
                        if (move != null) {
                            request(agent, industries.angelic.behavioral.entity.Walker.MOVE, move);
                        }
                        return Status.RUNNING;
                    }
                }))
                    .agent()
                    .memory()
                    .set(SQUAD, squad);
                for (EntityCow follower : followers) {
                    squad.join(follower);
                    Hosts.drive(follower, squadMember())
                        .agent()
                        .memory()
                        .set(SQUAD, squad);
                }
            })
            .waitUntil("the leader is there", () -> leader.posX > t.x(7), 300)
            .waitTicks(60)
            .then(() -> t.check(inFormation(squad, followers, 2.0), "the squad didn't keep its wedge"))
            .then(() -> leader.setDead())
            .waitTicks(100)
            .then(() -> {
                t.check(squad.leader() == followers.get(0), "the next in line doesn't lead");
                t.check(
                    inFormation(squad, followers.subList(1, followers.size()), 2.0),
                    "the squad didn't close ranks behind its new leader");
            })
            .succeed();
    }

    /** Whether every follower stands within {@code tolerance} of its place behind the leader. */
    private static boolean inFormation(Squad squad, List<EntityCow> followers, double tolerance) {
        EntityLiving leader = squad.leader();
        for (EntityCow follower : followers) {
            int slot = squad.slot(follower);
            int row = slot / 2 + 1;
            double expected = Math.hypot(row * 2.5 * 0.75, row * 2.5);
            double distance = follower.getDistanceToEntity(leader);
            boolean behind = Math.abs(
                net.minecraft.util.MathHelper.wrapAngleTo180_float(
                    (float) Math.toDegrees(Math.atan2(follower.posZ - leader.posZ, follower.posX - leader.posX)) - 90
                        - leader.renderYawOffset))
                > 90;
            if (Math.abs(distance - expected) > tolerance || !behind) {
                Behavioral.LOG.info(
                    "[gametest] slot {} is {} blocks from the leader, wanted {}, behind {}",
                    slot,
                    String.format("%.1f", distance),
                    String.format("%.1f", expected),
                    behind);
                return false;
            }
        }
        return true;
    }

    @GameTest(timeout = 100, description = "when one of a squad is hurt, the whole squad goes after the attacker")
    public static void squadsAnswerAnAlarm(TestContext t) {
        Squad squad = Squad.of(t.world(), t.name());
        TestPlayer attacker = t.player("Poacher", 0, 8);
        List<EntityCow> members = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            members.add(t.spawn(EntityCow::new, -3 + i * 2, 0));
        }
        t.onEnd(() -> {
            for (EntityCow member : members) {
                squad.leave(member);
            }
        });
        // These join by name, as mobs loaded from a save would.
        Key<String> name = Key.of("squadName", String.class, Persistence.PERSIST);
        t.sequence()
            .then(() -> {
                for (EntityCow member : members) {
                    Hosts
                        .drive(
                            member,
                            Behavior
                                .<EntityCow>builder(
                                    Nodes.action(
                                        "formation",
                                        p -> new Squad.Formation<EntityCow>(p, SQUAD, NavProfile.WALKER, 2.5, 1.2f)))
                                .sensor(Squad.membership(name, SQUAD))
                                .sense(Squad.alarmWhenHurt(SQUAD))
                                .sensor(Squad.sharedTarget(SQUAD, SQUAD_TARGET))
                                .build())
                        .agent()
                        .memory()
                        .set(name, t.name());
                }
            })
            .waitTicks(5)
            .then(
                () -> t.check(
                    squad.members()
                        .size() == members.size(),
                    "not every member joined by name"))
            .then(
                () -> members.get(2)
                    .attackEntityFrom(DamageSource.causePlayerDamage(attacker.entity()), 1.0F))
            .waitUntil("every member is after the attacker", () -> {
                for (EntityCow member : members) {
                    if (t.brain(member)
                        .agent()
                        .memory()
                        .get(SQUAD_TARGET) != attacker.entity()) {
                        return false;
                    }
                }
                return true;
            }, 10)
            .succeed();
    }

    @GameTest(timeout = 40, description = "a mob's brain halts when its chunk unloads, so its tasks let go")
    public static void brainsHaltOnUnload(TestContext t) {
        EntityCow cow = t.spawn(EntityCow::new, 0, 0);
        int[] halts = { 0 };
        Hosts.drive(cow, just(p -> new Task<EntityCow>(p) {

            @Override
            protected Status onTick(Agent<EntityCow> agent) {
                return Status.RUNNING;
            }

            @Override
            protected void onHalt(Agent<EntityCow> agent) {
                halts[0]++;
            }
        }));
        t.sequence()
            .waitTicks(3)
            .then(() -> t.check(halts[0] == 0, "halted before the unload"))
            // What the world does with a chunk's entities when the chunk unloads.
            .then(
                () -> t.world()
                    .unloadEntities(java.util.Collections.singletonList(cow)))
            .waitUntil("the brain halted", () -> halts[0] == 1, 10)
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

    /** Shoots at the target every half second, without spread, leading it while {@code lead} says so. */
    private static Behavior<EntityZombie> archer(EntityPlayer target, java.util.function.BooleanSupplier lead) {
        return just(p -> new Task<EntityZombie>(p) {

            private int ticks;

            @Override
            protected Status onTick(Agent<EntityZombie> agent) {
                if (++ticks % 10 == 0) {
                    Projectiles.arrow(agent.host(), target, 1.6f, 0f, 2.0, lead.getAsBoolean());
                }
                return Status.RUNNING;
            }
        });
    }

    @GameTest(timeout = 700, description = "leading arrows hit a player walking across more often than aimed ones")
    public static void leadingArrowsHitMoreOften(TestContext t) {
        EntityZombie archer = t.spawn(EntityZombie::new, 0, -14);
        TestPlayer target = t.player("Walker", -15, 4)
            .undying();
        boolean[] east = { true };
        boolean[] leading = { true };
        int[] leadHits = new int[1];
        t.always("walking back and forth across the archer's view", () -> {
            if (!target.isWalking()) {
                east[0] = !east[0];
                target.walkTo(t.x(east[0] ? -15 : 15), t.z(4));
            }
            return true;
        });
        t.sequence()
            .then(() -> {
                Hosts.setNoAI(archer, false);
                Hosts.drive(archer, archer(target.entity(), () -> leading[0]));
            })
            .waitTicks(300)
            .then(() -> {
                leadHits[0] = target.hits();
                leading[0] = false;
            })
            .waitTicks(300)
            .then(() -> {
                int aimHits = target.hits() - leadHits[0];
                Behavioral.LOG.info("[gametest] hits leading {} aiming {}", leadHits[0], aimHits);
                t.check(leadHits[0] > aimHits, "leading " + leadHits[0] + " hits, aiming " + aimHits);
            })
            .succeed();
    }

    @GameTest(timeout = 700, description = "a crowd searching at once takes turns within the world's search budget")
    public static void crowdsShareTheSearchBudget(TestContext t) {
        int allowance = 300;
        int previous = SearchBudgets.nodesPerTick();
        SearchBudgets.setNodesPerTick(allowance);
        t.onEnd(() -> SearchBudgets.setNodesPerTick(previous));
        // A wall between the crowd and its goals, open only at the east end, so every search is long.
        t.fill(-16, 0, 0, 12, 1, 0, net.minecraft.init.Blocks.stonebrick);
        int crowd = 20;
        int[] arrived = new int[crowd];
        for (int i = 0; i < crowd; i++) {
            int index = i;
            double goalX = t.x(-12 + i);
            double goalZ = t.z(5);
            net.minecraft.entity.monster.EntityPigZombie mob = t
                .spawn(net.minecraft.entity.monster.EntityPigZombie::new, -12 + i, -5);
            Hosts.drive(mob, just(path -> new Task<net.minecraft.entity.monster.EntityPigZombie>(path) {

                private final Navigator navigator = new Navigator(NavProfile.WALKER);

                @Override
                protected void onStart(Agent<net.minecraft.entity.monster.EntityPigZombie> agent) {
                    navigator.goTo(goalX, t.y(0), goalZ, 1.0);
                }

                @Override
                protected Status onTick(Agent<net.minecraft.entity.monster.EntityPigZombie> agent) {
                    if (navigator.update(agent, path()) == Navigator.State.ARRIVED && arrived[index] == 0) {
                        arrived[index] = (int) t.tick() + 1;
                    }
                    Move move = navigator.move(1.0f);
                    if (move != null) {
                        request(agent, Walker.MOVE, move);
                    }
                    return Status.RUNNING;
                }
            }));
        }
        SearchBudget budget = SearchBudgets.of(t.world());
        t.sequence()
            .waitUntil("every mob arrived", () -> {
                for (int tick : arrived) {
                    if (tick == 0) {
                        return false;
                    }
                }
                return true;
            }, 650)
            .then(() -> {
                Behavioral.LOG.info("[gametest] crowd budget: {}", budget);
                t.check(budget.deferred() > 0, "the crowd never had to wait, so the test shows nothing");
                t.check(
                    budget.peak() <= allowance,
                    "a tick expanded " + budget.peak() + " nodes, over the allowance of " + allowance);
                // Twenty searches against room for about nineteen shares: nobody should wait more than a few ticks.
                t.check(budget.longestWait() <= 3, "a search waited " + budget.longestWait() + " ticks");
            })
            .succeed();
    }

    @GameTest(timeout = 20, description = "a test player can be sent mod packets, which it drops like everything else")
    public static void testPlayersTakeModPackets(TestContext t) {
        TestPlayer player = t.player("Listener", 0, 0);
        t.sequence()
            .then(
                () -> industries.angelic.behavioral.network.Network.CHANNEL.sendTo(
                    new industries.angelic.behavioral.network.BannerMessage(new ArrayList<>()),
                    player.entity()))
            .succeed();
    }

    @GameTest(timeout = 100, description = "a walker finds the way to a block's corner and to a point in the air")
    public static void pathsReachPointsBetweenNodes(TestContext t) {
        EntityCow cow = Hosts.drive(new EntityCow(t.world()), just(p -> new Idle<>(p, 10, 20)))
            .entity();
        cow.setLocationAndAngles(t.x(0), t.y(0), t.z(0), 0, 0);
        Agent<? extends EntityLiving> agent = t.brain(cow)
            .agent();
        for (double[] to : new double[][] { { 6.5, 0, 4.5 }, { 6, 3, 4 }, { 6.4, 1.2, -4.4 } }) {
            Navigator nav = new Navigator(NavProfile.WALKER);
            nav.goTo(t.x(to[0]), t.y(to[1]), t.z(to[2]), 0.5);
            nav.searchNow(agent, "test");
            t.check(
                nav.path() != null && nav.path()
                    .isComplete(),
                "to " + to[0] + ", " + to[1] + ", " + to[2] + " it found " + nav);
        }
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 60, description = "a squad member unloaded with its chunk no longer leads")
    public static void unloadedLeadersAreReplaced(TestContext t) {
        EntityCow first = t.spawn(EntityCow::new, 0, 0);
        EntityCow second = t.spawn(EntityCow::new, 3, 0);
        Squad squad = Squad.of(t.world(), "unloading");
        squad.join(first);
        squad.join(second);
        t.sequence()
            .then(() -> {
                t.check(squad.leader() == first, "the first to join doesn't lead");
                t.world()
                    .unloadEntities(java.util.Collections.singletonList(first));
            })
            .waitTicks(2)
            .then(() -> t.check(squad.leader() == second, "the unloaded cow still leads"))
            .succeed();
    }
}
