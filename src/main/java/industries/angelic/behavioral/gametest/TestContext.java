package industries.angelic.behavioral.gametest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import industries.angelic.behavioral.core.decide.ActivitySelector;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.host.Replacements;

/**
 * What a game test works with: an arena, the entities and test players it spawns, and a sequence of steps.
 *
 * <p>
 * Coordinates are relative to the arena's centre. {@code dy = 0} is the first layer of air above the floor, so the
 * floor itself is {@code dy = -1}. Entities spawn standing on the floor.
 */
public final class TestContext {

    private final String name;
    private final WorldServer world;
    private final int originX;
    private final int originY;
    private final int originZ;
    private final List<Entity> spawned = new ArrayList<>();
    private final List<TestPlayer> players = new ArrayList<>();
    private final List<Check> checks = new ArrayList<>();
    private final List<Runnable> restores = new ArrayList<>();
    private boolean recordsTraces = true;
    private final List<Parity> parities = new ArrayList<>();
    private Sequence sequence;
    private long ticks;

    TestContext(String name, WorldServer world, int originX, int originY, int originZ) {
        this.name = name;
        this.world = world;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
    }

    public String name() {
        return name;
    }

    public WorldServer world() {
        return world;
    }

    /** Ticks since the test started. */
    public long tick() {
        return ticks;
    }

    public double x(double dx) {
        return originX + 0.5 + dx;
    }

    public double y(double dy) {
        return originY + dy;
    }

    public double z(double dz) {
        return originZ + 0.5 + dz;
    }

    public void setBlock(int dx, int dy, int dz, Block block) {
        world.setBlock(originX + dx, originY + dy, originZ + dz, block);
    }

    /** Fills the box between two corners, inclusive. */
    public void fill(int dx1, int dy1, int dz1, int dx2, int dy2, int dz2, Block block) {
        for (int x = Math.min(dx1, dx2); x <= Math.max(dx1, dx2); x++) {
            for (int y = Math.min(dy1, dy2); y <= Math.max(dy1, dy2); y++) {
                for (int z = Math.min(dz1, dz2); z <= Math.max(dz1, dz2); z++) {
                    setBlock(x, y, z, block);
                }
            }
        }
    }

    /**
     * Spawns an entity on the floor, kept from despawning. A brain-driven entity starts recording its trace for
     * failure reports.
     */
    public <E extends EntityLiving> E spawn(Function<World, E> factory, double dx, double dz) {
        return spawn(factory, dx, dz, false);
    }

    /** Spawns an entity that keeps its vanilla AI even if its class is replaced, to compare the two. */
    public <E extends EntityLiving> E spawnVanilla(Function<World, E> factory, double dx, double dz) {
        return spawn(factory, dx, dz, true);
    }

    /** Spawns an entity {@code dy} blocks above the floor, e.g. a flyer or a swimmer; vanilla AI if asked. */
    public <E extends EntityLiving> E spawnAt(Function<World, E> factory, double dx, double dy, double dz,
        boolean vanilla) {
        return spawn(factory, dx, dy, dz, vanilla);
    }

    /** Mobs spawned from now on keep no trace, which costs about as much as a calm mob's brain. */
    void withoutTraces() {
        recordsTraces = false;
    }

    private <E extends EntityLiving> E spawn(Function<World, E> factory, double dx, double dz, boolean vanilla) {
        return spawn(factory, dx, 0, dz, vanilla);
    }

    private <E extends EntityLiving> E spawn(Function<World, E> factory, double dx, double dy, double dz,
        boolean vanilla) {
        E entity = factory.apply(world);
        entity.setLocationAndAngles(x(dx), y(dy), z(dz), 0f, 0f);
        entity.func_110163_bv();
        if (vanilla) {
            Hosts.keepVanilla(entity);
        }
        int first = world.loadedEntityList.size();
        if (!world.spawnEntityInWorld(entity)) {
            entity = substitute(entity, first);
            entity.func_110163_bv();
            if (vanilla) Hosts.keepVanilla(entity);
        }
        Brain<?> brain = Hosts.brainOf(entity);
        if (brain != null && recordsTraces) {
            brain.startRecording();
        }
        spawned.add(entity);
        return entity;
    }

