package industries.angelic.behavioral.entity;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Sensor;
import industries.angelic.behavioral.core.decide.Activity;

/** A reflex: an activity that pre-empts the whole behaviour, and the sensors that trigger it. */
public final class Reflex<E extends EntityLiving> {

    private final Activity<E> activity;
    private final List<Sensor<E>> sensors;

    private Reflex(Activity<E> activity, List<Sensor<E>> sensors) {
        this.activity = activity;
        this.sensors = sensors;
    }

    @SafeVarargs
    public static <E extends EntityLiving> Reflex<E> of(Activity<E> activity, Sensor<E>... sensors) {
        return new Reflex<>(
            Objects.requireNonNull(activity, "activity"),
            Collections.unmodifiableList(Arrays.asList(sensors)));
    }

    public Activity<E> activity() {
        return activity;
    }

    public List<Sensor<E>> sensors() {
        return sensors;
    }
}
