package industries.angelic.behavioral.compat.modern;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityGiantZombie;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.compat.modern.goal.FloatGoal;
import industries.angelic.behavioral.compat.modern.goal.LeapAtTargetGoal;
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.compat.modern.goal.MeleeAttackGoal;
import industries.angelic.behavioral.compat.modern.goal.MoveToBlockGoal;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.testmob.EntityTestGazelle;

/** Goals written the modern way, run on 1.7.10 mobs. */
public final class ModernGameTests {

    private static final NavProfile NAV = NavProfile.WALKER;

    private ModernGameTests() {}

    /** A modern zombie's goals, as a modern mob's {@code registerGoals} would add them. */
    static Behavior<EntityZombie> modernZombie() {
        return Behavior.builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityZombie>targetSelector()
                    .add(1, "hurtBy", p -> new TargetGoals.HurtBy<>(p, NAV, true))
                    .add(2, "nearestPlayer", p -> new TargetGoals.NearestAttackable<>(p, NAV, EntityPlayer.class, true))
                    .build(),
                ModernGoals.<EntityZombie>goalSelector()
                    .add(0, "float", p -> new FloatGoal<>(p, NAV))
                    .add(2, "melee", p -> new MeleeAttackGoal<>(p, NAV, 1.0D, false))
                    .add(7, "stroll", p -> new RandomStrollGoal<>(p, NAV, 1.0D))
                    .add(8, "lookAtPlayer", p -> new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 8.0F))
                    .add(8, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NAV))
                    .build(),
                ModernGoals.controls()))
            .walk(WalkProfile.NATURAL)
            .build();
    }

    @GameTest(timeout = 400, description = "a zombie on modern-style goals hunts and hits a player")
    public static void modernGoalsHunt(TestContext t) {
        EntityZombie zombie = t.spawn(EntityZombie::new, -10, 0);
        TestPlayer player = t.player("Victim", 10, 0)
            .undying();
        t.always(
            "no foreign writes",
            () -> !Hosts.isReplaced(zombie) || t.brain(zombie)
                .foreignWrites() == 0);
        t.sequence()
            .then(() -> Hosts.drive(zombie, modernZombie()))
            .waitUntil("the player is hit", player::wasHurt, 380)
            .succeed();
    }

    /** A modern-style forager: walks to the nearest gold block within 12 blocks. */
    static final class FindGold extends MoveToBlockGoal<EntityPig> {

        boolean arrived;

        FindGold(String path) {
            super(path, NAV, 1.0D, 12, 2);
        }

        @Override
        protected boolean isValidTarget(World world, int x, int y, int z) {
            return world.getBlock(x, y, z) == Blocks.gold_block;
        }

        @Override
        public void tick() {
            super.tick();
            if (isReachedTarget()) {
                arrived = true;
            }
        }

    }

    @GameTest(timeout = 400, description = "a modern-style move-to-block goal finds a block and walks onto it")
    public static void modernMoveToBlock(TestContext t) {
        t.setBlock(8, -1, 4, Blocks.gold_block);
        EntityPig pig = t.spawn(EntityPig::new, -2, 0);
        t.player("Watcher", 0, 16)
            .gameMode(WorldSettings.GameType.CREATIVE);
        FindGold[] goal = new FindGold[1];
        t.sequence()
            .then(
                () -> Hosts.drive(
                    pig,
                    Behavior.<EntityPig>builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityPig>goalSelector()
                                .add(1, "findGold", p -> goal[0] = new FindGold(p))
                                .build(),
                            ModernGoals.controls()))
                        .walk(WalkProfile.NATURAL)
                        .build()))
            .waitUntil("the pig stands on the gold", () -> goal[0] != null && goal[0].arrived, 380)
            .succeed();
    }

    @GameTest(
        timeout = 100,
        description = "a walker that floats, at the bottom of water 6 deep, finds a path out from the surface above it")
    public static void floatersPathFromDeepWater(TestContext t) {
        t.fill(-4, 0, -4, 4, 6, 4, Blocks.glass);
        t.fill(-3, 0, -3, 3, 5, 3, Blocks.water);
        t.fill(-3, 6, -3, 3, 6, 3, Blocks.air);
        t.player("Watcher", 0, 12)
            .gameMode(WorldSettings.GameType.CREATIVE);
        EntityPig pig = t.spawnAt(EntityPig::new, 0, 0, 0, false);
        double[] askedAt = { Double.NaN };
        boolean[] found = new boolean[1];
        t.sequence()
            .then(
                () -> Hosts.drive(
                    pig,
                    Behavior.<EntityPig>builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityPig>goalSelector()
                                .add(1, "out", p -> new ModernGoal<EntityPig>(p, NAV) {

                                    @Override
                                    public boolean canUse() {
                                        return Double.isNaN(askedAt[0]);
                                    }

                                    @Override
                                    public void start() {
                                        askedAt[0] = mob.posY;
                                        found[0] = navigation().moveTo(t.x(10), t.y(0), t.z(0), 1.0D);
                                    }
                                })
                                .build(),
                            ModernGoals.controls()))
                        .walk(WalkProfile.NATURAL)
                        .build()))
            .waitUntil("the pig asks for a path", () -> !Double.isNaN(askedAt[0]), 40)
            .then(() -> t.check(askedAt[0] < t.y(3), "the pig had floated up to " + askedAt[0] + " before it asked"))
            .then(() -> t.check(found[0], "no path from the bottom of the water"))
            .succeed();
    }

    /** A mob a mod made by extending another mod's mob, with no AI of its own. */
    static final class TestGazelleVariant extends EntityTestGazelle {

        TestGazelleVariant(World world) {
            super(world);
        }
    }

    @GameTest(timeout = 100, description = "a subclass of a mod's own mob gets that mob's behaviour")
    public static void ownMobsSubclassesGetItsBehaviour(TestContext t) {
        t.player("Watcher", 0, 12)
            .gameMode(WorldSettings.GameType.CREATIVE);
        EntityTestGazelle variant = t.spawn(TestGazelleVariant::new, 0, 0);
        t.sequence()
            .waitTicks(5)
            .then(
                () -> t.check(
                    Hosts.brainOf(variant) != null && Hosts.brainOf(variant)
                        .behavior() == EntityTestGazelle.BEHAVIOR,
                    "the variant doesn't run the gazelle's behaviour"))
            .succeed();
    }

    @GameTest(timeout = 300, description = "a zombie on a modern-style LeapAtTargetGoal leaps at a player 3 blocks off")
    public static void leapsAtTarget(TestContext t) {
        EntityZombie zombie = t.spawn(EntityZombie::new, -3, 0);
        TestPlayer player = t.player("Victim", 0, 0)
            .undying();
        double[] highest = { 0 };
        t.always("tracking", () -> {
            highest[0] = Math.max(highest[0], zombie.posY - t.y(0));
            return true;
        });
        t.sequence()
            .then(() -> {
                zombie.setAttackTarget(player.entity());
                Hosts.drive(
                    zombie,
                    Behavior.<EntityZombie>builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityZombie>goalSelector()
                                .add(1, "leap", p -> new LeapAtTargetGoal<>(p, NAV, 0.4F))
                                .build(),
                            ModernGoals.controls()))
                        .build());
            })
            .waitUntil("the zombie leaps", () -> highest[0] > 0.5D, 200)
            .succeed();
    }

    @GameTest(
        timeout = 300,
        description = "another mob sends a gazelle somewhere through its controls and it walks there")
    public static void outsidersSteerThroughTheControls(TestContext t) {
        t.player("Watcher", 0, 12)
            .gameMode(WorldSettings.GameType.CREATIVE);
        EntityTestGazelle gazelle = t.spawn(EntityTestGazelle::new, -8, 0);
        t.turnOff(gazelle, "wander");
        t.sequence()
            .waitUntil("its controls are up", () -> Controls.of(gazelle) != null, 20)
            .then(
                () -> t.check(
                    Controls.of(gazelle)
                        .navigation()
                        .moveTo(t.x(8), t.y(0), t.z(0), 1.0D),
                    "it finds no path"))
            .waitUntil("it gets there", () -> gazelle.getDistanceSq(t.x(8), t.y(0), t.z(0)) < 2.0D, 250)
            .succeed();
    }

    @GameTest(
        timeout = 300,
        description = "modern look goals turn a head at the mob's own head rate and limit, as getHeadRotSpeed sets")
    public static void lookGoalsKeepTheMobsHeadRate(TestContext t) {
        EntityPig pig = t.spawn(EntityPig::new, 0, 0);
        TestPlayer player = t.player("Watched", 4, 0)
            .gameMode(WorldSettings.GameType.CREATIVE);
        Behavior<EntityPig> behavior = Behavior.builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityPig>goalSelector()
                    .add(8, "lookAtPlayer", p -> new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 8.0F, 1.0F))
                    .build(),
                ModernGoals.controls()))
            .walk(WalkProfile.NATURAL.withHead(4f, 40f, 50f))
            .build();
        float[] last = new float[1];
        boolean[] turned = new boolean[1];
        t.always("its head turns at most 4 degrees a tick and 50 off its body", () -> {
            float step = Math.abs(Angles.difference(last[0], pig.rotationYawHead));
            last[0] = pig.rotationYawHead;
            if (step > 1f) turned[0] = true;
            return step <= 4.01f && Math.abs(Angles.difference(pig.rotationYaw, pig.rotationYawHead)) <= 50.01f;
        });
        t.sequence()
            .then(() -> {
                Hosts.drive(pig, behavior);
                last[0] = pig.rotationYawHead;
            })
            .waitTicks(10)
            .then(
                () -> player.entity()
                    .setPositionAndUpdate(t.x(0), t.y(0), t.z(-4)))
            .waitTicks(40)
            .then(
                () -> player.entity()
                    .setPositionAndUpdate(t.x(-4), t.y(0), t.z(0)))
            .waitTicks(40)
            .then(() -> t.check(turned[0], "its head never turned"))
            .succeed();
    }

    @GameTest(timeout = 200, description = "a walker launched with a heading turns toward it at its own rate")
    public static void walkersTurnTowardALaunchHeading(TestContext t) {
        t.player("Watcher", 0, 12)
            .gameMode(WorldSettings.GameType.CREATIVE);
        EntityTestGazelle gazelle = t.spawn(EntityTestGazelle::new, 0, 0);
        t.turnOff(gazelle, "wander");
        float[] last = { gazelle.rotationYaw };
        t.always("it never snaps round", () -> {
            float step = Math.abs(Angles.difference(last[0], gazelle.rotationYaw));
            last[0] = gazelle.rotationYaw;
            return step < 45f;
        });
        float heading = Angles.wrap(gazelle.rotationYaw + 150f);
        t.sequence()
            .waitUntil("its controls are up", () -> Controls.of(gazelle) != null, 20)
            .waitUntil("it faces the heading", () -> {
                Controls.of(gazelle)
                    .move()
                    .launch(0, gazelle.motionY, 0, heading);
                return Math.abs(Angles.difference(gazelle.rotationYaw, heading)) < 1f;
            }, 120)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a spider sent onto a wall's top walks into the wall and climbs it")
    public static void wallClimbersClimbTheWallsOnTheirPath(TestContext t) {
        t.player("Watcher", 0, -12)
            .gameMode(WorldSettings.GameType.CREATIVE);
        t.fill(3, 0, -4, 4, 3, 4, Blocks.stone);
        EntitySpider spider = t.spawn(EntitySpider::new, -2, 0);
        t.sequence()
            .then(
                () -> Hosts.drive(
                    spider,
                    Behavior.<EntitySpider>builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntitySpider>goalSelector()
                                // Any goal brings up the controls, with its navigation.
                                .add(
                                    1,
                                    "lookAround",
                                    p -> new LookGoals.RandomLookAround<>(
                                        p,
                                        NavProfile.of(
                                            Ground.walker()
                                                .climbing(false, true))))
                                .build(),
                            ModernGoals.controls()))
                        .build()))
            .waitUntil("its controls are up", () -> Controls.of(spider) != null, 20)
            .then(
                () -> t.check(
                    Controls.of(spider)
                        .navigation()
                        .moveTo(t.x(4), t.y(4), t.z(0), 1.0D),
                    "it finds no path"))
            .waitUntil("it gets on top", () -> spider.boundingBox.minY > t.y(4) - 0.1 && spider.onGround, 250)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a gazelle whose NBT is read again still steers through its controls")
    public static void goalsSteerAfterTheirMobIsReread(TestContext t) {
        t.player("Watcher", 0, 12)
            .gameMode(WorldSettings.GameType.CREATIVE);
        EntityTestGazelle gazelle = t.spawn(EntityTestGazelle::new, -8, 0);
        t.turnOff(gazelle, "wander");
        t.sequence()
            .waitUntil("its controls are up", () -> Controls.of(gazelle) != null, 20)
            .then(() -> {
                net.minecraft.nbt.NBTTagCompound tag = new net.minecraft.nbt.NBTTagCompound();
                gazelle.writeEntityToNBT(tag);
                gazelle.readEntityFromNBT(tag);
            })
            .waitUntil("its controls come back", () -> Controls.of(gazelle) != null, 20)
            .then(
                () -> t.check(
                    Controls.of(gazelle)
                        .navigation()
                        .moveTo(t.x(8), t.y(0), t.z(0), 1.0D),
                    "it finds no path"))
            .waitUntil("it gets there", () -> gazelle.getDistanceSq(t.x(8), t.y(0), t.z(0)) < 2.0D, 250)
            .succeed();
    }

    @GameTest(timeout = 200, description = "a modern target goal leaves a player in its search box but past its range")
    public static void targetsOnlyWithinRange(TestContext t) {
        // Diagonally 3.7 blocks off: inside the box the search looks in, outside the 3-block range.
        TestPlayer player = t.player("Victim", 2.6, 2.6)
            .undying();
        EntityPig pig = t.spawn(EntityPig::new, 0, 0);
        t.always("it never targets the player out of range", () -> pig.getAttackTarget() != player.entity());
        t.sequence()
            .then(
                () -> Hosts.drive(
                    pig,
                    Behavior.<EntityPig>builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityPig>targetSelector()
                                .add(
                                    1,
                                    "nearestPlayer",
                                    p -> new TargetGoals.NearestAttackable<EntityPig, EntityPlayer>(
                                        p,
                                        NAV,
                                        EntityPlayer.class,
                                        0,
                                        false,
                                        target -> true) {

                                        @Override
                                        protected double getFollowDistance() {
                                            return 3.0D;
                                        }
                                    })
                                .build(),
                            ModernGoals.controls()))
                        .build()))
            .waitTicks(100)
            .succeed();
    }

    @GameTest(timeout = 60, description = "only matching prey needs a reach check")
    public static void filterBeforeReach(TestContext t) {
        TestPlayer ignored = t.player("Ignored", 2, 0)
            .undying();
        TestPlayer prey = t.player("Prey", -6, 0)
            .undying();
        EntityPig pig = t.spawn(EntityPig::new, 0, 0);
        int[] unnecessaryChecks = { 0 };
        t.sequence()
            .then(
                () -> Hosts.drive(
                    pig,
                    Behavior.<EntityPig>builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityPig>targetSelector()
                                .add(
                                    1,
                                    "prey",
                                    p -> new TargetGoals.NearestAttackable<EntityPig, EntityPlayer>(
                                        p,
                                        NAV,
                                        EntityPlayer.class,
                                        0,
                                        false,
                                        true,
                                        player -> player == prey.entity()) {

                                        @Override
                                        protected boolean canAttack(EntityLivingBase target) {
                                            if (target == ignored.entity()) unnecessaryChecks[0]++;
                                            return super.canAttack(target);
                                        }
                                    })
                                .build(),
                            ModernGoals.controls()))
                        .build()))
            .waitUntil("it chooses the matching player", () -> pig.getAttackTarget() == prey.entity(), 40)
            .then(() -> t.check(unnecessaryChecks[0] == 0, "reach checks on excluded player: " + unnecessaryChecks[0]))
            .succeed();
    }

    @GameTest(timeout = 60, description = "a reachable player cannot make a closer sealed-in player reachable")
    public static void reachIsPerTarget(TestContext t) {
        // Enclose the nearer player beyond the 1.5-block tolerance for a partial path.
        t.fill(3, 0, -2, 7, 4, 2, Blocks.stone);
        t.fill(5, 0, 0, 5, 2, 0, Blocks.air);
        TestPlayer outside = t.player("Outside", -9, 0)
            .undying();
        TestPlayer inside = t.player("Inside", 5, 0)
            .undying();
        EntityPig pig = t.spawn(EntityPig::new, 0, 0);
        t.always("it never borrows the other player's path", () -> pig.getAttackTarget() != inside.entity());
        t.sequence()
            .then(
                () -> Hosts.drive(
                    pig,
                    Behavior.<EntityPig>builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityPig>targetSelector()
                                .add(
                                    1,
                                    "nearestPlayer",
                                    p -> new TargetGoals.NearestAttackable<>(
                                        p,
                                        NAV,
                                        EntityPlayer.class,
                                        0,
                                        false,
                                        true,
                                        target -> true))
                                .build(),
                            ModernGoals.controls()))
                        .build()))
            .waitUntil("it picks the reachable player", () -> pig.getAttackTarget() == outside.entity(), 40)
            .succeed();
    }

    @GameTest(
        timeout = 200,
        description = "a giant on a modern target goal that must reach its target targets a player off a block's middle")
    public static void wideBodiesReachTargetsOffCentre(TestContext t) {
        // Four blocks wide: its path ends with its middle on the block corner nearest the player, 0.3 blocks off
        // each way, and its footprint's corner 2 blocks back.
        TestPlayer player = t.player("Victim", 0.3, 0.3)
            .undying();
        EntityGiantZombie giant = t.spawn(EntityGiantZombie::new, 6, 0);
        t.sequence()
            .then(
                () -> Hosts.drive(
                    giant,
                    Behavior
                        .<EntityGiantZombie>builder(
                            Nodes.parallel(
                                "ai",
                                ModernGoals.<EntityGiantZombie>targetSelector()
                                    .add(
                                        1,
                                        "nearestPlayer",
                                        p -> new TargetGoals.NearestAttackable<>(
                                            p,
                                            NAV,
                                            EntityPlayer.class,
                                            0,
                                            false,
                                            true,
                                            target -> true))
                                    .build(),
                                ModernGoals.controls()))
                        .build()))
            .waitUntil("it targets the player", () -> giant.getAttackTarget() == player.entity(), 150)
            .succeed();
    }

    /**
     * Modern's ground move control drives a walker on toward a wanted position until it is all but there; a goal that
     * steers by wanted positions alone, as a breath-air fallback does, ends on the point, not a body's width short.
     */
    @GameTest(timeout = 200, description = "a walker steered only by wanted positions walks onto the point")
    public static void walkersReachWantedPositions(TestContext t) {
        t.player("Watcher", 0, 12)
            .gameMode(WorldSettings.GameType.CREATIVE);
        EntityTestGazelle gazelle = t.spawn(EntityTestGazelle::new, 0, 0);
        t.turnOff(gazelle, "wander");
        double x = t.x(6), z = t.z(0);
        double[] closest = { Double.MAX_VALUE };
        t.sequence()
            .waitUntil("its controls are up", () -> Controls.of(gazelle) != null, 20)
            .waitUntil("it has walked on and stopped", () -> {
                Controls.of(gazelle)
                    .move()
                    .setWantedPosition(x, t.y(0), z, 1.0D);
                double distance = Math.hypot(gazelle.posX - x, gazelle.posZ - z);
                closest[0] = Math.min(closest[0], distance);
                return gazelle.ticksExisted > 120;
            }, 150)
            .then(() -> t.check(closest[0] < 0.5, "it stopped " + closest[0] + " from the point"))
            .succeed();
    }

    /** A body shoved back off its path's last node, as by a crowd or a current, hasn't got there. */
    @GameTest(timeout = 200, description = "a walker pushed back from the point it is going to doesn't count as there")
    public static void shovedWalkersHaveNotArrived(TestContext t) {
        t.player("Watcher", 0, 12)
            .gameMode(WorldSettings.GameType.CREATIVE);
        EntityTestGazelle gazelle = t.spawn(EntityTestGazelle::new, 0, 0);
        t.turnOff(gazelle, "wander");
        double x = t.x(2), z = t.z(0);
        int[] pushed = new int[1];
        t.sequence()
            .waitUntil("its controls are up", () -> Controls.of(gazelle) != null, 20)
            .then(
                () -> Controls.of(gazelle)
                    .navigation()
                    .moveTo(x, t.y(0), z, 0.6D))
            .waitUntil("it is pushed back for three seconds", () -> {
                if (Math.hypot(gazelle.posX - x, gazelle.posZ - z) < 1.4) gazelle.motionX = -0.2;
                t.check(
                    !Controls.of(gazelle)
                        .navigation()
                        .isDone() || Math.hypot(gazelle.posX - x, gazelle.posZ - z) < 0.6,
                    "it counted as there " + Math.hypot(gazelle.posX - x, gazelle.posZ - z) + " away");
                return ++pushed[0] >= 60;
            }, 80)
            .succeed();
    }
}
