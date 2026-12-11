package industries.angelic.behavioral.client;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraftforge.client.event.RenderWorldLastEvent;

import org.lwjgl.BufferUtils;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.behavioral.entity.body.PosableBones;
import industries.angelic.behavioral.network.Network;
import industries.angelic.behavioral.network.PoseMessage;

/**
 * The pose editor, over the world as a CAD's view: the mob it poses stands frozen, with arrows to drag it ahead, to
 * its right and up, a flat ring to turn it and an upright one to pitch it, and, for a mob with {@link PosableBones
 * bones}, a dot on each bone to pick it and three rings round the one picked to turn it about its x, y and z.
 * The camera moves as in a CAD: right-drag looks round, middle-drag or ctrl and right-drag pans, the wheel zooms, and
 * the movement keys fly it. Its buttons save the pose, reset a bone or all of them, let the mob
 * go, or close the editor with the mob still frozen; its key opens it again.
 */
public final class PoseEditor extends GuiScreen {

    /** The editor open now, which the world's renderer draws the handles of; null when none. */
    private static PoseEditor open;
    /** The camera as the world was last drawn, for finding what the pointer is over. */
    private static final FloatBuffer MODELVIEW = BufferUtils.createFloatBuffer(16),
        PROJECTION = BufferUtils.createFloatBuffer(16);
    private static final IntBuffer VIEWPORT = BufferUtils.createIntBuffer(16);
    private static double cameraX, cameraY, cameraZ;
    private static boolean captured;

    private enum Handle {
        AHEAD,
        RIGHT,
        UP,
        YAW,
        PITCH,
        BONE_X,
        BONE_Y,
        BONE_Z
    }

    /** Half a bone dot's side, and where the list of bones starts, in the screen's pixels. */
    private static final int DOT = 3, LIST_TOP = 20;

    private static final int SAVE = 0, RESET_BONE = 1, RESET_ALL = 2, LET_GO = 3, DONE = 4;

    private final int entityId;
    private String bone;
    private Handle hovered, dragging;
    private String hoveredBone;
    /** Where the drag started: the handle's middle and axes, fixed while it lasts, and its last reading. */
    private double[] dragCenter, dragA, dragB;
    private double dragLast;
    /** Moves and turns to send on the next tick, and the bone turn last sent. */
    private float forward, right, up, turn, raise;
    private boolean boneChanged;
    private int lastX, lastY;
    private boolean looking, panning;

    public PoseEditor(int entityId) {
        this.entityId = entityId;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        int y = height - 24, x = 6;
        String[] labels = { "Save pose", "Reset bone", "Reset all bones", "Let it go", "Done" };
        for (int i = 0; i < labels.length; i++) {
            int w = fontRendererObj.getStringWidth(labels[i]) + 16;
            buttonList.add(new GuiButton(i, x, y, w, 20, labels[i]));
            x += w + 4;
        }
        open = this;
    }

