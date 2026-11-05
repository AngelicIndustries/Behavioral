package industries.angelic.behavioral.inspect;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumChatFormatting;

import industries.angelic.behavioral.core.decide.ActivitySelector;
import industries.angelic.behavioral.core.decide.Reflexes;
import industries.angelic.behavioral.entity.BehavioralCreature;
import industries.angelic.behavioral.entity.Brain;

/**
 * The colour-coded lines drawn above a brain-driven entity. From top to bottom: name and health with a status (ok,
 * foreign writes, failed, NoAI); a running reflex; each running selector's activity and how long it has run,
 * followed by every option's score; running state machines; memory; activities turned off.
 *
 * <p>
 * Activity colours follow rank within their selector: red for the highest rank, gold for the next, green below. A
 * reflex is aqua, a state machine's state is light purple.
 */
public final class BannerText {

    private static final EnumChatFormatting LABEL = EnumChatFormatting.GRAY;
    private static final EnumChatFormatting VALUE = EnumChatFormatting.WHITE;
    private static final int MAX_MEMORY_LINE = 46;

    private BannerText() {}

    public static List<String> lines(Brain<?> brain) {
        List<String> lines = new ArrayList<>();
        lines.add(header(brain));
        for (ActivitySelector.View view : brain.selectors(true)) {
            if (isReflexRoot(view)) {
                if (view.current >= 0 && !view.options.get(view.current).name.equals(Reflexes.BEHAVE)) {
                    lines.add(
                        EnumChatFormatting.AQUA + "reflex "
                            + view.options.get(view.current).name
                            + " "
                            + LABEL
                            + seconds(view.runningFor));
                }
                continue;
            }
            lines.add(running(view));
            lines.add(scores(view));
        }
        for (String[] machine : brain.runningMachines()) {
            lines.add(
                LABEL + last(machine[0])
                    + ": "
                    + EnumChatFormatting.LIGHT_PURPLE
                    + machine[1]
                    + " "
                    + LABEL
                    + seconds(Long.parseLong(machine[2])));
        }
        addMemory(brain, lines);
        Set<String> off = brain.disabledActivities();
        if (!off.isEmpty()) {
            lines.add(EnumChatFormatting.RED + "off: " + String.join(", ", off));
        }
        return lines;
    }

    private static String header(Brain<?> brain) {
        EntityLiving entity = brain.entity();
        String status;
        if (brain.hasFailed()) {
            status = EnumChatFormatting.DARK_RED + "FAILED";
        } else if (entity instanceof BehavioralCreature && ((BehavioralCreature) entity).isNoAI()) {
            status = EnumChatFormatting.DARK_GRAY + "NoAI";
        } else if (brain.foreignWrites() > 0) {
            status = EnumChatFormatting.RED + "foreign " + brain.foreignWrites();
        } else {
            status = EnumChatFormatting.GREEN + "ok";
        }
        return EnumChatFormatting.WHITE.toString() + EnumChatFormatting.BOLD
            + shortName(entity)
            + EnumChatFormatting.RESET
            + LABEL
            + " #"
            + entity.getEntityId()
            + " "
            + (int) Math.ceil(entity.getHealth())
            + "/"
            + (int) entity.getMaxHealth()
            + "hp "
            + status;
    }

    private static String running(ActivitySelector.View view) {
        String name = last(view.path);
        if (view.current < 0) {
            return LABEL + name + ": " + EnumChatFormatting.DARK_GRAY + "idle";
        }
        ActivitySelector.Option option = view.options.get(view.current);
        return LABEL + name
            + ": "
            + rankColour(view, option.rank)
            + option.name
            + " "
            + LABEL
            + seconds(view.runningFor);
    }

