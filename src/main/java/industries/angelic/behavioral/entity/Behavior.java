package industries.angelic.behavioral.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Sensor;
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

    /** Makes the body's motor; walkers by default. */
    public Motor createMotor(E body) {
        return motor.create(body, this);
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
        private Motor.Factory<E> motor = (body, behavior) -> new WalkMotor(body, behavior.walk());
        private boolean ownBookkeeping;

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
