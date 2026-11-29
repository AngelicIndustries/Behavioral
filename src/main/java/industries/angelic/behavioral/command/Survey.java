package industries.angelic.behavioral.command;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.ai.EntityJumpHelper;
import net.minecraft.entity.ai.EntityLookHelper;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.world.World;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import cpw.mods.fml.common.registry.EntityRegistry;
import industries.angelic.behavioral.host.Replacements;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityLivingBase;

/**
 * A porting inventory of every registered mob: its mod, which AI path it takes, its goals, any helpers of its own,
 * what it overrides, whether its {@code onLivingUpdate} turns or moves it outside the AI tick (read from its
 * bytecode), its parts, what Behavioral does with it now, and a suggested route. Each mob is built once in the world
 * without being spawned. Written as CSV, one mob per line.
 */
final class Survey {

    private static final Set<String> ON_LIVING_UPDATE = names("onLivingUpdate", "func_70636_d");
    private static final Set<String> TURN_FIELDS = names(
        "rotationYaw",
        "field_70177_z",
        "rotationYawHead",
        "field_70759_as",
        "renderYawOffset",
        "field_70761_aq");
    private static final Set<String> MOTION_FIELDS = names(
        "motionX",
        "field_70159_w",
        "motionY",
        "field_70181_x",
        "motionZ",
        "field_70179_y");
    private static final Set<String> FACE_METHODS = names("faceEntity", "func_70625_a");
    private static final Set<String> OVERRIDES = names(
        "updateAITasks",
        "func_70619_bc",
        "updateEntityActionState",
        "func_70626_be",
        "moveEntityWithHeading",
        "func_70612_e");

    private Survey() {}

    private static Set<String> names(String... names) {
        return new HashSet<>(Arrays.asList(names));
    }

    /** One mob's findings. */
    static final class Row {

        String name;
        String mod;
        String className;
        String ai = "?";
        String goals = "";
        String targets = "";
        String helpers = "";
        String overrides = "";
        boolean turnsInUpdate;
        boolean movesInUpdate;
        boolean ownUpdate;
        int parts;
        String replacement = "";
        String route = "";
        String error = "";
    }

    /** Surveys every registered mob class and writes the CSV; returns the rows. */
    static List<Row> run(World world, File out) throws IOException {
        List<Row> rows = new ArrayList<>();
        Map<String, Class<?>> classes = new TreeMap<>();
        for (Object o : EntityList.stringToClassMapping.entrySet()) {
            Map.Entry<?, ?> entry = (Map.Entry<?, ?>) o;
            Object type = entry.getValue();
            // Abstract bases such as vanilla's "Mob" and "Monster" are registered too; there is nothing to port.
            if (type instanceof Class && EntityLiving.class.isAssignableFrom((Class<?>) type)
                && !java.lang.reflect.Modifier.isAbstract(((Class<?>) type).getModifiers())) {
                classes.put((String) entry.getKey(), (Class<?>) type);
            }
        }
        for (Map.Entry<String, Class<?>> entry : classes.entrySet()) {
            rows.add(survey(world, entry.getKey(), entry.getValue()));
        }
        try (PrintWriter writer = new PrintWriter(out, StandardCharsets.UTF_8.name())) {
            writer.println(
                "name,mod,class,ai,goals,targets,helpers,overrides,turnsInUpdate,movesInUpdate,ownUpdate,parts,replacement,route,error");
            for (Row row : rows) {
                writer.println(
                    String.join(
                        ",",
                        csv(row.name),
                        csv(row.mod),
                        csv(row.className),
                        csv(row.ai),
                        csv(row.goals),
                        csv(row.targets),
                        csv(row.helpers),
                        csv(row.overrides),
                        String.valueOf(row.turnsInUpdate),
                        String.valueOf(row.movesInUpdate),
                        String.valueOf(row.ownUpdate),
                        String.valueOf(row.parts),
                        csv(row.replacement),
                        csv(row.route),
                        csv(row.error)));
            }
        }
        return rows;
    }