    private static String scores(ActivitySelector.View view) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < view.options.size(); i++) {
            ActivitySelector.Option option = view.options.get(i);
            if (i > 0) {
                sb.append(' ');
            }
            if (option.off) {
                sb.append(EnumChatFormatting.DARK_GRAY)
                    .append(EnumChatFormatting.STRIKETHROUGH)
                    .append(option.name)
                    .append(EnumChatFormatting.RESET);
            } else if (i == view.current) {
                sb.append(rankColour(view, option.rank))
                    .append(EnumChatFormatting.UNDERLINE)
                    .append(option.name)
                    .append(EnumChatFormatting.RESET)
                    .append(rankColour(view, option.rank))
                    .append(' ')
                    .append(score(option.score));
            } else {
                sb.append(option.score > 0f ? LABEL : EnumChatFormatting.DARK_GRAY)
                    .append(option.name)
                    .append(' ')
                    .append(option.score > 0f ? VALUE : EnumChatFormatting.DARK_GRAY)
                    .append(score(option.score));
            }
        }
        return sb.toString();
    }

    private static void addMemory(Brain<?> brain, List<String> lines) {
        StringBuilder line = new StringBuilder();
        int[] visible = { 0 };
        brain.agent()
            .memory()
            .forEach((key, value) -> {
                if (key == ActivitySelector.DISABLED) {
                    return;
                }
                String text = format(value);
                int length = key.name()
                    .length() + 1
                    + text.length();
                if (visible[0] > 0 && visible[0] + 2 + length > MAX_MEMORY_LINE) {
                    lines.add(line.toString());
                    line.setLength(0);
                    visible[0] = 0;
                }
                if (visible[0] > 0) {
                    line.append("  ");
                    visible[0] += 2;
                }
                line.append(LABEL)
                    .append(key.name())
                    .append(' ')
                    .append(value instanceof Entity ? EnumChatFormatting.YELLOW : VALUE)
                    .append(text);
                visible[0] += length;
            });
        if (visible[0] > 0) {
            lines.add(line.toString());
        }
    }

    private static String format(Object value) {
        if (value instanceof EntityPlayer) {
            return ((EntityPlayer) value).getCommandSenderName();
        }
        if (value instanceof Entity) {
            return shortName((Entity) value) + "#" + ((Entity) value).getEntityId();
        }
        if (value instanceof Float || value instanceof Double) {
            double d = ((Number) value).doubleValue();
            return String.format(Locale.ROOT, Math.abs(d) < 10 ? "%.2f" : "%.1f", d);
        }
        if (value instanceof Boolean) {
            return (Boolean) value ? "yes" : "no";
        }
        String text = String.valueOf(value);
        return text.length() > 16 ? text.substring(0, 15) + "~" : text;
    }

    /** Red for the highest rank in the selector, gold for the next, green below. */
    private static EnumChatFormatting rankColour(ActivitySelector.View view, int rank) {
        Set<Integer> ranks = new TreeSet<>();
        for (ActivitySelector.Option option : view.options) {
            ranks.add(-option.rank);
        }
        if (ranks.size() < 2) {
            return EnumChatFormatting.GREEN;
        }
        int position = 0;
        for (int r : ranks) {
            if (-r == rank) {
                break;
            }
            position++;
        }
        return position == 0 ? EnumChatFormatting.RED
            : position == 1 && ranks.size() > 2 ? EnumChatFormatting.GOLD : EnumChatFormatting.GREEN;
    }

    private static boolean isReflexRoot(ActivitySelector.View view) {
        return view.path.equals(Reflexes.ROOT);
    }

    /**
     * Strips formatting codes. EnumChatFormatting.getTextWithoutFormattingCodes is client-only in 1.7.10, so this
     * works on a dedicated server too.
     */
    public static String plain(String line) {
        return line.replaceAll("\u00a7.", "");
    }

    static String shortName(Entity entity) {
        String name = entity.getClass()
            .getSimpleName();
        return name.startsWith("Entity") && name.length() > 6 ? name.substring(6) : name;
    }

    private static String last(String path) {
        int slash = path.lastIndexOf('/');
        return slash < 0 ? path : path.substring(slash + 1);
    }

    private static String score(float score) {
        if (score <= 0f) {
            return "0";
        }
        if (score >= 1f) {
            return "1";
        }
        String text = String.format(Locale.ROOT, "%.2f", score);
        return text.startsWith("0") ? text.substring(1) : text;
    }

    private static String seconds(long ticks) {
        return String.format(Locale.ROOT, "%.1fs", ticks / 20.0);
    }
}
