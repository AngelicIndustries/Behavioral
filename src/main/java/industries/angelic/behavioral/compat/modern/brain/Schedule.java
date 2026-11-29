package industries.angelic.behavioral.compat.modern.brain;

import java.util.Map;
import java.util.TreeMap;

/** A modern daily schedule: which activity a mob should be in from each time of day, in ticks from 0 to 24000. */
public final class Schedule {

    private final TreeMap<Integer, String> keyframes = new TreeMap<>();

    private Schedule() {}

    public static Schedule of(Object... timesAndActivities) {
        Schedule schedule = new Schedule();
        for (int i = 0; i + 1 < timesAndActivities.length; i += 2) {
            schedule.keyframes.put((Integer) timesAndActivities[i], (String) timesAndActivities[i + 1]);
        }
        return schedule;
    }

    /** The activity from the last time at or before {@code dayTime}, wrapping round midnight. */
    public String activityAt(long dayTime) {
        if (keyframes.isEmpty()) {
            return null;
        }
        int time = (int) Math.floorMod(dayTime, 24000L);
        Map.Entry<Integer, String> entry = keyframes.floorEntry(time);
        return entry != null ? entry.getValue()
            : keyframes.lastEntry()
                .getValue();
    }
}