    private static Row survey(World world, String name, Class<?> type) {
        Row row = new Row();
        row.name = name;
        row.className = type.getName();
        row.mod = modOf(type);
        Replacements.Replacement<?> replacement = findReplacement(type);
        row.replacement = replacement == null ? "" : replacement.name() + (replacement.isEnabled() ? "" : " (off)");
        scanBytecode(row, type);
        row.overrides = String.join(" ", overrides(type));
        try {
            EntityLiving mob = (EntityLiving) type.getConstructor(World.class)
                .newInstance(world);
            row.ai = ((AccessorEntityLivingBase) mob).behavioral$isAIEnabled() ? "new" : "old";
            row.goals = goals(mob.tasks);
            row.targets = goals(mob.targetTasks);
            List<String> helpers = new ArrayList<>();
            if (mob.getMoveHelper()
                .getClass() != EntityMoveHelper.class) {
                helpers.add(
                    "move:" + mob.getMoveHelper()
                        .getClass()
                        .getSimpleName());
            }
            if (mob.getLookHelper()
                .getClass() != EntityLookHelper.class) {
                helpers.add(
                    "look:" + mob.getLookHelper()
                        .getClass()
                        .getSimpleName());
            }
            if (mob.getJumpHelper()
                .getClass() != EntityJumpHelper.class) {
                helpers.add(
                    "jump:" + mob.getJumpHelper()
                        .getClass()
                        .getSimpleName());
            }
            row.helpers = String.join(" ", helpers);
            Entity[] parts = mob.getParts();
            row.parts = parts == null ? 0 : parts.length;
        } catch (Throwable e) {
            row.error = e.getClass()
                .getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
        }
        row.route = route(row);
        return row;
    }

    /** A suggested way to put the mob on Behavioral, from what the survey found. */
    static String route(Row row) {
        if (row.replacement.length() > 0 && !row.replacement.startsWith("bridge.")) {
            return "ported";
        }
        if (row.ownUpdate) {
            return "own update, no AI tick: needs a mixin into its update to port";
        }
        List<String> steps = new ArrayList<>();
        if ("old".equals(row.ai)) {
            steps.add("bridge (old AI), then port with CreatureOldAi policies");
        } else if ("new".equals(row.ai)) {
            boolean vanillaGoals = onlyVanilla(row.goals) && onlyVanilla(row.targets);
            steps.add(
                vanillaGoals ? "bridge, or port line by line from the vanilla goal library"
                    : "bridge, then port its own goals one at a time");
        } else {
            steps.add("survey failed; check by hand");
        }
        if (row.helpers.length() > 0) {
            steps.add("its own helpers become a motor");
        }
        if (row.turnsInUpdate) {
            steps.add("a mixin to stop onLivingUpdate turning it while ported");
        }
        if (row.parts > 0) {
            steps.add("parts on SegmentedBody");
        }
        return String.join("; ", steps);
    }

    private static boolean onlyVanilla(String goals) {
        if (goals.isEmpty()) {
            return true;
        }
        for (String goal : goals.split(" ")) {
            if (!goal.contains(":EntityAI")) {
                return false;
            }
        }
        return true;
    }

    private static String goals(EntityAITasks tasks) {
        List<String> names = new ArrayList<>();
        for (Object o : tasks.taskEntries) {
            EntityAITasks.EntityAITaskEntry entry = (EntityAITasks.EntityAITaskEntry) o;
            names.add(
                entry.priority + ":"
                    + entry.action.getClass()
                        .getSimpleName());
        }
        return String.join(" ", names);
    }

    private static Replacements.Replacement<?> findReplacement(Class<?> type) {
        for (Replacements.Replacement<?> replacement : Replacements.all()) {
            if (replacement.type() == type) {
                return replacement;
            }
        }
        return null;
    }

    private static String modOf(Class<?> type) {
        try {
            EntityRegistry.EntityRegistration registration = EntityRegistry.instance()
                .lookupModSpawn(type.asSubclass(Entity.class), false);
            if (registration != null) {
                return registration.getContainer()
                    .getModId();
            }
        } catch (RuntimeException ignored) {
            // Fall through to the package.
        }
        return type.getName()
            .startsWith("net.minecraft.") ? "minecraft" : "?";
    }

    /** Methods declared by the class or its non-vanilla superclasses that decide how it moves. */
    private static List<String> overrides(Class<?> type) {
        List<String> found = new ArrayList<>();
        for (Class<?> c = type; c != null && !c.getName()
            .startsWith("net.minecraft.entity.EntityLiving"); c = c.getSuperclass()) {
            for (java.lang.reflect.Method method : c.getDeclaredMethods()) {
                if (OVERRIDES.contains(method.getName()) && !found.contains(simple(method.getName()))) {
                    found.add(simple(method.getName()));
                }
            }
            if (c.getName()
                .startsWith("net.minecraft.")) {
                break;
            }
        }
        return found;
    }

