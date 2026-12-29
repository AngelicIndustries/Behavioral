package industries.angelic.behavioral.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;

import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.Sensor;
import industries.angelic.behavioral.core.channel.ChannelSink;
import industries.angelic.behavioral.core.decide.ActivitySelector;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.node.StateMachine;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.core.trace.SwitchableTrace;
import industries.angelic.behavioral.core.trace.TraceRecord;
import industries.angelic.behavioral.core.trace.TraceRecorder;
import industries.angelic.behavioral.core.trace.TraceSummary;
import industries.angelic.behavioral.entity.body.BodyClearance;
import industries.angelic.behavioral.entity.body.ClearanceMotor;
import industries.angelic.behavioral.network.Network;
import industries.angelic.behavioral.network.TraceLinesMessage;

/**
 * Runs a {@link Behavior} on one server-side entity. It binds the walker channels, checks that nothing else writes
 * the body between ticks, saves persisted memory, and streams its trace to a watching player. It only needs an
 * {@link EntityLiving}, not a particular base class.
 */
public final class Brain<E extends EntityLiving> {

    private static final String NBT_KEY = "BehavioralMemory";
    /** A minute of history, enough to dump after trying something by hand. */
    private static final int RECORD_CAPACITY = 1200;
    private static final int LOGGED_FOREIGN_WRITES = 5;
    private static final int MAX_QUEUED_EVENTS = 32;
    private static final Map<UUID, Brain<?>> WATCHED_BY = new HashMap<>();

    private final E entity;
    private final Behavior<E> behavior;
    private final SwitchableTrace trace = new SwitchableTrace();
    private final Agent<E> agent;
    private final Motor motor;
    private final Deque<Object> events = new ArrayDeque<>();

    private TraceRecorder recorder;
    private EntityPlayerMP watcher;
    private boolean failed;
    private int foreignWrites;

    private long costNanos;
    private long peakNanos;
    private long peakTick;
    private boolean hasCommitted;
    /** The mob's own mechanics turned it when the brain last committed, so the next check is skipped. */
    private boolean mobTurnedIt;
    private float committedYaw;
    private float committedHeadYaw;
    private float committedPitch;
    private Detail detail = Detail.FULL;
    private long nextDetailCheck;

    public Brain(E entity, Behavior<E> behavior) {
        this.entity = entity;
        this.behavior = behavior;
        this.agent = new Agent<>(
            entity,
            behavior.tree(),
            entity.getRNG()
                .nextLong(),
            trace);
        Motor own = behavior.createMotor(entity);
        BodyClearance<E> clearance = behavior.clearance();
        this.motor = clearance != null && clearance.guards(BodyClearance.Guard.TURNS)
            ? new ClearanceMotor<>(entity, own, clearance)
            : own;
        agent.actuation()
            .bind(Walker.MOVE, motor);
        ChannelSink<Look> head = behavior.headAlongBody() ? look -> entity.rotationYawHead = entity.rotationYaw
            : new LookController<>(entity, behavior.walk(), clearance);
        agent.actuation()
            .bind(Walker.LOOK, behavior.ownHelpers() ? new OwnHelpers.Looks(entity, behavior, head) : head);
        for (Behavior.Binding<E, ?> binding : behavior.channels()) {
            bind(binding);
        }
        Leash<E> leash = new Leash<>(entity, motor);
        agent.addOverride(leash::request);
        agent.addSensor(ownershipCheck());
        agent.addSensor(this::perceive);
        for (Sensor<E> sensor : behavior.sensors()) {
            agent.addSensor(sensor);
        }
    }

    private <R> void bind(Behavior.Binding<E, R> binding) {
        agent.actuation()
            .bind(binding.channel(), binding.createSink(entity));
    }

    public E entity() {
        return entity;
    }

    public Behavior<E> behavior() {
        return behavior;
    }

    public Agent<E> agent() {
        return agent;
    }

    /** True once the behaviour threw; the brain stays off until the entity reloads. */
    public boolean hasFailed() {
        return failed;
    }

