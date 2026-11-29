package industries.angelic.behavioral.compat.modern;

import java.util.EnumSet;

import industries.angelic.behavioral.core.decide.GoalSelector;

/** Modern Minecraft's {@code Goal.Flag}, as the mutex bits of Behavioral's goal selector. */
public enum Flag {

    MOVE(GoalSelector.Flags.MOVE),
    LOOK(GoalSelector.Flags.LOOK),
    JUMP(GoalSelector.Flags.JUMP),
    /** Target goals live in their own selector, as in modern Minecraft; the bit only separates them there. */
    TARGET(8);

    final int bit;

    Flag(int bit) {
        this.bit = bit;
    }

    public static int bits(EnumSet<Flag> flags) {
        int bits = 0;
        for (Flag flag : flags) {
            bits |= flag.bit;
        }
        return bits;
    }
}
