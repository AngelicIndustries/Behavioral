package industries.angelic.behavioral.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.input.Keyboard;

import industries.angelic.behavioral.network.InspectCommandMessage;
import industries.angelic.behavioral.network.InspectStateMessage;
import industries.angelic.behavioral.network.InspectView;
import industries.angelic.behavioral.network.Network;

/**
 * Live view of one mob's brain. Left: every activity with an on/off switch, its score and how long the running one
 * has run, then running state machines. Right: memory, with editable values (Enter sets one) and a clear button.
 * Bottom: watch the trace, banners, dump, NoAI. I or Esc closes.
 */
public final class InspectorScreen extends GuiScreen {

    private static final int ROW = 12;
    private static final int FIELD_WIDTH = 64;
    private static final int TEXT = 0xFFFFFF;
    private static final int LABEL = 0xAAAAAA;
    private static final int DIM = 0x666666;
    private static final int HEADER = 0xFFFF55;
    private static final int MACHINE = 0xFF55FF;
    private static final int ON = 0xFF2E7D32;
    private static final int OFF = 0xFF8E2424;
    private static final int BUTTON = 0xFF3A3A3A;

    private final int entityId;
    private final List<Chip> chips = new ArrayList<>();
    private final Map<String, GuiTextField> fields = new HashMap<>();