    @Override
    public void onGuiClosed() {
        if (open == this) {
            open = null;
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private EntityLiving mob() {
        Entity entity = mc.theWorld == null ? null : mc.theWorld.getEntityByID(entityId);
        return entity instanceof EntityLiving ? (EntityLiving) entity : null;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        EntityLiving mob = mob();
        switch (button.id) {
            case SAVE:
                flush();
                Network.CHANNEL.sendToServer(new PoseMessage(PoseMessage.Kind.SAVE, entityId));
                break;
            case RESET_BONE:
                if (bone != null && mob instanceof PosableBones) {
                    ((PosableBones) mob).setBoneTurn(bone, null);
                    Network.CHANNEL.sendToServer(PoseMessage.bone(entityId, bone, 0, 0, 0));
                }
                break;
            case RESET_ALL:
                clearBones(mob);
                Network.CHANNEL.sendToServer(PoseMessage.bone(entityId, "", 0, 0, 0));
                break;
            case LET_GO:
                clearBones(mob);
                Network.CHANNEL.sendToServer(new PoseMessage(PoseMessage.Kind.TOGGLE, entityId));
                PoseKeys.posed = -1;
                mc.displayGuiScreen(null);
                break;
            case DONE:
                mc.displayGuiScreen(null);
                break;
            default:
                break;
        }
    }

    private static void clearBones(EntityLiving mob) {
        if (mob instanceof PosableBones) {
            PosableBones bones = (PosableBones) mob;
            for (String name : new java.util.ArrayList<>(
                bones.boneTurns()
                    .keySet()))
                bones.setBoneTurn(name, null);
        }
    }

    /** Sends what was dragged since the last tick. */
    private void flush() {
        if (forward != 0 || right != 0 || up != 0 || turn != 0 || raise != 0) {
            Network.CHANNEL.sendToServer(PoseMessage.nudge(entityId, forward, right, up, turn, raise));
            forward = right = up = turn = raise = 0;
        }
        EntityLiving mob = mob();
        if (boneChanged && bone != null && mob instanceof PosableBones) {
            float[] t = ((PosableBones) mob).boneTurn(bone);
            Network.CHANNEL.sendToServer(
                t == null ? PoseMessage.bone(entityId, bone, 0, 0, 0)
                    : PoseMessage.bone(entityId, bone, t[0], t[1], t[2]));
            boneChanged = false;
        }
    }

    @Override
    public void updateScreen() {
        if (mob() == null) {
            mc.displayGuiScreen(null);
            return;
        }
        fly();
        flush();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partial) {
        EntityLiving mob = mob();
        if (mob != null && !looking && !panning && dragging == null) {
            pick(mob, partial, mouseX, mouseY);
        }
        int white = 0xFFFFFF, gray = 0xA0A0A0;
        drawString(fontRendererObj, "Arrows move it, rings turn and pitch it.", 6, 6, white);
        drawString(fontRendererObj, "Click a bone's dot or name to turn it.", 6, 16, white);
        drawString(fontRendererObj, "Click a dot again for the one under it.", 6, 26, white);
        drawString(fontRendererObj, "Right-drag looks, middle or ctrl+right-drag pans.", 6, 36, gray);
        drawString(fontRendererObj, "The wheel zooms, the movement keys fly.", 6, 46, gray);
        if (mob != null) {
            drawString(
                fontRendererObj,
                String.format(
                    Locale.ROOT,
                    "at %.2f %.2f %.2f, yaw %.1f, pitch %.1f",
                    mob.posX,
                    mob.posY,
                    mob.posZ,
                    mob.rotationYaw,
                    mob.rotationPitch),
                6,
                58,
                gray);
        }
        String over = hoveredBone != null ? "bone " + hoveredBone
            : hovered != null ? hovered.name()
                .toLowerCase(Locale.ROOT) : null;
        if (bone != null && mob instanceof PosableBones) {
            float[] t = ((PosableBones) mob).boneTurn(bone);
            drawString(
                fontRendererObj,
                String.format(
                    Locale.ROOT,
                    "bone %s turned %.0f %.0f %.0f degrees",
                    bone,
                    t == null ? 0 : Math.toDegrees(t[0]),
                    t == null ? 0 : Math.toDegrees(t[1]),
                    t == null ? 0 : Math.toDegrees(t[2])),
                6,
                68,
                0xFFFF60);
        }
        if (mob instanceof PosableBones) {
            for (Map.Entry<String, double[]> each : ((PosableBones) mob).boneCenters(partial)
                .entrySet()) {
                double[] at = toGui(each.getValue());
                if (at == null) {
                    continue;
                }
                boolean picked = each.getKey()
                    .equals(bone),
                    lit = each.getKey()
                        .equals(hoveredBone);
                int x = (int) Math.round(at[0]), y = (int) Math.round(at[1]), h = picked ? DOT + 1 : DOT - 1;
                drawRect(x - h - 1, y - h - 1, x + h + 1, y + h + 1, 0xFF000000);
                drawRect(x - h, y - h, x + h, y + h, picked ? 0xFFFFFF40 : lit ? 0xFFFFFFFF : 0xFFFF60C0);
            }
        }
        if (mob instanceof PosableBones) {
            int x = listLeft(mob), y = LIST_TOP;
            String listed = listedBone(mob, mouseX, mouseY);
            for (String name : ((PosableBones) mob).boneNames()) {
                drawString(
                    fontRendererObj,
                    name,
                    x,
                    y,
                    name.equals(bone) ? 0xFFFF40 : name.equals(listed) || name.equals(hoveredBone) ? white : 0xFF60C0);
                y += 10;
            }
        }
        if (over != null) {
            drawString(fontRendererObj, over, mouseX + 10, mouseY, 0xFFFF60);
        }
        super.drawScreen(mouseX, mouseY, partial);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        super.mouseClicked(x, y, button);
        lastX = x;
        lastY = y;
        if (button == 2 || button == 1 && isCtrlKeyDown()) {
            panning = true;
            return;
        }
        if (button == 1) {
            looking = true;
            return;
        }
        if (button != 0 || y > height - 28) {
            return;
        }
        EntityLiving mob = mob();
        if (mob == null) {
            return;
        }
        String listed = listedBone(mob, x, y);
        if (listed != null) {
            bone = listed;
            return;
        }
        pick(mob, 1, x, y);
        if (hoveredBone != null) {
            // Dots on top of each other, as a jaw's and its tongue's: each click picks the next.
            List<String> under = bonesAt(mob, 1, x, y);
            int at = under.indexOf(bone);
            bone = at < 0 ? under.get(0) : under.get((at + 1) % under.size());
            return;
        }
        if (hovered != null) {
            dragging = hovered;
            double[][] frame = frame(dragging, mob, 1);
            dragCenter = frame[0];
            dragA = frame[1];
            dragB = frame[2];
            dragLast = reading(dragging, ray(x, y));
        }
    }

    @Override
    protected void mouseClickMove(int x, int y, int button, long time) {
        // How far the pointer went, in the window's pixels, up positive.
        double dx = (x - lastX) * (double) mc.displayWidth / width,
            dy = (lastY - y) * (double) mc.displayHeight / height;
        if (looking) {
            mc.thePlayer.setAngles((float) dx, (float) dy);
        } else if (panning) {
            pan(dx, dy);
        } else if (dragging != null) {
            double now = reading(dragging, ray(x, y));
            if (!Double.isNaN(now) && !Double.isNaN(dragLast)) {
                double delta = now - dragLast;
                if (dragging == Handle.YAW || dragging == Handle.PITCH
                    || dragging.name()
                        .startsWith("BONE")) {
                    delta = Math.atan2(Math.sin(delta), Math.cos(delta));
                }
                apply(dragging, delta);
            }
            dragLast = now;
        }
        lastX = x;
        lastY = y;
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int which) {
        super.mouseMovedOrUp(x, y, which);
        if (which == 0) {
            dragging = null;
        } else if (which == 1 || which == 2) {
            looking = false;
            panning = false;
        }
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            double step = wheel > 0 ? 1 : -1;
            net.minecraft.util.Vec3 look = mc.thePlayer.getLook(1);
            moveCamera(new double[] { look.xCoord * step, look.yCoord * step, look.zCoord * step });
        }
    }

    /**
     * Moves the camera across the view by a pointer's move, in window pixels, so what is as far off as the mob stays
     * under the pointer, as a CAD's pan.
     */
    private void pan(double dx, double dy) {
        EntityLiving mob = mob();
        if (mob == null || !captured) {
            return;
        }
        double[] at = root(mob, 1);
        double distance = Math.sqrt(
            (at[0] - cameraX) * (at[0] - cameraX) + (at[1] - cameraY) * (at[1] - cameraY)
                + (at[2] - cameraZ) * (at[2] - cameraZ));
        // Blocks a pixel spans that far off, by the projection's focal length.
        double perPixel = 2 * distance / (PROJECTION.get(5) * VIEWPORT.get(3));
        double yaw = Math.toRadians(mc.thePlayer.rotationYaw), pitch = Math.toRadians(mc.thePlayer.rotationPitch);
        double sy = Math.sin(yaw), cy = Math.cos(yaw), sp = Math.sin(pitch), cp = Math.cos(pitch);
        // The view's right and up in the world.
        double[] right = { -cy, 0, -sy }, up = { -sy * sp, cp, cy * sp };
        moveCamera(scale(add(scale(right, dx), scale(up, dy)), -perPixel));
    }

    /** Flies the camera by the movement keys, along the view's level heading, faster with sprint. */
    private void fly() {
        if (looking || panning || dragging != null) {
            return;
        }
        GameSettings keys = mc.gameSettings;
        int ahead = held(keys.keyBindForward) - held(keys.keyBindBack),
            side = held(keys.keyBindRight) - held(keys.keyBindLeft),
            rise = held(keys.keyBindJump) - held(keys.keyBindSneak);
        if (ahead == 0 && side == 0 && rise == 0) {
            return;
        }
        double speed = held(keys.keyBindSprint) > 0 ? 1.5 : .5, yaw = Math.toRadians(mc.thePlayer.rotationYaw);
        double sy = Math.sin(yaw), cy = Math.cos(yaw);
        moveCamera(new double[] { (-sy * ahead - cy * side) * speed, rise * speed, (cy * ahead - sy * side) * speed });
    }

    private static int held(KeyBinding key) {
        int code = key.getKeyCode();
        return code > 0 && Keyboard.isKeyDown(code) ? 1 : 0;
    }

    private void moveCamera(double[] by) {
        mc.thePlayer.setPosition(mc.thePlayer.posX + by[0], mc.thePlayer.posY + by[1], mc.thePlayer.posZ + by[2]);
    }

    @Override
    protected void keyTyped(char c, int key) {
        if (key == PoseKeys.TOGGLE.getKeyCode()) {
            mc.displayGuiScreen(null);
            return;
        }
        super.keyTyped(c, key);
    }

    /** The bone named in the list at the screen's right under the pointer, or null. */
    private String listedBone(EntityLiving mob, int x, int y) {
        if (!(mob instanceof PosableBones) || x < listLeft(mob)) {
            return null;
        }
        List<String> names = ((PosableBones) mob).boneNames();
        int row = (y - LIST_TOP) / 10;
        return y >= LIST_TOP && row < names.size() ? names.get(row) : null;
    }

    private int listLeft(EntityLiving mob) {
        int widest = 0;
        for (String name : ((PosableBones) mob).boneNames()) {
            widest = Math.max(widest, fontRendererObj.getStringWidth(name));
        }
        return width - 6 - widest;
    }

    /** Turns a drag on a handle into a move of the mob or a turn of its bone. */
    private void apply(Handle handle, double delta) {
        switch (handle) {
            case AHEAD:
                forward += delta;
                break;
            case RIGHT:
                right += delta;
                break;
            case UP:
                up += delta;
                break;
            case YAW:
                turn += Math.toDegrees(delta);
                break;
            case PITCH:
                raise += Math.toDegrees(delta);
                break;
            default:
                EntityLiving mob = mob();
                if (bone == null || !(mob instanceof PosableBones)) {
                    return;
                }
                PosableBones bones = (PosableBones) mob;
                float[] t = bones.boneTurn(bone);
                t = t == null ? new float[3] : t.clone();
                t[handle.ordinal() - Handle.BONE_X.ordinal()] += (float) delta;
                bones.setBoneTurn(bone, t);
                boneChanged = true;
                break;
        }
    }

    // ---- geometry: where the handles are, and what the pointer is over ----

    /** The mob's heading, its right and up, in the world. */
    private static double[][] axes(EntityLiving mob) {
        double yaw = Math.toRadians(mob.rotationYaw);
        return new double[][] { { -Math.sin(yaw), 0, Math.cos(yaw) }, { -Math.cos(yaw), 0, -Math.sin(yaw) },
            { 0, 1, 0 } };
    }

    private static double[] root(EntityLiving mob, float partial) {
        return new double[] { mob.lastTickPosX + (mob.posX - mob.lastTickPosX) * partial,
            mob.lastTickPosY + (mob.posY - mob.lastTickPosY) * partial + mob.height / 2,
            mob.lastTickPosZ + (mob.posZ - mob.lastTickPosZ) * partial };
    }

    /** How big its handles are: its own size, at least a few blocks. */
    private static double size(EntityLiving mob) {
        return Math.max(2.5, Math.max(mob.width, mob.height));
    }

    /**
     * A handle's middle and the two axes it reads along: an arrow's own axis, or a ring's plane, from its first axis
     * toward its second.
     */
    private double[][] frame(Handle handle, EntityLiving mob, float partial) {
        double[][] a = axes(mob);
        double[] f = a[0], r = a[1], u = a[2], center = root(mob, partial);
        if (handle.name()
            .startsWith("BONE") && bone != null
            && mob instanceof PosableBones) {
            double[] at = ((PosableBones) mob).boneCenters(partial)
                .get(bone);
            if (at != null) {
                center = at;
            }
        }
        switch (handle) {
            case AHEAD:
                return new double[][] { center, f, null };
            case RIGHT:
                return new double[][] { center, r, null };
            case UP:
                return new double[][] { center, u, null };
            case YAW:
                return new double[][] { center, f, r };
            case PITCH:
                return new double[][] { center, f, u };
            // A bone turns about its model's x (its right), y (up) and z (its tail-ward heading).
            case BONE_X:
                return new double[][] { center, u, neg(f) };
            case BONE_Y:
                return new double[][] { center, neg(f), r };
            default:
                return new double[][] { center, r, u };
        }
    }

    /** A ring's radius: the mob's own rings by its size, a bone's by how far off the camera is, to look the same. */
    private static double ringRadius(Handle handle, EntityLiving mob, double[] center) {
        if (!handle.name()
            .startsWith("BONE")) {
            return size(mob) * 1.4;
        }
        double dx = center[0] - cameraX, dy = center[1] - cameraY, dz = center[2] - cameraZ;
        return Math.max(.5, Math.sqrt(dx * dx + dy * dy + dz * dz) * .12);
    }

    /** Where along a dragged arrow, or how far round a dragged ring, the pointer is, or NaN. */
    private double reading(Handle handle, double[][] ray) {
        if (ray == null) {
            return Double.NaN;
        }
        if (handle == Handle.AHEAD || handle == Handle.RIGHT || handle == Handle.UP) {
            return alongLine(ray, dragCenter, dragA);
        }
        double[] n = cross(dragA, dragB), hit = onPlane(ray, dragCenter, n);
        if (hit == null) {
            return Double.NaN;
        }
        double[] d = sub(hit, dragCenter);
        return Math.atan2(dot(d, dragB), dot(d, dragA));
    }

    /** The bones whose dots are under the pointer, nearest first. */
    private List<String> bonesAt(EntityLiving mob, float partial, int guiX, int guiY) {
        List<String> under = new ArrayList<>();
        if (!(mob instanceof PosableBones)) {
            return under;
        }
        Map<String, Double> off = new HashMap<>();
        for (Map.Entry<String, double[]> each : ((PosableBones) mob).boneCenters(partial)
            .entrySet()) {
            double[] at = toGui(each.getValue());
            if (at != null) {
                double d = Math.hypot(at[0] - guiX, at[1] - guiY);
                if (d <= DOT + 2) {
                    off.put(each.getKey(), d);
                    under.add(each.getKey());
                }
            }
        }
        under.sort((a, b) -> {
            int nearer = Double.compare(Math.round(off.get(a)), Math.round(off.get(b)));
            return nearer != 0 ? nearer : a.compareTo(b);
        });
        return under;
    }

    /** What the pointer is over: a bone's dot, else a handle. */
    private void pick(EntityLiving mob, float partial, int guiX, int guiY) {
        hovered = null;
        hoveredBone = null;
        double[][] ray = ray(guiX, guiY);
        if (ray == null) {
            return;
        }
        List<String> under = bonesAt(mob, partial, guiX, guiY);
        if (!under.isEmpty()) {
            hoveredBone = under.get(0);
            return;
        }
        double best = Double.MAX_VALUE;
        double s = size(mob);
        for (Handle handle : Handle.values()) {
            if (handle.name()
                .startsWith("BONE") && bone == null) {
                continue;
            }
            double[][] frame = frame(handle, mob, partial);
            double d;
            if (frame[2] == null) {
                double[] end = add(frame[0], scale(frame[1], s * 1.2));
                d = segmentDistance(ray, frame[0], end) / Math.max(.3, s * .08);
            } else {
                double[] hit = onPlane(ray, frame[0], cross(frame[1], frame[2]));
                if (hit == null) {
                    continue;
                }
                double radius = ringRadius(handle, mob, frame[0]);
                d = Math.abs(length(sub(hit, frame[0])) - radius) / Math.max(.3, radius * .08);
            }
            if (d < 1 && d < best) {
                best = d;
                hovered = handle;
            }
        }
    }

    /**
     * The pointer's ray in the world, from the camera, as its start and direction, the pointer where the screen has it;
     * null before the world is drawn.
     */
    private double[][] ray(int guiX, int guiY) {
        if (!captured) {
            return null;
        }
        // Its window position back through the camera, by the inverse of projection times modelview: no GLU, which
        // lwjgl3ify's clients don't have.
        double[] inverse = invert(multiply(matrix(PROJECTION), matrix(MODELVIEW)));
        if (inverse == null) {
            return null;
        }
        double vx = VIEWPORT.get(0), vy = VIEWPORT.get(1), vw = VIEWPORT.get(2), vh = VIEWPORT.get(3);
        // The pointer as the screen has it, in the window's pixels from its bottom left.
        double px = guiX * (double) mc.displayWidth / width,
            py = mc.displayHeight - guiY * (double) mc.displayHeight / height - 1;
        double x = 2 * (px - vx) / vw - 1, y = 2 * (py - vy) / vh - 1;
        double[] near = unproject(inverse, x, y, -1), far = unproject(inverse, x, y, 1);
        double[] a = { near[0] + cameraX, near[1] + cameraY, near[2] + cameraZ };
        double[] d = sub(far, near);
        return new double[][] { a, scale(d, 1 / length(d)) };
    }

    /** Where a point in the world is on the screen, in its coordinates, or null when behind the camera. */
    private double[] toGui(double[] world) {
        if (!captured) {
            return null;
        }
        double[] m = multiply(matrix(PROJECTION), matrix(MODELVIEW)), clip = new double[4];
        double[] in = { world[0] - cameraX, world[1] - cameraY, world[2] - cameraZ, 1 };
        for (int row = 0; row < 4; row++) {
            for (int k = 0; k < 4; k++) clip[row] += m[k * 4 + row] * in[k];
        }
        if (clip[3] <= 1e-6) {
            return null;
        }
        double px = VIEWPORT.get(0) + (clip[0] / clip[3] + 1) / 2 * VIEWPORT.get(2),
            py = VIEWPORT.get(1) + (clip[1] / clip[3] + 1) / 2 * VIEWPORT.get(3);
        return new double[] { px * width / mc.displayWidth, (mc.displayHeight - 1 - py) * height / mc.displayHeight };
    }

    private static double[] matrix(FloatBuffer buffer) {
        double[] m = new double[16];
        for (int i = 0; i < 16; i++) m[i] = buffer.get(i);
        return m;
    }

    /** a times b, both column-major as GL keeps them. */
    private static double[] multiply(double[] a, double[] b) {
        double[] m = new double[16];
        for (int col = 0; col < 4; col++) for (int row = 0; row < 4; row++) {
            double sum = 0;
            for (int k = 0; k < 4; k++) sum += a[k * 4 + row] * b[col * 4 + k];
            m[col * 4 + row] = sum;
        }
        return m;
    }

    private static double[] unproject(double[] inverse, double x, double y, double z) {
        double[] out = new double[4];
        double[] in = { x, y, z, 1 };
        for (int row = 0; row < 4; row++) {
            double sum = 0;
            for (int k = 0; k < 4; k++) sum += inverse[k * 4 + row] * in[k];
            out[row] = sum;
        }
        return new double[] { out[0] / out[3], out[1] / out[3], out[2] / out[3] };
    }

    /** A 4 by 4 matrix's inverse, or null if it has none. */
    private static double[] invert(double[] m) {
        double[] inv = new double[16];
        inv[0] = m[5] * m[10] * m[15] - m[5] * m[11] * m[14]
            - m[9] * m[6] * m[15]
            + m[9] * m[7] * m[14]
            + m[13] * m[6] * m[11]
            - m[13] * m[7] * m[10];
        inv[4] = -m[4] * m[10] * m[15] + m[4] * m[11] * m[14]
            + m[8] * m[6] * m[15]
            - m[8] * m[7] * m[14]
            - m[12] * m[6] * m[11]
            + m[12] * m[7] * m[10];
        inv[8] = m[4] * m[9] * m[15] - m[4] * m[11] * m[13]
            - m[8] * m[5] * m[15]
            + m[8] * m[7] * m[13]
            + m[12] * m[5] * m[11]
            - m[12] * m[7] * m[9];
        inv[12] = -m[4] * m[9] * m[14] + m[4] * m[10] * m[13]
            + m[8] * m[5] * m[14]
            - m[8] * m[6] * m[13]
            - m[12] * m[5] * m[10]
            + m[12] * m[6] * m[9];
        inv[1] = -m[1] * m[10] * m[15] + m[1] * m[11] * m[14]
            + m[9] * m[2] * m[15]
            - m[9] * m[3] * m[14]
            - m[13] * m[2] * m[11]
            + m[13] * m[3] * m[10];
        inv[5] = m[0] * m[10] * m[15] - m[0] * m[11] * m[14]
            - m[8] * m[2] * m[15]
            + m[8] * m[3] * m[14]
            + m[12] * m[2] * m[11]
            - m[12] * m[3] * m[10];
        inv[9] = -m[0] * m[9] * m[15] + m[0] * m[11] * m[13]
            + m[8] * m[1] * m[15]
            - m[8] * m[3] * m[13]
            - m[12] * m[1] * m[11]
            + m[12] * m[3] * m[9];
        inv[13] = m[0] * m[9] * m[14] - m[0] * m[10] * m[13]
            - m[8] * m[1] * m[14]
            + m[8] * m[2] * m[13]
            + m[12] * m[1] * m[10]
            - m[12] * m[2] * m[9];
        inv[2] = m[1] * m[6] * m[15] - m[1] * m[7] * m[14]
            - m[5] * m[2] * m[15]
            + m[5] * m[3] * m[14]
            + m[13] * m[2] * m[7]
            - m[13] * m[3] * m[6];
        inv[6] = -m[0] * m[6] * m[15] + m[0] * m[7] * m[14]
            + m[4] * m[2] * m[15]
            - m[4] * m[3] * m[14]
            - m[12] * m[2] * m[7]
            + m[12] * m[3] * m[6];
        inv[10] = m[0] * m[5] * m[15] - m[0] * m[7] * m[13]
            - m[4] * m[1] * m[15]
            + m[4] * m[3] * m[13]
            + m[12] * m[1] * m[7]
            - m[12] * m[3] * m[5];
        inv[14] = -m[0] * m[5] * m[14] + m[0] * m[6] * m[13]
            + m[4] * m[1] * m[14]
            - m[4] * m[2] * m[13]
            - m[12] * m[1] * m[6]
            + m[12] * m[2] * m[5];
        inv[3] = -m[1] * m[6] * m[11] + m[1] * m[7] * m[10]
            + m[5] * m[2] * m[11]
            - m[5] * m[3] * m[10]
            - m[9] * m[2] * m[7]
            + m[9] * m[3] * m[6];
        inv[7] = m[0] * m[6] * m[11] - m[0] * m[7] * m[10]
            - m[4] * m[2] * m[11]
            + m[4] * m[3] * m[10]
            + m[8] * m[2] * m[7]
            - m[8] * m[3] * m[6];
        inv[11] = -m[0] * m[5] * m[11] + m[0] * m[7] * m[9]
            + m[4] * m[1] * m[11]
            - m[4] * m[3] * m[9]
            - m[8] * m[1] * m[7]
            + m[8] * m[3] * m[5];
        inv[15] = m[0] * m[5] * m[10] - m[0] * m[6] * m[9]
            - m[4] * m[1] * m[10]
            + m[4] * m[2] * m[9]
            + m[8] * m[1] * m[6]
            - m[8] * m[2] * m[5];
        double det = m[0] * inv[0] + m[1] * inv[4] + m[2] * inv[8] + m[3] * inv[12];
        if (Math.abs(det) < 1e-12) {
            return null;
        }
        for (int i = 0; i < 16; i++) inv[i] /= det;
        return inv;
    }

    // ---- drawing, in the world ----

    /** Draws the open editor's handles over the world, and keeps the camera for picking. */
    public static final class Renderer {

        @SubscribeEvent
        public void onRenderWorldLast(RenderWorldLastEvent event) {
            PoseEditor editor = open;
            if (editor == null) {
                return;
            }
            MODELVIEW.clear();
            PROJECTION.clear();
            VIEWPORT.clear();
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODELVIEW);
            GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PROJECTION);
            GL11.glGetInteger(GL11.GL_VIEWPORT, VIEWPORT);
            cameraX = RenderManager.renderPosX;
            cameraY = RenderManager.renderPosY;
            cameraZ = RenderManager.renderPosZ;
            captured = true;
            EntityLiving mob = editor.mob();
            if (mob != null) {
                editor.draw(mob, event.partialTicks);
            }
        }
    }

    private void draw(EntityLiving mob, float partial) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        GL11.glTranslated(-cameraX, -cameraY, -cameraZ);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glLineWidth(3);
        double s = size(mob);
        int[] colors = { 0xFF4040, 0x40FF40, 0x4080FF, 0xFFFF40, 0x40FFFF, 0xFF4040, 0x40FF40, 0x4080FF };
        for (Handle handle : Handle.values()) {
            if (handle.name()
                .startsWith("BONE") && bone == null) {
                continue;
            }
            double[][] frame = frame(handle, mob, partial);
            boolean lit = handle == hovered || handle == dragging;
            int color = lit ? 0xFFFFFF : colors[handle.ordinal()];
            if (frame[2] == null) {
                double[] end = add(frame[0], scale(frame[1], s * 1.2));
                line(frame[0], end, color);
                box(end, s * .06, color);
            } else {
                ring(frame[0], frame[1], frame[2], ringRadius(handle, mob, frame[0]), color);
            }
        }
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    private static void line(double[] a, double[] b, int color) {
        Tessellator t = Tessellator.instance;
        t.startDrawing(GL11.GL_LINES);
        t.setColorRGBA_I(color, 230);
        t.addVertex(a[0], a[1], a[2]);
        t.addVertex(b[0], b[1], b[2]);
        t.draw();
    }

    private static void ring(double[] c, double[] a, double[] b, double radius, int color) {
        Tessellator t = Tessellator.instance;
        t.startDrawing(GL11.GL_LINE_LOOP);
        t.setColorRGBA_I(color, 230);
        for (int i = 0; i < 64; i++) {
            double angle = i * Math.PI * 2 / 64, ca = Math.cos(angle) * radius, sa = Math.sin(angle) * radius;
            t.addVertex(c[0] + a[0] * ca + b[0] * sa, c[1] + a[1] * ca + b[1] * sa, c[2] + a[2] * ca + b[2] * sa);
        }
        t.draw();
    }

    private static void box(double[] c, double h, int color) {
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        t.setColorRGBA_I(color, 230);
        double x0 = c[0] - h, x1 = c[0] + h, y0 = c[1] - h, y1 = c[1] + h, z0 = c[2] - h, z1 = c[2] + h;
        double[][] faces = { { x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0 },
            { x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1 }, { x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0 },
            { x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0 }, { x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1 },
            { x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1 } };
        for (double[] f : faces) for (int i = 0; i < 12; i += 3) t.addVertex(f[i], f[i + 1], f[i + 2]);
        t.draw();
    }

    // ---- small vector sums ----

    private static double[] add(double[] a, double[] b) {
        return new double[] { a[0] + b[0], a[1] + b[1], a[2] + b[2] };
    }

    private static double[] sub(double[] a, double[] b) {
        return new double[] { a[0] - b[0], a[1] - b[1], a[2] - b[2] };
    }

    private static double[] scale(double[] a, double s) {
        return new double[] { a[0] * s, a[1] * s, a[2] * s };
    }

    private static double[] neg(double[] a) {
        return scale(a, -1);
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[] { a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0] };
    }

    private static double length(double[] a) {
        return Math.sqrt(dot(a, a));
    }

    /** Where a ray meets a plane through a point, or null. */
    private static double[] onPlane(double[][] ray, double[] point, double[] normal) {
        double along = dot(ray[1], normal);
        if (Math.abs(along) < 1e-6) {
            return null;
        }
        double t = dot(sub(point, ray[0]), normal) / along;
        return t < 0 ? null : add(ray[0], scale(ray[1], t));
    }

    /** How far a point is from a ray. */
    private static double pointDistance(double[][] ray, double[] p) {
        double[] d = sub(p, ray[0]);
        double t = Math.max(0, dot(d, ray[1]));
        return length(sub(d, scale(ray[1], t)));
    }

    /** How far a segment is from a ray, sampled along the segment. */
    private static double segmentDistance(double[][] ray, double[] a, double[] b) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i <= 20; i++) {
            double[] p = add(a, scale(sub(b, a), i / 20.0));
            best = Math.min(best, pointDistance(ray, p));
        }
        return best;
    }

    /** How far along a line through {@code point} along {@code dir} the ray passes nearest it. */
    private static double alongLine(double[][] ray, double[] point, double[] dir) {
        double[] w = sub(ray[0], point);
        double a = dot(dir, dir), b = dot(dir, ray[1]), c = dot(ray[1], ray[1]), d = dot(dir, w), e = dot(ray[1], w);
        double denom = a * c - b * b;
        if (Math.abs(denom) < 1e-9) {
            return Double.NaN;
        }
        return (d * c - b * e) / denom;
    }
}