    /** How often a body field changed outside its channel. Should stay zero. */
    public int foreignWrites() {
        return foreignWrites;
    }

    public void tick() {
        if (failed) {
            return;
        }
        if (!thinksNow()) {
            if (detail != Detail.DORMANT) {
                checkOwnership();
                // Steering on as last decided, without repeating a launch or a hop.
                agent.actuation()
                    .recommit(Walker.MOVE, move -> move.isLaunch() ? null : move.withoutJump());
                agent.actuation()
                    .recommit(Walker.LOOK, look -> look);
                noteCommitted();
            }
            return;
        }
        long started = System.nanoTime();
        try {
            agent.tick();
        } catch (RuntimeException e) {
            fail(e);
            return;
        }
        long spent = System.nanoTime() - started;
        Detail.spent(spent);
        // A smoothed cost, so a single slow path search doesn't hide the usual one.
        costNanos = costNanos == 0 ? spent : costNanos + (spent - costNanos) / 32;
        if (spent > peakNanos) {
            peakNanos = spent;
            peakTick = agent.currentTick();
        }
        noteCommitted();
        publish();
        if (detail == Detail.DORMANT) {
            // Thinking once a second, it would walk blind on what it decided until the next thought.
            rest();
        }
    }

    /** Remembers how the channels left the body, so the next tick can tell whether anything else changed it. */
    private void noteCommitted() {
        hasCommitted = true;
        mobTurnedIt = behavior.ownsRotation(entity);
        committedYaw = entity.rotationYaw;
        committedHeadYaw = entity.rotationYawHead;
        committedPitch = entity.rotationPitch;
    }

    /**
     * Wing clearance can shorten a motor turn during travel, after the channels have committed.
     * Follow only the fields that clearance changed from the brain's own heading.
     */
    public void noteClippedTurn(float previousYaw, float previousHeadYaw) {
        if (!hasCommitted) return;
        if (previousYaw != entity.rotationYaw && Math.abs(Angles.difference(committedYaw, previousYaw)) < 1e-3f)
            committedYaw = entity.rotationYaw;
        if (previousHeadYaw != entity.rotationYawHead
            && Math.abs(Angles.difference(committedHeadYaw, previousHeadYaw)) < 1e-3f)
            committedHeadYaw = entity.rotationYawHead;
    }

    /** How often the brain thinks now. */
    public Detail detail() {
        return detail;
    }

    /**
     * Whether the brain thinks this tick, by its {@link Detail}. Between thoughts its motor and look controller get
     * their last requests again; a dormant brain clears its body's inputs instead, so its mob stands still.
     */
    private boolean thinksNow() {
        if (!Detail.enabled || behavior.fullDetail()
            || hasPendingEvents()
            || Detail.bound(entity)
            || Detail.load() == 1 && Detail.fighting(entity)) {
            detail = Detail.FULL;
            nextDetailCheck = 0;
            return true;
        }
        long now = entity.worldObj.getTotalWorldTime();
        if (now >= nextDetailCheck || detail == Detail.DORMANT && Detail.fighting(entity)) {
            Detail was = detail;
            detail = Detail.byDistance(entity);
            if (detail == Detail.DORMANT && Detail.fighting(entity)) detail = Detail.FAR;
            // Check on the mob's next dormant update. Otherwise the first update can miss
            // the deadline and leave it asleep for almost two seconds after a player arrives.
            nextDetailCheck = Detail.DORMANT.nextUpdate(entity, now);
            if (detail == Detail.DORMANT && was != Detail.DORMANT) {
                rest();
            }
        }
        return detail.due(entity);
    }

    boolean hasPendingEvents() {
        return !events.isEmpty();
    }

    /** Queues an event, such as {@link Hurt}, for the event senses at the start of the next tick. */
    public void post(Object event) {
        if (events.size() < MAX_QUEUED_EVENTS) {
            events.add(event);
        }
    }