    // Join listeners may synchronously replace a mob. Only accept a new, compatible
    // entity at the requested spot. A rejected spawn must fail before the first tick.
    @SuppressWarnings("unchecked")
    private <E extends EntityLiving> E substitute(E original, int first) {
        for (int i = first; i < world.loadedEntityList.size(); i++) {
            Object other = world.loadedEntityList.get(i);
            if (original.getClass()
                .isInstance(other) && other != original) {
                E candidate = (E) other;
                if (candidate.isEntityAlive() && candidate.getDistanceSqToEntity(original) < 1e-6) return candidate;
            }
        }
        throw new GameTestFailure(
            "Spawn rejected for " + original.getClass()
                .getName());
    }

    /** A scripted survival player standing on the floor. */
    public TestPlayer player(String playerName, double dx, double dz) {
        TestPlayer player = TestPlayer.spawn(world, playerName, x(dx), originY, z(dz));
        players.add(player);
        return player;
    }

    public Brain<?> brain(Entity entity) {
        Brain<?> brain = Hosts.brainOf(entity);
        if (brain == null) {
            throw new GameTestFailure(entity + " has no brain");
        }
        return brain;
    }

    /**
     * What the entity is doing: the running activity of its innermost running selector, e.g. {@code headbutt}, or a
     * reflex while one runs. Empty when nothing runs.
     */
    public String activity(Entity entity) {
        List<ActivitySelector.View> running = brain(entity).selectors(true);
        for (int i = running.size() - 1; i >= 0; i--) {
            ActivitySelector.View view = running.get(i);
            if (view.current >= 0) {
                return view.options.get(view.current).name;
            }
        }
        return "";
    }

    /** Whether the entity's memory has an entry named {@code key}. */
    public boolean remembers(Entity entity, String key) {
        return brain(entity).agent()
            .memory()
            .findKey(key) != null;
    }

    /** Turns levels of detail on for this test; the runner turns them off for every other test. */
    public void levelsOfDetail() {
        industries.angelic.behavioral.entity.Detail.enabled = true;
    }

    /** Turns an activity off for this entity, if it is on. */
    public void turnOff(Entity entity, String activity) {
        Brain<?> brain = brain(entity);
        if (!brain.disabledActivities()
            .contains(activity)) {
            brain.toggleActivity(activity);
        }
    }

    /** Turns a replacement on for this test only; it goes back to what it was when the test ends. */
    public void replace(String replacement) {
        Replacements.Replacement<?> r = Replacements.named(replacement);
        if (r == null) {
            throw new GameTestFailure("No replacement named " + replacement);
        }
        boolean was = r.isEnabled();
        r.setEnabled(true);
        restores.add(() -> r.setEnabled(was));
    }

    /** Runs when the test ends, pass or fail, e.g. to remove a file it wrote. */
    public void onEnd(Runnable cleanup) {
        restores.add(cleanup);
    }

    /** Collects a measurement from vanilla and replaced mobs, to compare at the end; see {@link Parity}. */
    public Parity parity(String metric) {
        Parity parity = new Parity(name + " " + metric);
        parities.add(parity);
        return parity;
    }

    List<Parity> parities() {
        return Collections.unmodifiableList(parities);
    }

    /** Undoes what the test changed outside the arena. */
    void restore() {
        for (Runnable restore : restores) {
            restore.run();
        }
        restores.clear();
    }

    /**
     * Walls the arena into parallel lanes along x, so several trials run at once without seeing each other. Lane
     * {@code i} is centred at {@code dz = lanes(...)[i]}, 5 blocks wide and {@code 2 * halfLength + 1} long, with
     * walls 3 blocks high.
     */
    public int[] lanes(int count, int halfLength) {
        int[] centres = new int[count];
        int first = -3 * (count - 1);
        for (int i = 0; i < count; i++) {
            centres[i] = first + 6 * i;
        }
        Block wall = net.minecraft.init.Blocks.stonebrick;
        for (int i = 0; i <= count; i++) {
            int z = first - 3 + 6 * i;
            fill(-halfLength - 1, 0, z, halfLength + 1, 2, z, wall);
        }
        fill(-halfLength - 1, 0, first - 3, -halfLength - 1, 2, first - 3 + 6 * count, wall);
        fill(halfLength + 1, 0, first - 3, halfLength + 1, 2, first - 3 + 6 * count, wall);
        return centres;
    }

