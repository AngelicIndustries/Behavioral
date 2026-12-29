package industries.angelic.behavioral.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.Sensor;
import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.channel.ChannelSink;
import industries.angelic.behavioral.core.decide.Activity;
import industries.angelic.behavioral.core.decide.Reflexes;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Node;

/** Everything one entity type's behaviour needs. Immutable and shared by all entities of the type. */
public final class Behavior<E extends EntityLiving> {

    private final Node<E> root;
    private final Node<E> tree;
    private final List<Reflex<E>> reflexes;
    private final WalkProfile walk;
    private final List<Sensor<E>> sensors;
    private final List<EventSense<E>> eventSenses;
    private final List<Key<?>> persisted;
    private final boolean keepsMobTick;
    private final Motor.Factory<E> motor;
    private final boolean ownBookkeeping;
    private final boolean fullDetail;
    private final industries.angelic.behavioral.entity.body.BodyClearance<E> clearance;
    private final boolean bridge;
    private final boolean checksRotation;
    private final java.util.function.Predicate<? super E> ownsRotation;
    private final boolean checksHead;
    private final boolean headAlongBody;
    private final boolean ownHelpers;
    private final List<Binding<E, ?>> channels;
    private final List<java.util.function.Consumer<Agent<E>>> deathHooks;
    private final List<DamageFilter<E>> damageFilters;

    private Behavior(Builder<E> builder) {
        this.root = builder.root;
        this.reflexes = Collections.unmodifiableList(new ArrayList<>(builder.reflexes));
        List<Activity<E>> reflexActivities = new ArrayList<>();
        List<Sensor<E>> allSensors = new ArrayList<>();
        for (Reflex<E> reflex : reflexes) {
            reflexActivities.add(reflex.activity());
            allSensors.addAll(reflex.sensors());
        }
        allSensors.addAll(builder.sensors);
        this.tree = Reflexes.wrap(root, reflexActivities);
        this.walk = builder.walk;
        this.sensors = Collections.unmodifiableList(allSensors);
        this.eventSenses = Collections.unmodifiableList(new ArrayList<>(builder.eventSenses));
        this.persisted = Collections.unmodifiableList(new ArrayList<>(builder.persisted));
        this.keepsMobTick = builder.keepsMobTick;
        this.motor = builder.motor;
        this.ownBookkeeping = builder.ownBookkeeping;
        this.fullDetail = builder.fullDetail;
        this.clearance = builder.clearance;
        this.bridge = builder.bridge;
        this.checksRotation = builder.checksRotation;
        this.ownsRotation = builder.ownsRotation;
        this.checksHead = builder.checksHead;
        this.headAlongBody = builder.headAlongBody;
        this.ownHelpers = builder.ownHelpers;
        this.channels = Collections.unmodifiableList(new ArrayList<>(builder.channels));
        this.deathHooks = Collections.unmodifiableList(new ArrayList<>(builder.deathHooks));
        this.damageFilters = Collections.unmodifiableList(new ArrayList<>(builder.damageFilters));
    }

    public static <E extends EntityLiving> Builder<E> builder(Node<E> root) {
        return new Builder<>(root);
    }

    /** The behaviour as defined, without reflexes. */
    public Node<E> root() {
        return root;
    }

    /** What actually runs: the behaviour under its reflexes. */
    public Node<E> tree() {
        return tree;
    }

    public List<Reflex<E>> reflexes() {
        return reflexes;
    }

    public WalkProfile walk() {
        return walk;
    }

    /** Reflex sensors first, then the behaviour's own. */
    public List<Sensor<E>> sensors() {
        return sensors;
    }

    public List<EventSense<E>> eventSenses() {
        return eventSenses;
    }

    /** The persisted keys, needed to read saved memory back with the right types. */
    public List<Key<?>> persisted() {
        return persisted;
    }

    /**
     * Whether the behaviour does a replaced mob's vanilla bookkeeping (entity age, despawning, the sensing cache, the
     * mob tick) itself, as {@code LegacyAi} does, rather than leaving it to the host.
     */
    public boolean ownBookkeeping() {
        return ownBookkeeping;
    }

    /**
     * Whether the brain thinks every tick wherever it is, as a boss or a body whose parts it places must; others think
     * less often far from players. See {@link Detail}.
     */
    public boolean fullDetail() {
        return fullDetail || bridge;
    }

    /**
     * How Behavioral keeps the body's parts out of blocks, or null if it declares no shape. See {@code Builder#body}.
     */
    public industries.angelic.behavioral.entity.body.BodyClearance<E> clearance() {
        return clearance;
    }