    /**
     * Hands queued events to the event senses, then forgets remembered entities that died, unloaded or left this world,
     * so no behaviour chases a stale reference.
     */
    private void perceive(Agent<E> a) {
        while (!events.isEmpty()) {
            Object event = events.poll();
            for (EventSense<E> sense : behavior.eventSenses()) {
                sense.sense(a, event);
            }
        }
        a.memory()
            .removeIf(
                value -> value instanceof Entity
                    && (((Entity) value).worldObj != entity.worldObj || !Senses.present((Entity) value)));
    }

    /** Clears the walking inputs without running the behaviour, e.g. while NoAI is set. */
    public void rest() {
        motor.rest();
        hasCommitted = false;
    }

    /** Whether a damage filter stops this blow; if so the brain hears of it as a {@link DamageFilters.Blocked}. */
    public boolean blocksDamage(net.minecraft.util.DamageSource source, float amount) {
        if (failed) {
            return false;
        }
        for (DamageFilter<E> filter : behavior.damageFilters()) {
            if (filter.blocks(agent, source, amount)) {
                post(new DamageFilters.Blocked(source, amount));
                return true;
            }
        }
        return false;
    }

    /** The mob died: run the behaviour's death hooks, then halt. */
    public void died() {
        if (!failed) {
            for (java.util.function.Consumer<Agent<E>> hook : behavior.deathHooks()) {
                try {
                    hook.accept(agent);
                } catch (RuntimeException e) {
                    Behavioral.LOG.error("A death hook of {} failed", entity, e);
                }
            }
        }
        halt("death");
    }

    public void halt(String reason) {
        if (!failed) {
            agent.halt(reason);
        }
        events.clear();
        hasCommitted = false;
    }

    public void writeToNBT(NBTTagCompound entityTag) {
        NBTTagCompound memoryTag = new NBTTagCompound();
        agent.memory()
            .forEachPersisted((key, value) -> {
                try {
                    MemoryCodec.write(memoryTag, key, value);
                } catch (IllegalArgumentException e) {
                    Behavioral.LOG.error("Couldn't save memory {} of {}", key, entity, e);
                }
            });
        entityTag.setTag(NBT_KEY, memoryTag);
    }

    public void readFromNBT(NBTTagCompound entityTag) {
        agent.reset("loaded from NBT");
        hasCommitted = false;
        if (!entityTag.hasKey(NBT_KEY)) {
            return;
        }
        NBTTagCompound memoryTag = entityTag.getCompoundTag(NBT_KEY);
        for (Key<?> key : behavior.persisted()) {
            readEntry(memoryTag, key);
        }
        readEntry(memoryTag, ActivitySelector.DISABLED);
    }

    /** Reads one saved entry; one that can't be read is dropped with a warning, never failing the load. */
    private void readEntry(NBTTagCompound memoryTag, Key<?> key) {
        String dropped;
        try {
            dropped = MemoryCodec.read(memoryTag, key, agent.memory());
        } catch (RuntimeException e) {
            dropped = e.toString();
        }
        if (dropped != null) {
            Behavioral.LOG.warn("Dropped saved memory {} of {}: {}", key, entity, dropped);
        }
    }

    /** Every activity in the tree, in tree order, including those of selectors that aren't running. */
    public List<String> activityNames() {
        Set<String> names = new LinkedHashSet<>();
        for (ActivitySelector.View view : selectors(false)) {
            for (ActivitySelector.Option option : view.options) {
                names.add(option.name);
            }
        }
        return new ArrayList<>(names);
    }

    /** The selectors in the tree, outermost first; only the running ones if {@code runningOnly}. */
    public List<ActivitySelector.View> selectors(boolean runningOnly) {
        List<ActivitySelector.View> views = new ArrayList<>();
        collectSelectors(agent.rootTask(), runningOnly, views);
        return views;
    }

    private void collectSelectors(Task<E> task, boolean runningOnly, List<ActivitySelector.View> views) {
        if (runningOnly && !task.isRunning()) {
            return;
        }
        if (task instanceof ActivitySelector.Inspectable) {
            views.add(((ActivitySelector.Inspectable) task).view(agent.currentTick()));
        }
        for (Task<E> child : task.children()) {
            collectSelectors(child, runningOnly, views);
        }
    }