    private static String simple(String method) {
        switch (method) {
            case "func_70619_bc":
                return "updateAITasks";
            case "func_70626_be":
                return "updateEntityActionState";
            case "func_70612_e":
                return "moveEntityWithHeading";
            default:
                return method;
        }
    }

    /**
     * Reads {@code onLivingUpdate} in the class and its mod superclasses: whether it writes rotation or motion or
     * turns to face something, and whether the nearest one calls its superclass's, without which no AI tick runs.
     */
    private static void scanBytecode(Row row, Class<?> type) {
        boolean nearest = true;
        for (Class<?> c = type; c != null && c != EntityLiving.class; c = c.getSuperclass()) {
            Boolean callsSuper = scanClass(row, c);
            if (callsSuper != null && nearest) {
                row.ownUpdate = !callsSuper;
                nearest = false;
            }
            if (c.getName()
                .startsWith("net.minecraft.")) {
                break;
            }
        }
    }

    /**
     * The class's bytes as the game sees them. In a released game vanilla's classes sit obfuscated in the jar, so
     * those come from the launch class loader by their obfuscated name, through its transformers.
     */
    private static byte[] classBytes(Class<?> type) throws IOException {
        String resource = "/" + type.getName()
            .replace('.', '/') + ".class";
        try (InputStream in = type.getResourceAsStream(resource)) {
            if (in != null) {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                for (int n; (n = in.read(buffer)) > 0;) {
                    out.write(buffer, 0, n);
                }
                return out.toByteArray();
            }
        }
        try {
            String obfuscated = cpw.mods.fml.common.asm.transformers.deobf.FMLDeobfuscatingRemapper.INSTANCE
                .unmap(
                    type.getName()
                        .replace('.', '/'))
                .replace('/', '.');
            byte[] raw = net.minecraft.launchwrapper.Launch.classLoader.getClassBytes(obfuscated);
            if (raw == null) {
                return null;
            }
            java.lang.reflect.Method transform = net.minecraft.launchwrapper.LaunchClassLoader.class
                .getDeclaredMethod("runTransformers", String.class, String.class, byte[].class);
            transform.setAccessible(true);
            return (byte[]) transform
                .invoke(net.minecraft.launchwrapper.Launch.classLoader, obfuscated, type.getName(), raw);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** Scans one class's {@code onLivingUpdate}; returns whether it calls the superclass's, or null without one. */
    private static Boolean scanClass(Row row, Class<?> type) {
        try {
            byte[] bytes = classBytes(type);
            if (bytes == null) {
                return null;
            }
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, ClassReader.SKIP_FRAMES);
            for (MethodNode method : node.methods) {
                if (!ON_LIVING_UPDATE.contains(method.name) || !"()V".equals(method.desc)) {
                    continue;
                }
                boolean callsSuper = false;
                for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof FieldInsnNode && insn.getOpcode() == Opcodes.PUTFIELD) {
                        String field = ((FieldInsnNode) insn).name;
                        row.turnsInUpdate |= TURN_FIELDS.contains(field);
                        row.movesInUpdate |= MOTION_FIELDS.contains(field);
                    } else if (insn instanceof MethodInsnNode) {
                        MethodInsnNode call = (MethodInsnNode) insn;
                        row.turnsInUpdate |= FACE_METHODS.contains(call.name);
                        if (insn.getOpcode() == Opcodes.INVOKESPECIAL && ON_LIVING_UPDATE.contains(call.name)) {
                            callsSuper = true;
                        }
                    }
                }
                return callsSuper;
            }
            return null;
        } catch (IOException | RuntimeException e) {
            row.error = "bytecode: " + e.getClass()
                .getSimpleName();
            return null;
        }
    }

    private static String csv(String value) {
        String v = value == null ? "" : value;
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    /** Counts of mobs per suggested route's first step, for the chat summary. */
    static Map<String, Integer> summary(List<Row> rows) {
        Map<String, Integer> counts = new TreeMap<>();
        for (Row row : rows) {
            String first = row.route.split(";")[0].toLowerCase(Locale.ROOT);
            counts.merge(first, 1, Integer::sum);
        }
        return counts;
    }
}