    /**
     * Whether the behaviour runs the mob's own AI, as {@code LegacyAi} does. Mixins that keep a mob's own code from
     * steering it while a port drives it leave a bridged mob alone, since its own AI expects that code to run.
     */
    public boolean isBridge() {
        return bridge;
    }

    /**
     * Whether the brain checks that nothing else turns the body between its ticks. Off for mobs whose own mechanics
     * turn them, such as a squid's swim stroke.
     */
    public boolean checksRotation() {
        return checksRotation;
    }

    /**
     * Whether the mob's own mechanics turn it right now, such as a bird held on a glove, so the brain doesn't check its
     * rotation; it checks again from the tick after.
     */
    public boolean ownsRotation(E mob) {
        return ownsRotation.test(mob) || ownHelpers && OwnHelpers.present(mob);
    }

    /**
     * False when the mob points its own head, e.g. a fish whose head follows its body and pitches to its swim; its body
     * yaw stays the brain's.
     */
    public boolean checksHead() {
        return checksHead;
    }

    /**
     * True when the head stays on the body's heading and the motor owns the pitch, for bodies that are all head, such
     * as a great fish whose whole length tilts as it swims; look requests do nothing.
     */
    public boolean headAlongBody() {
        return headAlongBody;
    }

    /** Whether it moves by helpers another mod gave the mob, while it has them; see {@link OwnHelpers}. */
    public boolean ownHelpers() {
        return ownHelpers;
    }

    /** What stops blows from landing at all; see {@link DamageFilter}. */
    public List<DamageFilter<E>> damageFilters() {
        return damageFilters;
    }

    /** What to do when the mob dies, before its brain halts: dismiss minions, drop what it carries. */
    public List<java.util.function.Consumer<Agent<E>>> deathHooks() {
        return deathHooks;
    }

    /** Extra channels for mob-specific actuators, beyond moving and looking. */
    public List<Binding<E, ?>> channels() {
        return channels;
    }

    /** A channel and the factory for its one sink on each body. */
    public static final class Binding<E extends EntityLiving, R> {

        private final Channel<R> channel;
        private final Function<E, ChannelSink<R>> sink;

        Binding(Channel<R> channel, Function<E, ChannelSink<R>> sink) {
            this.channel = channel;
            this.sink = sink;
        }

        public Channel<R> channel() {
            return channel;
        }

        public ChannelSink<R> createSink(E body) {
            return sink.apply(body);
        }
    }

    /** Whether the default walking motor supplies buoyancy on the server. */
    public boolean floatsAtSurface() {
        return motor == null && walk.floats() && !bridge;
    }

    /** Makes the body's motor; walkers by default. */
    public Motor createMotor(E body) {
        Motor usual = motor == null ? new WalkMotor(body, walk) : motor.create(body, this);
        return ownHelpers ? new OwnHelpers.Moves(body, usual, walk.floats()) : usual;
    }

    /** For a replaced mob: whether its own {@code updateAITick} (village checks, love timers) still runs. */
    public boolean keepsMobTick() {
        return keepsMobTick;
    }

    public static final class Builder<E extends EntityLiving> {

        private final Node<E> root;
        private WalkProfile walk = WalkProfile.DEFAULT;
        private final List<Sensor<E>> sensors = new ArrayList<>();
        private final List<Reflex<E>> reflexes = new ArrayList<>();
        private final List<EventSense<E>> eventSenses = new ArrayList<>();
        private final List<Key<?>> persisted = new ArrayList<>();
        private final Set<String> persistedNames = new HashSet<>();
        private boolean keepsMobTick = true;
        private Motor.Factory<E> motor;
        private boolean ownBookkeeping;
        private boolean fullDetail;
        private industries.angelic.behavioral.entity.body.BodyClearance<E> clearance;
        private boolean bridge;
        private boolean checksRotation = true;
        private java.util.function.Predicate<? super E> ownsRotation = mob -> false;
        private boolean checksHead = true;
        private boolean headAlongBody;
        private boolean ownHelpers;
        private final List<Binding<E, ?>> channels = new ArrayList<>();
        private final List<java.util.function.Consumer<Agent<E>>> deathHooks = new ArrayList<>();
        private final List<DamageFilter<E>> damageFilters = new ArrayList<>();

        private Builder(Node<E> root) {
            this.root = Objects.requireNonNull(root, "root");
        }

        public Builder<E> walk(WalkProfile walk) {
            this.walk = Objects.requireNonNull(walk, "walk");
            return this;
        }

        public Builder<E> sensor(Sensor<E> sensor) {
            sensors.add(Objects.requireNonNull(sensor, "sensor"));
            return this;
        }

        /** Adds a sense for events such as being hurt; see {@link Senses}. */
        public Builder<E> sense(EventSense<E> sense) {
            eventSenses.add(Objects.requireNonNull(sense, "sense"));
            return this;
        }