    /** The running state machines as {path, state, ticks in state}. */
    public List<String[]> runningMachines() {
        List<String[]> machines = new ArrayList<>();
        collectMachines(agent.rootTask(), machines);
        return machines;
    }

    private void collectMachines(Task<E> task, List<String[]> machines) {
        if (!task.isRunning()) {
            return;
        }
        if (task instanceof StateMachine.Inspectable) {
            StateMachine.Inspectable machine = (StateMachine.Inspectable) task;
            String state = machine.currentState();
            if (state != null) {
                machines
                    .add(new String[] { task.path(), state, Long.toString(machine.ticksInState(agent.currentTick())) });
            }
        }
        for (Task<E> child : task.children()) {
            collectMachines(child, machines);
        }
    }

    public Set<String> disabledActivities() {
        return ActivitySelector.disabledNames(
            agent.memory()
                .get(ActivitySelector.DISABLED));
    }

    /**
     * Turns an activity off or back on for this entity, for testing. Saved with the entity.
     *
     * @return true if the activity is now on
     */
    public boolean toggleActivity(String name) {
        if (!activityNames().contains(name)) {
            throw new IllegalArgumentException("No activity named " + name + "; have " + activityNames());
        }
        String value = ActivitySelector.toggled(
            agent.memory()
                .get(ActivitySelector.DISABLED),
            name);
        agent.memory()
            .set(ActivitySelector.DISABLED, value);
        return !ActivitySelector.disabledNames(value)
            .contains(name);
    }

    /** Streams this brain's trace to {@code player}, replacing whatever they watched before. */
    public void watch(EntityPlayerMP player) {
        Brain<?> previous = WATCHED_BY.put(player.getUniqueID(), this);
        if (previous != null && previous != this) {
            previous.stopWatching();
        }
        watcher = player;
        startRecording();
    }

    public static void unwatch(EntityPlayerMP player) {
        Brain<?> brain = WATCHED_BY.remove(player.getUniqueID());
        if (brain != null) {
            brain.stopWatching();
        }
        Network.CHANNEL.sendTo(new TraceLinesMessage(-1, Collections.emptyList()), player);
    }

    /** Lets go of every watched brain, and with it its world, as the server stops. */
    public static void forgetWatched() {
        WATCHED_BY.clear();
    }

    public static Brain<?> watchedBy(EntityPlayerMP player) {
        return WATCHED_BY.get(player.getUniqueID());
    }

    /** Starts keeping recent trace records, for watching or {@link #records()}. */
    public void startRecording() {
        if (recorder == null) {
            recorder = new TraceRecorder(RECORD_CAPACITY);
            trace.setTarget(recorder);
        }
    }

    /** Oldest first; empty unless recording. */
    public List<TraceRecord> records() {
        return recorder == null ? Collections.emptyList() : recorder.records();
    }

    /** What a tick of this brain costs, smoothed over the last few dozen ticks, in nanoseconds. */
    public long costNanos() {
        return costNanos;
    }

    /** The most a single tick has cost, in nanoseconds. */
    public long peakNanos() {
        return peakNanos;
    }

    /** One-line state for reports. */
    public String describe() {
        List<String> running = agent.runningLeaves();
        return String.format(
            Locale.ROOT,
            "#%d %s (%.1f, %.1f, %.1f) tick %d%s%s, foreign writes %d, %d us (peak %d at tick %d)",
            entity.getEntityId(),
            entity.getClass()
                .getSimpleName(),
            entity.posX,
            entity.posY,
            entity.posZ,
            agent.currentTick(),
            failed ? ", FAILED" : "",
            running.isEmpty() ? "" : ", running " + String.join(", ", running),
            foreignWrites,
            costNanos / 1000,
            peakNanos / 1000,
            peakTick);
    }