    public InspectorScreen(int entityId) {
        this.entityId = entityId;
        InspectView.clear();
        send(InspectCommandMessage.Kind.OPEN, "", "");
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        send(InspectCommandMessage.Kind.CLOSE, "", "");
        InspectView.clear();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void updateScreen() {
        for (GuiTextField field : fields.values()) {
            field.updateCursorCounter();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        chips.clear();
        int panelWidth = Math.min(width - 16, 420);
        int panelHeight = Math.min(height - 16, 270);
        int x0 = (width - panelWidth) / 2;
        int y0 = (height - panelHeight) / 2;
        drawRect(x0 - 1, y0 - 1, x0 + panelWidth + 1, y0 + panelHeight + 1, 0xFF555555);
        drawRect(x0, y0, x0 + panelWidth, y0 + panelHeight, 0xEE101010);

        InspectStateMessage state = InspectView.get(entityId);
        if (state == null) {
            drawCenteredString(fontRendererObj, "Waiting for the server...", width / 2, y0 + panelHeight / 2, LABEL);
        } else if (!state.present) {
            drawCenteredString(fontRendererObj, "That mob is gone.", width / 2, y0 + panelHeight / 2, LABEL);
        } else {
            drawString(fontRendererObj, "§l" + state.title, x0 + 6, y0 + 6, TEXT);
            int titleWidth = fontRendererObj.getStringWidth("§l" + state.title);
            drawString(fontRendererObj, state.status, x0 + 14 + titleWidth, y0 + 6, state.statusColour);

            int columnTop = y0 + 22;
            int bottom = y0 + panelHeight - 34;
            int leftWidth = panelWidth * 11 / 20;
            drawActivities(state, x0 + 6, columnTop, leftWidth - 12, bottom);
            drawMemory(state, x0 + leftWidth + 4, columnTop, panelWidth - leftWidth - 10, bottom);
            drawButtons(state, x0 + 6, y0 + panelHeight - 16, panelWidth - 12);
            drawString(fontRendererObj, "Enter sets a value. I or Esc closes.", x0 + 6, y0 + panelHeight - 28, DIM);
        }
        if (state == null || !state.present) {
            addChip(x0 + panelWidth - 40, y0 + panelHeight - 16, 34, "close", BUTTON, () -> mc.displayGuiScreen(null));
        }

        for (Chip chip : chips) {
            boolean hover = chip.contains(mouseX, mouseY);
            drawRect(chip.x, chip.y, chip.x + chip.w, chip.y + chip.h, hover ? brighter(chip.colour) : chip.colour);
            drawCenteredString(fontRendererObj, chip.label, chip.x + chip.w / 2, chip.y + 1, TEXT);
        }
        for (GuiTextField field : fields.values()) {
            field.drawTextBox();
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawActivities(InspectStateMessage state, int x, int y, int columnWidth, int bottom) {
        drawString(fontRendererObj, "Activities", x, y, HEADER);
        y += ROW;
        for (InspectStateMessage.Selector selector : state.selectors) {
            if (y > bottom) {
                return;
            }
            String running = selector.current >= 0 ? "  " + seconds(selector.runningFor) : "  idle";
            drawString(fontRendererObj, selector.name + running, x, y, LABEL);
            y += ROW;
            for (int i = 0; i < selector.options.size() && y <= bottom; i++) {
                InspectStateMessage.Option option = selector.options.get(i);
                String name = option.name;
                addChip(
                    x,
                    y - 1,
                    20,
                    option.off ? "off" : "on",
                    option.off ? OFF : ON,
                    () -> send(InspectCommandMessage.Kind.TOGGLE, name, ""));
                String label = (option.off ? "§m" : i == selector.current ? "§n" : "") + option.name;
                drawString(fontRendererObj, label, x + 24, y, option.off ? DIM : option.colour);
                drawString(fontRendererObj, "r" + option.rank, x + columnWidth - 84, y, DIM);
                int barX = x + columnWidth - 64;
                drawRect(barX, y + 2, barX + 36, y + 7, 0xFF303030);
                int fill = Math.round(36 * Math.max(0f, Math.min(1f, option.score)));
                if (!option.off && fill > 0) {
                    drawRect(barX, y + 2, barX + fill, y + 7, 0xFF000000 | option.colour);
                }
                drawString(
                    fontRendererObj,
                    option.off ? "off" : score(option.score),
                    barX + 40,
                    y,
                    option.off ? DIM : TEXT);
                y += ROW;
            }
            y += 3;
        }
        for (InspectStateMessage.Machine machine : state.machines) {
            if (y > bottom) {
                return;
            }
            drawString(
                fontRendererObj,
                machine.name + ": " + machine.state + "  " + seconds(machine.ticks),
                x,
                y,
                MACHINE);
            y += ROW;
        }
    }

    private void drawMemory(InspectStateMessage state, int x, int y, int columnWidth, int bottom) {
        drawString(fontRendererObj, "Memory", x, y, HEADER);
        y += ROW;
        Set<String> shown = new HashSet<>();
        int valueX = x + columnWidth - FIELD_WIDTH - 14;
        for (InspectStateMessage.Entry entry : state.memory) {
            if (y > bottom) {
                break;
            }
            String age = seconds(entry.age) + (entry.lifetime > 0 ? "/" + seconds(entry.lifetime) : "");
            drawString(fontRendererObj, entry.key, x, y, LABEL);
            drawString(
                fontRendererObj,
                entry.kind + " " + age,
                x + fontRendererObj.getStringWidth(entry.key) + 4,
                y,
                DIM);
            if (entry.editable) {
                shown.add(entry.key);
                GuiTextField field = fields.get(entry.key);
                if (field == null) {
                    field = new GuiTextField(fontRendererObj, valueX, y - 1, FIELD_WIDTH, 10);
                    field.setMaxStringLength(64);
                    fields.put(entry.key, field);
                }
                field.xPosition = valueX;
                field.yPosition = y - 1;
                if (!field.isFocused() && !field.getText()
                    .equals(entry.value)) {
                    field.setText(entry.value);
                }
            } else {
                String value = entry.value;
                while (value.length() > 1 && fontRendererObj.getStringWidth(value) > FIELD_WIDTH) {
                    value = value.substring(0, value.length() - 1);
                }
                drawString(fontRendererObj, value, valueX, y, entry.entity ? 0xFFFF55 : TEXT);
            }
            String key = entry.key;
            addChip(
                x + columnWidth - 10,
                y - 1,
                10,
                "x",
                BUTTON,
                () -> send(InspectCommandMessage.Kind.CLEAR_MEMORY, key, ""));
            y += ROW + 2;
        }
        // Forget fields whose entry disappeared, unless the user is typing in it.
        Iterator<Map.Entry<String, GuiTextField>> it = fields.entrySet()
            .iterator();
        while (it.hasNext()) {
            Map.Entry<String, GuiTextField> field = it.next();
            if (!shown.contains(field.getKey()) && !field.getValue()
                .isFocused()) {
                it.remove();
            }
        }
    }

    private void drawButtons(InspectStateMessage state, int x, int y, int rowWidth) {
        int cx = x;
        cx += addChip(
            cx,
            y,
            0,
            state.watched ? "stop trace" : "watch trace",
            state.watched ? ON : BUTTON,
            () -> send(InspectCommandMessage.Kind.WATCH, "", "")) + 4;
        cx += addChip(
            cx,
            y,
            0,
            state.banners ? "banners on" : "banners off",
            state.banners ? ON : BUTTON,
            () -> send(InspectCommandMessage.Kind.BANNERS, "", "")) + 4;
        cx += addChip(cx, y, 0, "dump trace", BUTTON, () -> send(InspectCommandMessage.Kind.DUMP, "", "")) + 4;
        if (state.noAiAvailable) {
            addChip(
                cx,
                y,
                0,
                state.noAi ? "NoAI on" : "NoAI off",
                state.noAi ? OFF : BUTTON,
                () -> send(InspectCommandMessage.Kind.NO_AI, "", ""));
        }
        addChip(x + rowWidth - 34, y, 34, "close", BUTTON, () -> mc.displayGuiScreen(null));
    }

    /** Adds a clickable chip; width 0 fits the label. Returns its width. */
    private int addChip(int x, int y, int w, String label, int colour, Runnable action) {
        int width = w > 0 ? w : fontRendererObj.getStringWidth(label) + 8;
        chips.add(new Chip(x, y, width, 10, label, colour, action));
        return width;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        super.mouseClicked(mouseX, mouseY, button);
        for (GuiTextField field : fields.values()) {
            field.mouseClicked(mouseX, mouseY, button);
        }
        if (button != 0) {
            return;
        }
        for (Chip chip : new ArrayList<>(chips)) {
            if (chip.contains(mouseX, mouseY)) {
                mc.getSoundHandler()
                    .playSound(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F));
                chip.action.run();
                return;
            }
        }
    }

    @Override
    protected void keyTyped(char character, int keyCode) {
        for (Map.Entry<String, GuiTextField> entry : fields.entrySet()) {
            GuiTextField field = entry.getValue();
            if (!field.isFocused()) {
                continue;
            }
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
                send(InspectCommandMessage.Kind.SET_MEMORY, entry.getKey(), field.getText());
                field.setFocused(false);
            } else if (keyCode == Keyboard.KEY_ESCAPE) {
                field.setFocused(false);
            } else {
                field.textboxKeyTyped(character, keyCode);
            }
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE || keyCode == InspectKey.KEY.getKeyCode()) {
            mc.displayGuiScreen(null);
        }
    }

    private void send(InspectCommandMessage.Kind kind, String name, String value) {
        Network.CHANNEL.sendToServer(new InspectCommandMessage(kind, entityId, name, value));
    }

    private static String seconds(int ticks) {
        return String.format(Locale.ROOT, "%.1fs", ticks / 20.0);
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

    private static int brighter(int colour) {
        int r = Math.min(255, ((colour >> 16) & 0xFF) + 40);
        int g = Math.min(255, ((colour >> 8) & 0xFF) + 40);
        int b = Math.min(255, (colour & 0xFF) + 40);
        return (colour & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static final class Chip {

        final int x;
        final int y;
        final int w;
        final int h;
        final String label;
        final int colour;
        final Runnable action;

        Chip(int x, int y, int w, int h, String label, int colour, Runnable action) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.label = label;
            this.colour = colour;
            this.action = action;
        }

        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        }
    }
}
