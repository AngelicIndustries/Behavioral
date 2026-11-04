package industries.angelic.behavioral.core;

/**
 * Turns the world or the body's state into memory. Sensors run at the start of every tick, before the tree
 * decides, and can't submit channel requests.
 */
@FunctionalInterface
public interface Sensor<H> {

    void sense(Agent<H> agent);
}