    /**
     * Sets a memory entry from text, for testing: {@code hunger 1}. The key is looked up among the persisted keys,
     * then among the current entries. {@code clear} removes the entry.
     *
     * @return the entry as it now reads
     */
    public String setMemory(String name, String text) {
        Key<?> key = null;
        for (Key<?> persisted : behavior.persisted()) {
            if (persisted.name()
                .equals(name)) {
                key = persisted;
            }
        }
        if (key == null) {
            key = agent.memory()
                .findKey(name);
        }
        if (key == null) {
            throw new IllegalArgumentException("No memory entry named " + name);
        }
        if (text.equals("clear")) {
            agent.memory()
                .remove(key);
            return name + " cleared";
        }
        set(key, MemoryCodec.parse(key.type(), text));
        return name + " = "
            + agent.memory()
                .get(key);
    }

    private <T> void set(Key<T> key, Object value) {
        agent.memory()
            .set(
                key,
                key.type()
                    .cast(value));
    }

    /** Whether {@link #setMemory} can parse a value for this key. */
    public boolean isEditable(Key<?> key) {
        return MemoryCodec.supports(key.type());
    }

    /** The persisted memory entries, e.g. {@code grazes=3}. */
    public String persistedMemory() {
        List<String> entries = new ArrayList<>();
        agent.memory()
            .forEachPersisted((key, value) -> entries.add(key.name() + "=" + value));
        return entries.isEmpty() ? "none" : String.join(", ", entries);
    }

    private void stopWatching() {
        watcher = null;
    }

    private Sensor<E> ownershipCheck() {
        return a -> checkOwnership();
    }

    /** Counts a change to the body's rotation made since the channels last committed by anything but them. */
    private void checkOwnership() {
        // Riding, the mount turns it; ridden by a player, the rider steers it as vanilla's horses are steered.
        if (!hasCommitted || entity.ridingEntity != null
            || entity.riddenByEntity instanceof net.minecraft.entity.player.EntityPlayer
            || !behavior.checksRotation()
            || mobTurnedIt
            || behavior.ownsRotation(entity)) {
            return;
        }
        check("rotationYaw", committedYaw, entity.rotationYaw);
        if (behavior.checksHead()) {
            check("rotationYawHead", committedHeadYaw, entity.rotationYawHead);
            check("rotationPitch", committedPitch, entity.rotationPitch);
        }
    }

    private void check(String field, float committed, float now) {
        float delta = Angles.difference(committed, now);
        if (Math.abs(delta) < 1e-3f) {
            return;
        }
        foreignWrites++;
        String detail = String.format(Locale.ROOT, "changed by %.2f degrees outside its channel", delta);
        trace.foreignWrite(field, detail);
        if (foreignWrites <= LOGGED_FOREIGN_WRITES) {
            Behavioral.LOG.warn("{} of {} {}", field, entity, detail);
        }
    }

    private void publish() {
        if (watcher == null) {
            return;
        }
        if (watcher.playerNetServerHandler == null || watcher.isDead || watcher.worldObj != entity.worldObj) {
            WATCHED_BY.remove(watcher.getUniqueID(), this);
            watcher = null;
            return;
        }
        TraceRecord last = recorder.last();
        if (last == null) {
            return;
        }
        List<String> lines = new ArrayList<>();
        lines.add(
            entity.getCommandSenderName() + " #"
                + entity.getEntityId()
                + (foreignWrites > 0 ? ", foreign writes " + foreignWrites : ""));
        lines.addAll(TraceSummary.lines(last));
        Network.CHANNEL.sendTo(new TraceLinesMessage(entity.getEntityId(), lines), watcher);
    }

    private void fail(RuntimeException e) {
        failed = true;
        Behavioral.LOG.error("The behaviour of {} failed; its AI is off until it reloads", entity, e);
        try {
            agent.halt("failure");
        } catch (RuntimeException haltFailure) {
            e.addSuppressed(haltFailure);
        }
        motor.rest();
        if (Behavioral.isDevEnvironment()) {
            throw e;
        }
    }
}