        /** Adds a reflex, which pre-empts the behaviour while it applies. */
        public Builder<E> reflex(Reflex<E> reflex) {
            reflexes.add(Objects.requireNonNull(reflex, "reflex"));
            return this;
        }

        public Builder<E> persist(Key<?> key) {
            if (key.persistence() != Persistence.PERSIST) {
                throw new IllegalArgumentException("Key " + key + " isn't persistent");
            }
            if (!MemoryCodec.supports(key.type())) {
                throw new IllegalArgumentException(
                    "Key " + key
                        + " holds "
                        + key.type()
                            .getName()
                        + ", which can't be saved yet");
            }
            if (!persistedNames.add(key.name())) {
                throw new IllegalArgumentException("Two persisted keys are both named " + key.name());
            }
            persisted.add(key);
            return this;
        }

        /** Moves the body with another motor than a walker's, e.g. {@link SteerMotor} for flyers and swimmers. */
        public Builder<E> motor(Motor.Factory<E> motor) {
            this.motor = Objects.requireNonNull(motor, "motor");
            return this;
        }

        /** Adds a channel for a mob-specific actuator; {@code sink} makes its one writer for each body. */
        public <R> Builder<E> channel(Channel<R> channel, Function<E, ChannelSink<R>> sink) {
            channels
                .add(new Binding<>(Objects.requireNonNull(channel, "channel"), Objects.requireNonNull(sink, "sink")));
            return this;
        }

        /** Stops blows that the filter blocks; see {@link DamageFilters}. */
        public Builder<E> blocksDamage(DamageFilter<E> filter) {
            damageFilters.add(Objects.requireNonNull(filter, "filter"));
            return this;
        }

        /** Runs when the mob dies, before its brain halts. */
        public Builder<E> onDeath(java.util.function.Consumer<Agent<E>> hook) {
            deathHooks.add(Objects.requireNonNull(hook, "hook"));
            return this;
        }

        /** The mob's own mechanics turn it; see {@link Behavior#checksRotation()}. */
        public Builder<E> rotationOwnedByMob() {
            checksRotation = false;
            return this;
        }

        /** The mob's own mechanics turn it while {@code condition} holds; see {@link Behavior#ownsRotation}. */
        public Builder<E> rotationOwnedByMobWhile(java.util.function.Predicate<? super E> condition) {
            ownsRotation = Objects.requireNonNull(condition, "condition");
            return this;
        }

        /** The mob points its own head, as a fish does along its swim; see {@link Behavior#checksHead()}. */
        public Builder<E> headOwnedByMob() {
            checksHead = false;
            return this;
        }

        /** The head follows the body and the motor tilts it; see {@link Behavior#headAlongBody()}. */
        public Builder<E> headAlongBody() {
            headAlongBody = true;
            checksHead = false;
            return this;
        }

        /**
         * Moves the mob by the navigator and helpers another mod gave it, as Nimble Spiders gives those that climb,
         * while it has them, and by the motor and navigation given here otherwise. See {@link OwnHelpers}.
         */
        public Builder<E> ownHelpers() {
            ownHelpers = true;
            return this;
        }

        /** See {@link Behavior#isBridge()}. */
        public Builder<E> bridge() {
            bridge = true;
            return this;
        }

        /** See {@link Behavior#fullDetail()}. */
        public Builder<E> fullDetail() {
            fullDetail = true;
            return this;
        }

        /**
         * Declares where a rigid body's parts sit for a pose, so Behavioral keeps them out of blocks: turns, moves and
         * the head, or only the guards given. See {@link industries.angelic.behavioral.entity.body.BodyClearance}.
         */
        public Builder<E> body(industries.angelic.behavioral.entity.body.BodyShape<? super E> shape,
            industries.angelic.behavioral.entity.body.BodyClearance.Guard... guards) {
            java.util.Set<industries.angelic.behavioral.entity.body.BodyClearance.Guard> set = java.util.EnumSet
                .noneOf(industries.angelic.behavioral.entity.body.BodyClearance.Guard.class);
            java.util.Collections.addAll(set, guards);
            clearance = new industries.angelic.behavioral.entity.body.BodyClearance<>(
                Objects.requireNonNull(shape, "shape"),
                set);
            return this;
        }

        /** See {@link Behavior#ownBookkeeping()}. */
        public Builder<E> ownBookkeeping() {
            ownBookkeeping = true;
            return this;
        }

        /** Skips a replaced mob's own {@code updateAITick}, for mobs whose tick reads vanilla AI helpers. */
        public Builder<E> withoutMobTick() {
            keepsMobTick = false;
            return this;
        }

        public Behavior<E> build() {
            return new Behavior<>(this);
        }
    }
}