    /** Fails the test unless {@code condition} holds. */
    public void check(boolean condition, String message) {
        if (!condition) {
            throw new GameTestFailure(message);
        }
    }

    public void fail(String message) {
        throw new GameTestFailure(message);
    }

    /** Checked every tick for the whole test; the test fails the first time it doesn't hold. */
    public void always(String what, BooleanSupplier condition) {
        checks.add(new Check(what, condition));
    }

    /** The test's steps. A test has exactly one sequence, which must end with {@link Sequence#succeed()}. */
    public Sequence sequence() {
        if (sequence != null) {
            throw new IllegalStateException("A test has one sequence");
        }
        sequence = new Sequence();
        return sequence;
    }

    List<Entity> spawned() {
        return Collections.unmodifiableList(spawned);
    }

    List<TestPlayer> players() {
        return Collections.unmodifiableList(players);
    }

    Sequence currentSequence() {
        return sequence;
    }

    /** Advances one tick; returns true once the sequence succeeded. */
    boolean advance() {
        ticks++;
        for (TestPlayer player : players) {
            player.tick();
        }
        for (Check check : checks) {
            if (!check.condition.getAsBoolean()) {
                throw new GameTestFailure("no longer true: " + check.what);
            }
        }
        return sequence.advance(ticks);
    }

    private static final class Check {

        final String what;
        final BooleanSupplier condition;

        Check(String what, BooleanSupplier condition) {
            this.what = what;
            this.condition = condition;
        }
    }

    /**
     * Steps run in order. Waits and conditions take ticks; actions run at once, so several can run in one tick. A
     * condition can have its own deadline.
     */
    public static final class Sequence {

        private final List<Step> steps = new ArrayList<>();
        private int index;
        private long stepStartedAt = -1;
        private boolean complete;

        public Sequence waitTicks(int ticks) {
            steps.add(new Step("waiting " + ticks + " ticks", null, null, ticks, false));
            return this;
        }

        public Sequence then(Runnable action) {
            steps.add(new Step("an action", action, null, 0, false));
            return this;
        }

        public Sequence waitUntil(String what, BooleanSupplier condition) {
            return waitUntil(what, condition, 0);
        }

        /** Fails if {@code condition} doesn't hold within {@code withinTicks}; 0 means only the test's timeout. */
        public Sequence waitUntil(String what, BooleanSupplier condition, int withinTicks) {
            steps.add(new Step(what, null, condition, withinTicks, false));
            return this;
        }

        public void succeed() {
            steps.add(new Step("success", null, null, 0, true));
        }

        /** What the sequence is waiting for, for timeout messages. */
        String waitingFor() {
            return index < steps.size() ? steps.get(index).what : "nothing";
        }

        boolean advance(long now) {
            while (index < steps.size()) {
                Step step = steps.get(index);
                if (stepStartedAt < 0) {
                    stepStartedAt = now;
                }
                long waited = now - stepStartedAt;
                if (step.succeed) {
                    complete = true;
                    return true;
                } else if (step.action != null) {
                    step.action.run();
                } else if (step.condition != null) {
                    if (!step.condition.getAsBoolean()) {
                        if (step.ticks > 0 && waited >= step.ticks) {
                            throw new GameTestFailure("not within " + step.ticks + " ticks: " + step.what);
                        }
                        return false;
                    }
                } else if (waited < step.ticks) {
                    return false;
                }
                index++;
                stepStartedAt = -1;
            }
            if (!complete) {
                throw new GameTestFailure("the sequence ended without succeed()");
            }
            return true;
        }

        private static final class Step {

            final String what;
            final Runnable action;
            final BooleanSupplier condition;
            final int ticks;
            final boolean succeed;

            Step(String what, Runnable action, BooleanSupplier condition, int ticks, boolean succeed) {
                this.what = what;
                this.action = action;
                this.condition = condition;
                this.ticks = ticks;
                this.succeed = succeed;
            }
        }
    }
}
