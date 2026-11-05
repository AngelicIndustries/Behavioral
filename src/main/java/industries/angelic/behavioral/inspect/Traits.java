package industries.angelic.behavioral.inspect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;

import industries.angelic.behavioral.core.decide.ActivitySelector;
import industries.angelic.behavioral.core.decide.Reflexes;
import industries.angelic.behavioral.entity.Brain;

/**
 * Two chat lines listing an entity's activities as clickable chips: green when on, red and struck through when off.
 * Clicking a chip toggles it and prints the chips again; hovering shows its selector and rank.
 */
public final class Traits {

    private Traits() {}

    public static List<IChatComponent> lines(Brain<?> brain, boolean bannersOn) {
        int id = brain.entity()
            .getEntityId();
        List<IChatComponent> lines = new ArrayList<>();

        IChatComponent title = text(BannerText.shortName(brain.entity()) + " #" + id, EnumChatFormatting.YELLOW);
        title.appendSibling(text(" click to toggle  ", EnumChatFormatting.GRAY));
        IChatComponent banners = text(bannersOn ? "[banners on]" : "[banners off]", EnumChatFormatting.AQUA);
        banners.getChatStyle()
            .setChatClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/behavioral banners"))
            .setChatHoverEvent(
                new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ChatComponentText("Show info above nearby mobs")));
        title.appendSibling(banners);
        lines.add(title);

        Map<String, String> where = new HashMap<>();
        for (ActivitySelector.View view : brain.selectors(false)) {
            String selector = view.path.substring(view.path.lastIndexOf('/') + 1);
            for (ActivitySelector.Option option : view.options) {
                where.put(option.name, selector + ", rank " + option.rank);
            }
        }
        Set<String> off = brain.disabledActivities();
        IChatComponent chips = new ChatComponentText("");
        for (String name : brain.activityNames()) {
            boolean on = !off.contains(name);
            IChatComponent chip = text("[" + name + "]", on ? EnumChatFormatting.GREEN : EnumChatFormatting.RED);
            String hover = (on ? "On" : "Off") + " (" + where.get(name) + ")";
            if (name.equals(Reflexes.BEHAVE)) {
                hover += "\nThe whole behaviour; reflexes keep running";
            }
            hover += "\nClick to turn " + (on ? "off" : "on");
            chip.getChatStyle()
                .setStrikethrough(!on)
                .setChatClickEvent(
                    new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/behavioral toggle " + name + " " + id))
                .setChatHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ChatComponentText(hover)));
            chips.appendSibling(chip);
            chips.appendSibling(new ChatComponentText(" "));
        }
        lines.add(chips);
        return lines;
    }

    private static IChatComponent text(String text, EnumChatFormatting colour) {
        ChatComponentText component = new ChatComponentText(text);
        component.getChatStyle()
            .setColor(colour);
        return component;
    }
}
