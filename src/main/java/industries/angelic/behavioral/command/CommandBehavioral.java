package industries.angelic.behavioral.command;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import cpw.mods.fml.common.Loader;
import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.core.tune.Param;
import industries.angelic.behavioral.core.tune.Relation;
import industries.angelic.behavioral.core.tune.Tuning;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.entity.tune.TuningFiles;
import industries.angelic.behavioral.gametest.GameTestRunner;
import industries.angelic.behavioral.gametest.GameTests;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.host.Replacements;
import industries.angelic.behavioral.inspect.BannerText;
import industries.angelic.behavioral.inspect.Banners;
import industries.angelic.behavioral.inspect.Dumps;
import industries.angelic.behavioral.inspect.Traits;
import industries.angelic.behavioral.testmob.EntityTestCow;

/** Inspects behaviour-driven entities: list them, stream one's trace to the HUD, or dump its trace to a file. */
public final class CommandBehavioral extends CommandBase {

    private static final double WATCH_RANGE = 32;
    private static final int MAX_REPORT_LINES = 20;

    @Override
    public String getCommandName() {
        return "behavioral";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/behavioral <test [all|name|stop] | traits [id] | toggle <activity> [id] | banners [id] | watch [id] | unwatch | spawn [count] | "
            + "set <key> <value|clear> | report | dump [id] | replace [name|all on|off] | bridge <entity> | mobs [filter] | reload | tuning [mod/mob] | survey>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 0) {
            throw new WrongUsageException(getCommandUsage(sender));
        }
        switch (args[0]) {
            case "report":
                report(sender);
                break;
            case "survey":
                survey(sender);
                break;
            case "watch":
                watch(sender, args);
                break;
            case "unwatch":
                Brain.unwatch(getCommandSenderAsPlayer(sender));
                send(sender, "Stopped watching.");
                break;
            case "dump":
                dump(sender, args);
                break;
            case "spawn":
                spawn(sender, args);
                break;
            case "set":
                set(sender, args);
                break;
            case "test":
                test(sender, args);
                break;
            case "traits":
                traits(sender, target(sender, args, 1));
                break;
            case "toggle":
                toggle(sender, args);
                break;
            case "replace":
                replace(sender, args);
                break;
            case "reload":
                for (String line : TuningFiles.loadAll(
                    Loader.instance()
                        .getConfigDir())) {
                    send(sender, line);
                }
                send(sender, "Tuning reloaded.");
                break;
            case "tuning":
                tuning(sender, args);
                break;
            case "bridge":
                bridge(sender, args);
                break;
            case "mobs":
                mobs(sender, args);
                break;
            case "banners":
                if (args.length > 1) {
                    // Print one entity's banner as plain text, e.g. from the server console.
                    for (String line : BannerText.lines(target(sender, args, 1))) {
                        send(sender, BannerText.plain(line));
                    }
                } else {
                    send(
                        sender,
                        Banners.toggle(getCommandSenderAsPlayer(sender)) ? "Banners on for mobs within 24 blocks."
                            : "Banners off.");
                }
                break;
            default:
                throw new WrongUsageException(getCommandUsage(sender));
        }
    }

    @Override
    @SuppressWarnings("rawtypes")
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        return args.length == 1
            ? getListOfStringsMatchingLastWord(
                args,
                "report",
                "watch",
                "unwatch",
                "dump",
                "spawn",
                "set",
                "test",
                "traits",
                "toggle",
                "banners",
                "replace",
                "bridge",
                "mobs",
                "reload",
                "tuning")
            : args.length == 2 && args[0].equals("replace") ? getListOfStringsMatchingLastWord(args, replacementNames())
                : null;
    }

    private static String[] replacementNames() {
        List<String> names = new ArrayList<>();
        for (Replacements.Replacement<?> replacement : Replacements.all()) {
            if (replacement.isSwitchable()) {
                names.add(replacement.name());
            }
        }
        return names.toArray(new String[0]);
    }

    /** Lists the tunings, or one tuning's parameters and relations and their values now. */
    private static void tuning(ICommandSender sender, String[] args) {
        for (Tuning tuning : Tuning.all()) {
            if (args.length > 1 && !tuning.id()
                .equals(args[1])) {
                continue;
            }
            send(sender, EnumChatFormatting.YELLOW + tuning.id());
            if (args.length > 1) {
                for (Param param : tuning.params()) {
                    send(
                        sender,
                        (param.isDefault() ? EnumChatFormatting.GRAY : EnumChatFormatting.WHITE) + "  " + param);
                }
                for (Relation relation : tuning.relations()) {
                    send(
                        sender,
                        (relation.isDefault() ? EnumChatFormatting.GRAY : EnumChatFormatting.WHITE) + "  " + relation);
                }
            }
        }
    }

    /** Lists the replacements, or turns one on or off for mobs loaded now and later. */
    private static void replace(ICommandSender sender, String[] args) {
        if (args.length == 1) {
            for (Replacements.Replacement<?> replacement : Replacements.all()) {
                send(
                    sender,
                    (!replacement.isSwitchable() ? EnumChatFormatting.AQUA + "own "
                        : replacement.isEnabled() ? EnumChatFormatting.GREEN + "on  "
                            : EnumChatFormatting.GRAY + "off ")
                        + EnumChatFormatting.WHITE
                        + replacement.name()
                        + EnumChatFormatting.GRAY
                        + " "
                        + replacement.type()
                            .getSimpleName());
            }
            return;
        }
        if (args.length >= 3 && args[1].equals("all") && (args[2].equals("on") || args[2].equals("off"))) {
            int mobs = 0;
            for (Replacements.Replacement<?> each : Replacements.all()) {
                if (each.isSwitchable()) {
                    each.setEnabled(args[2].equals("on"));
                    mobs += Hosts.reresolve(each.type());
                }
            }
            send(sender, "Every replacement " + args[2] + ", " + mobs + " loaded mobs switched over");
            return;
        }
        Replacements.Replacement<?> replacement = Replacements.named(args[1]);
        if (replacement == null || !replacement.isSwitchable()
            || args.length < 3
            || !(args[2].equals("on") || args[2].equals("off"))) {
            throw new WrongUsageException("/behavioral replace <name|all> <on|off>");
        }
        replacement.setEnabled(args[2].equals("on"));
        int mobs = Hosts.reresolve(replacement.type());
        send(sender, replacement.name() + " " + args[2] + ", " + mobs + " loaded mobs switched over");
    }

    /** Lists the names of living entities, as /summon and the bridge take them, containing {@code filter}. */
    private static void mobs(ICommandSender sender, String[] args) {
        String filter = args.length > 1 ? args[1].toLowerCase(java.util.Locale.ROOT) : "";
        List<String> names = new ArrayList<>();
        for (Object o : net.minecraft.entity.EntityList.stringToClassMapping.entrySet()) {
            java.util.Map.Entry<?, ?> entry = (java.util.Map.Entry<?, ?>) o;
            if (entry.getValue() instanceof Class && EntityLiving.class.isAssignableFrom((Class<?>) entry.getValue())
                && entry.getKey()
                    .toString()
                    .toLowerCase(java.util.Locale.ROOT)
                    .contains(filter)) {
                names.add(
                    entry.getKey()
                        .toString());
            }
        }
        java.util.Collections.sort(names);
        send(sender, names.size() + " mobs: " + String.join(", ", names));
    }

    /** Runs a mob's own AI inside a brain until the server stops; the config's bridge list makes it stay. */
    @SuppressWarnings("unchecked")
    private static void bridge(ICommandSender sender, String[] args) {
        if (args.length < 2) {
            throw new WrongUsageException("/behavioral bridge <entity name>");
        }
        // Some mods' names have spaces, such as "TwilightForest.Wild Boar".
        String name = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
        Object type = net.minecraft.entity.EntityList.stringToClassMapping.get(name);
        if (!(type instanceof Class) || !EntityLiving.class.isAssignableFrom((Class<?>) type)) {
            throw new WrongUsageException("No mob named " + name);
        }
        Replacements.Replacement<?> bridge = Replacements.bridge(name, (Class<? extends EntityLiving>) type);
        if (bridge == null) {
            send(sender, name + " already has a replacement; see /behavioral replace");
            return;
        }
        int mobs = Hosts.reresolve(bridge.type());
        send(sender, "Bridged " + name + ", " + mobs + " loaded mobs switched over");
    }

    /** Writes the porting inventory of every registered mob and says how many go which way. */
    private void survey(ICommandSender sender) {
        java.io.File out = net.minecraft.server.MinecraftServer.getServer()
            .getFile("behavioral-survey.csv");
        try {
            java.util.List<Survey.Row> rows = Survey.run(sender.getEntityWorld(), out);
            send(sender, rows.size() + " mobs surveyed into " + out.getName() + ":");
            for (java.util.Map.Entry<String, Integer> entry : Survey.summary(rows)
                .entrySet()) {
                send(sender, entry.getValue() + "  " + entry.getKey());
            }
        } catch (java.io.IOException e) {
            throw new CommandException("Couldn't write " + out + ": " + e.getMessage());
        }
    }

    private void report(ICommandSender sender) {
        List<Brain<?>> brains = allBrains();
        if (brains.isEmpty()) {
            send(sender, "No behaviour-driven entities are loaded.");
            return;
        }
        for (int i = 0; i < brains.size() && i < MAX_REPORT_LINES; i++) {
            send(
                sender,
                brains.get(i)
                    .describe());
        }
        if (brains.size() > MAX_REPORT_LINES) {
            send(sender, "... and " + (brains.size() - MAX_REPORT_LINES) + " more");
        }
        long total = 0;
        long worst = 0;
        for (Brain<?> brain : brains) {
            total += brain.costNanos();
            worst = Math.max(worst, brain.peakNanos());
        }
        send(
            sender,
            String.format(
                java.util.Locale.ROOT,
                "%d brains, %.2f ms a tick together, slowest tick %.2f ms",
                brains.size(),
                total / 1e6,
                worst / 1e6));
        send(
            sender,
            "Path search budget: "
                + industries.angelic.behavioral.entity.nav.SearchBudgets.of(sender.getEntityWorld()));
    }

    private void watch(ICommandSender sender, String[] args) {
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        Brain<?> brain = args.length > 1 ? brainById(player.worldObj, parseInt(sender, args[1])) : nearest(player);
        if (brain == null) {
            throw new CommandException("No behaviour-driven entity found.");
        }
        brain.watch(player);
        send(sender, "Watching " + brain.describe());
    }

    private void dump(ICommandSender sender, String[] args) {
        Brain<?> brain;
        if (args.length > 1) {
            int id = parseInt(sender, args[1]);
            brain = null;
            for (WorldServer world : MinecraftServer.getServer().worldServers) {
                brain = brainById(world, id);
                if (brain != null) {
                    break;
                }
            }
        } else {
            brain = Brain.watchedBy(getCommandSenderAsPlayer(sender));
        }
        if (brain == null) {
            throw new CommandException("No behaviour-driven entity found. Watch one or pass its id.");
        }
        File file;
        try {
            file = Dumps.write(brain);
        } catch (IOException e) {
            throw new CommandException("Couldn't write the trace: " + e.getMessage());
        }
        if (file == null) {
            send(sender, "Started recording " + brain.describe() + ". Dump again in a moment.");
        } else {
            send(
                sender,
                "Wrote " + brain.records()
                    .size() + " records to " + file.getPath());
        }
    }

    /** Lists the game tests as clickable chips, runs some, or stops the run. */
    private void test(ICommandSender sender, String[] args) {
        if (args.length < 2) {
            IChatComponent line = new ChatComponentText(EnumChatFormatting.YELLOW + "Game tests ");
            line.appendSibling(chip("[all]", "/behavioral test all", "Run every game test"));
            for (GameTests.Definition definition : GameTests.all()) {
                line.appendSibling(new ChatComponentText(" "));
                line.appendSibling(
                    chip(
                        "[" + definition.name.substring(definition.name.indexOf('.') + 1) + "]",
                        "/behavioral test " + definition.name,
                        definition.name + (definition.description.isEmpty() ? "" : "\n" + definition.description)));
            }
            sender.addChatMessage(line);
            return;
        }
        if (args[1].equals("stop")) {
            GameTestRunner.stop();
            return;
        }
        List<GameTests.Definition> tests = GameTests.matching(args[1]);
        if (tests.isEmpty()) {
            throw new CommandException("No game test matches " + args[1]);
        }
        if (!GameTestRunner.start(tests, sender, false)) {
            throw new CommandException("Game tests are already running; /behavioral test stop");
        }
    }

    private static IChatComponent chip(String text, String command, String hover) {
        ChatComponentText chip = new ChatComponentText(text);
        chip.getChatStyle()
            .setColor(EnumChatFormatting.AQUA)
            .setChatClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
            .setChatHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ChatComponentText(hover)));
        return chip;
    }

    private void traits(ICommandSender sender, Brain<?> brain) {
        boolean bannersOn = sender instanceof EntityPlayerMP && Banners.isOn((EntityPlayerMP) sender);
        for (IChatComponent line : Traits.lines(brain, bannersOn)) {
            sender.addChatMessage(line);
        }
    }

    /** Turns an activity off or on, then shows the chips again so they can be clicked repeatedly. */
    private void toggle(ICommandSender sender, String[] args) {
        if (args.length < 2) {
            throw new WrongUsageException("/behavioral toggle <activity> [entityId]");
        }
        Brain<?> brain = target(sender, args, 2);
        try {
            brain.toggleActivity(args[1]);
        } catch (IllegalArgumentException e) {
            throw new CommandException(e.getMessage());
        }
        traits(sender, brain);
    }

    /** The entity given by id at {@code args[index]}, else the one the sender watches, else the nearest. */
    private Brain<?> target(ICommandSender sender, String[] args, int index) {
        Brain<?> brain = null;
        if (args.length > index) {
            int id = parseInt(sender, args[index]);
            for (WorldServer world : MinecraftServer.getServer().worldServers) {
                brain = brainById(world, id);
                if (brain != null) {
                    break;
                }
            }
        } else if (sender instanceof EntityPlayerMP) {
            brain = Brain.watchedBy((EntityPlayerMP) sender);
            if (brain == null) {
                brain = nearest((EntityPlayerMP) sender);
            }
        }
        if (brain == null) {
            throw new CommandException("No behaviour-driven entity found. Pass its id, or watch or stand near one.");
        }
        return brain;
    }

    /** Sets a memory entry of the watched entity, e.g. {@code /behavioral set hunger 1}. */
    private void set(ICommandSender sender, String[] args) {
        if (args.length != 3) {
            throw new WrongUsageException("/behavioral set <key> <value|clear>");
        }
        Brain<?> brain = Brain.watchedBy(getCommandSenderAsPlayer(sender));
        if (brain == null) {
            throw new CommandException("Watch an entity first.");
        }
        try {
            send(sender, brain.setMemory(args[1], args[2]));
        } catch (IllegalArgumentException e) {
            throw new CommandException(e.getMessage());
        }
    }

    /** Spawns test cows around the sender, or around the overworld spawn from the console. */
    private void spawn(ICommandSender sender, String[] args) {
        if (!Behavioral.testEntitiesEnabled()) {
            throw new CommandException("Test mobs are disabled; see enableTestEntities in the config.");
        }
        int count = args.length > 1 ? parseIntBounded(sender, args[1], 1, 32) : 1;
        World world;
        double x;
        double z;
        if (sender instanceof Entity) {
            Entity entity = (Entity) sender;
            world = entity.worldObj;
            x = entity.posX;
            z = entity.posZ;
        } else {
            world = MinecraftServer.getServer()
                .worldServerForDimension(0);
            ChunkCoordinates spawn = world.getSpawnPoint();
            x = spawn.posX + 0.5;
            z = spawn.posZ + 0.5;
        }
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count;
            double cx = x + Math.cos(angle) * 4;
            double cz = z + Math.sin(angle) * 4;
            int y = world.getTopSolidOrLiquidBlock(MathHelper.floor_double(cx), MathHelper.floor_double(cz));
            EntityTestCow cow = new EntityTestCow(world);
            cow.setLocationAndAngles(cx, y, cz, world.rand.nextFloat() * 360f, 0f);
            world.spawnEntityInWorld(cow);
            send(
                sender,
                "Spawned " + cow.behavioralBrain()
                    .describe());
        }
    }

    private static List<Brain<?>> allBrains() {
        List<Brain<?>> brains = new ArrayList<>();
        for (WorldServer world : MinecraftServer.getServer().worldServers) {
            for (Object o : world.loadedEntityList) {
                Brain<?> brain = o instanceof Entity ? Hosts.brainOf((Entity) o) : null;
                if (brain != null) {
                    brains.add(brain);
                }
            }
        }
        return brains;
    }

    private static Brain<?> brainById(World world, int id) {
        Entity entity = world.getEntityByID(id);
        return entity == null ? null : Hosts.brainOf(entity);
    }

    private static Brain<?> nearest(EntityPlayerMP player) {
        Brain<?> best = null;
        double bestDistance = WATCH_RANGE * WATCH_RANGE;
        for (Object o : player.worldObj.loadedEntityList) {
            if (!(o instanceof Entity)) {
                continue;
            }
            double distance = player.getDistanceSqToEntity((Entity) o);
            Brain<?> brain = distance < bestDistance ? Hosts.brainOf((Entity) o) : null;
            if (brain != null && distance < bestDistance) {
                best = brain;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static void send(ICommandSender sender, String message) {
        sender.addChatMessage(new ChatComponentText(message));
    }
}
