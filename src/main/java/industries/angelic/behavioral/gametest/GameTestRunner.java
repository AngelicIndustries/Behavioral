package industries.angelic.behavioral.gametest;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.event.ClickEvent;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.WorldServer;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.core.trace.TraceRecord;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.host.Hosts;

/**
 * Runs game tests one at a time in an arena 40 blocks east of the overworld spawn, inside the spawn chunks so it is
 * always loaded. Before each test the arena is rebuilt as a flat grass floor with open air above, and cleared of
 * mobs; afterwards everything the test spawned is removed. A failed test writes the decision traces of its mobs to
 * {@code logs/behavioral/gametest/}. Every run writes a JUnit report to {@code gametest-results/}.
 * <p>
 * A headless run tries a failed test once more at once. A test that passes on its second try counts as passed but is
 * reported as flaky, with its first failure, so a timing margin that has grown too thin shows up without turning the
 * run red; a test that fails twice fails the run.
 */
public final class GameTestRunner {

    private static final int ARENA_OFFSET_X = 40;
    private static final int ARENA_RADIUS = 24;
    private static final int ARENA_HEIGHT = 10;
    private static final int PAUSE_TICKS = 10;

    private static GameTestRunner active;
    private static int exitCode = -1;

    private final Deque<GameTests.Definition> queue;
    private final List<Result> results = new ArrayList<>();
    /** The first failure of the test now on its second try, or null. */
    private String firstTry;
    private final ICommandSender reporter;
    private final boolean headless;
    private final int expected;
    private final WorldServer world;
    private final int originX;
    private final int originY;
    private final int originZ;
    private GameTests.Definition definition;
    private TestContext context;
    private long startedNanos;
    private static boolean detailWasEnabled;
    private final List<String> parityLines = new ArrayList<>();
    private int pause;

    private GameTestRunner(List<GameTests.Definition> tests, ICommandSender reporter, boolean headless) {
        this.queue = new ArrayDeque<>(tests);
        this.expected = tests.size();
        this.reporter = reporter;
        this.headless = headless;
        this.world = MinecraftServer.getServer()
            .worldServerForDimension(0);
        ChunkCoordinates spawn = world.getSpawnPoint();
        this.originX = spawn.posX + ARENA_OFFSET_X;
        this.originZ = spawn.posZ;
        this.originY = world.getTopSolidOrLiquidBlock(originX, originZ);
        if (headless) {
            // A quiet, steady world: nothing spawns on its own, it stays noon and dry.
            world.getGameRules()
                .setOrCreateGameRule("doMobSpawning", "false");
            world.getGameRules()
                .setOrCreateGameRule("doDaylightCycle", "false");
            world.getGameRules()
                .setOrCreateGameRule("mobGriefing", "false");
            world.setWorldTime(6000);
            clearWeather();
        }
    }

    /** Keeps the weather clear: a long run otherwise sees rain start, which wets and slows what it tests. */
    private void clearWeather() {
        net.minecraft.world.storage.WorldInfo info = world.getWorldInfo();
        info.setRaining(false);
        info.setRainTime(1_000_000);
        info.setThundering(false);
        info.setThunderTime(1_000_000);
    }

    public static boolean isRunning() {
        return active != null;
    }

    /**
     * Whether the server should tick as fast as it can: during a headless run, unless
     * {@code -Dbehavioral.gametest.realtime=true} asks for twenty ticks a second, as for watching one from a client.
     */
    public static boolean warps() {
        return active != null && active.headless && !REALTIME;
    }

    private static final boolean REALTIME = Boolean.getBoolean("behavioral.gametest.realtime");

    /** Starts a run; returns false if one is already running. */
    public static boolean start(List<GameTests.Definition> tests, ICommandSender reporter, boolean headless) {
        if (active != null) {
            return false;
        }
        active = new GameTestRunner(tests, reporter, headless);
        detailWasEnabled = industries.angelic.behavioral.entity.Detail.enabled;
        active.say(
            EnumChatFormatting.YELLOW + "Running "
                + tests.size()
                + " game test"
                + (tests.size() == 1 ? "" : "s")
                + " at "
                + active.originX
                + ", "
                + active.originY
                + ", "
                + active.originZ);
        return true;
    }

    public static void stop() {
        if (active != null) {
            active.queue.clear();
            if (active.context != null) {
                active.end("stopped");
            }
            active.finish();
        }
    }

    /** The exit code a finished headless run asks for, or -1. */
    public static int headlessExitCode() {
        return exitCode;
    }

    /** Ticks the active run after everything else in the server tick. */
    public static final class TickHandler {

        @SubscribeEvent
        public void onServerTick(TickEvent.ServerTickEvent event) {
            if (event.phase == TickEvent.Phase.END && active != null) {
                active.tick();
            }
        }
    }

    private void tick() {
        if (context == null) {
            if (pause > 0) {
                pause--;
            } else if (queue.isEmpty()) {
                finish();
            } else {
                begin(queue.poll());
            }
            return;
        }
        try {
            if (context.advance()) {
                end(null);
            } else if (context.tick() >= definition.timeout) {
                end(
                    "timed out after " + definition.timeout
                        + " ticks waiting for: "
                        + context.currentSequence()
                            .waitingFor());
            }
        } catch (GameTestFailure failure) {
            end(failure.getMessage());
        } catch (RuntimeException e) {
            Behavioral.LOG.error("Game test {} threw", definition.name, e);
            end(e.toString());
        }
    }

    private void begin(GameTests.Definition next) {
        definition = next;
        // Tests watch mobs from wherever their players stand, often far off or with none: brains think every tick
        // unless a test turns levels of detail on.
        industries.angelic.behavioral.entity.Detail.enabled = false;
        if (headless) {
            clearWeather();
        }
        buildArena();
        clearArena();
        context = new TestContext(next.name, world, originX, originY, originZ);
        startedNanos = System.nanoTime();
        try {
            next.setUp(context);
            if (context.currentSequence() == null) {
                end("the test set up no sequence");
            }
        } catch (GameTestFailure failure) {
            end(failure.getMessage());
        } catch (Throwable e) {
            Behavioral.LOG.error("Game test {} failed to set up", next.name, e);
            end(e.toString());
        }
    }

    private void end(String failure) {
        double seconds = (System.nanoTime() - startedNanos) / 1e9;
        long ticks = context.tick();
        if (failure != null) {
            dumpTraces();
        }
        for (TestPlayer player : context.players()) {
            player.remove();
        }
        for (Entity entity : context.spawned()) {
            entity.setDead();
        }
        context.restore();
        for (Parity parity : context.parities()) {
            parityLines.add(parity.summary());
        }
        clearArena();
        String flaky = firstTry;
        firstTry = null;
        boolean retry = failure != null && headless && flaky == null;
        if (retry) {
            firstTry = failure;
            queue.addFirst(definition);
        } else {
            results.add(new Result(definition.name, failure, flaky, seconds));
        }

        IChatComponent line = new ChatComponentText(
            retry ? EnumChatFormatting.YELLOW + "RETRY "
                : failure != null ? EnumChatFormatting.RED + "FAIL "
                    : flaky != null ? EnumChatFormatting.YELLOW + "FLAKY " : EnumChatFormatting.GREEN + "PASS ");
        line.appendSibling(new ChatComponentText(EnumChatFormatting.WHITE + definition.name));
        line.appendSibling(
            new ChatComponentText(
                EnumChatFormatting.GRAY + " "
                    + ticks
                    + " ticks"
                    + (failure == null ? "" : ": " + EnumChatFormatting.RED + failure)
                    + " "));
        IChatComponent rerun = new ChatComponentText(EnumChatFormatting.AQUA + "[rerun]");
        rerun.getChatStyle()
            .setChatClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/behavioral test " + definition.name));
        line.appendSibling(rerun);
        say(line);

        context = null;
        pause = PAUSE_TICKS;
    }

    private void finish() {
        active = null;
        industries.angelic.behavioral.entity.Detail.enabled = detailWasEnabled;
        buildArena();
        int failures = 0;
        List<String> flaky = new ArrayList<>();
        for (Result result : results) {
            if (result.failure != null) {
                failures++;
            } else if (result.flaky != null) {
                flaky.add(result.name);
            }
        }
        say(
            (failures == 0 ? EnumChatFormatting.GREEN : EnumChatFormatting.RED) + "Game tests: "
                + (results.size() - failures)
                + " passed"
                + (flaky.isEmpty() ? "" : " (" + flaky.size() + " flaky: " + String.join(", ", flaky) + ")")
                + ", "
                + failures
                + " failed");
        writeReport(failures);
        if (headless) {
            if (expected == 0) say(EnumChatFormatting.RED + "No game tests matched the filter");
            else if (results.size() != expected) say(EnumChatFormatting.RED + "Game tests stopped before completion");
            exitCode = failures == 0 && expected > 0 && results.size() == expected ? 0 : 1;
            MinecraftServer.getServer()
                .initiateShutdown();
        }
    }

    private void buildArena() {
        for (int x = -ARENA_RADIUS; x <= ARENA_RADIUS; x++) {
            for (int z = -ARENA_RADIUS; z <= ARENA_RADIUS; z++) {
                int bx = originX + x;
                int bz = originZ + z;
                world.setBlock(bx, originY - 3, bz, Blocks.dirt, 0, 2);
                world.setBlock(bx, originY - 2, bz, Blocks.dirt, 0, 2);
                world.setBlock(bx, originY - 1, bz, Blocks.grass, 0, 2);
                for (int y = 0; y < ARENA_HEIGHT; y++) {
                    world.setBlock(bx, originY + y, bz, Blocks.air, 0, 2);
                }
            }
        }
    }

    /**
     * Removes every entity near the arena but players. The box reaches well past the arena, since mobs leave it, a
     * fleeing villager by 16 blocks, and one left over would take part in the next test.
     */
    private void clearArena() {
        int reach = ARENA_RADIUS + 40;
        AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
            originX - reach,
            originY - 16,
            originZ - reach,
            originX + reach + 1,
            originY + ARENA_HEIGHT + 32,
            originZ + reach + 1);
        for (Object o : world.getEntitiesWithinAABB(Entity.class, box)) {
            if (!(o instanceof EntityPlayer)) {
                ((Entity) o).setDead();
            }
        }
    }

    private void dumpTraces() {
        File dir = MinecraftServer.getServer()
            .getFile("logs/behavioral/gametest");
        for (Entity entity : context.spawned()) {
            Brain<?> brain = Hosts.brainOf(entity);
            if (brain == null) {
                continue;
            }
            StringBuilder text = new StringBuilder(definition.name).append('\n')
                .append(brain.describe())
                .append('\n');
            for (TraceRecord record : brain.records()) {
                text.append('\n')
                    .append(record)
                    .append('\n');
            }
            File file = new File(dir, definition.name + "-" + entity.getEntityId() + ".txt");
            try {
                Files.createDirectories(dir.toPath());
                Files.write(
                    file.toPath(),
                    text.toString()
                        .getBytes(StandardCharsets.UTF_8));
                say(EnumChatFormatting.GRAY + "  trace: " + file.getPath());
            } catch (IOException e) {
                Behavioral.LOG.error("Couldn't write {}", file, e);
            }
        }
    }

    private void writeReport(int failures) {
        double total = 0;
        StringBuilder cases = new StringBuilder();
        for (Result result : results) {
            total += result.seconds;
            cases.append(
                String.format(
                    Locale.ROOT,
                    "  <testcase classname=\"behavioral.gametest\" name=\"%s\" time=\"%.3f\"",
                    xml(result.name),
                    result.seconds));
            if (result.failure == null && result.flaky == null) {
                cases.append("/>\n");
            } else if (result.failure == null) {
                cases.append(">\n    <system-out>flaky, passed on a second try after: ")
                    .append(xml(result.flaky))
                    .append("</system-out>\n  </testcase>\n");
            } else {
                cases.append(">\n    <failure message=\"")
                    .append(xml(result.failure))
                    .append("\"/>\n  </testcase>\n");
            }
        }
        String report = String.format(
            Locale.ROOT,
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<testsuite name=\"behavioral.gametest\" tests=\"%d\" failures=\"%d\" errors=\"0\" time=\"%.3f\">\n"
                + "%s</testsuite>\n",
            results.size(),
            failures,
            total,
            cases);
        File file = MinecraftServer.getServer()
            .getFile("gametest-results/TEST-behavioral-gametest.xml");
        try {
            Files.createDirectories(
                file.getParentFile()
                    .toPath());
            Files.write(file.toPath(), report.getBytes(StandardCharsets.UTF_8));
            if (!parityLines.isEmpty()) {
                File parity = new File(file.getParentFile(), "parity.txt");
                Files.write(parity.toPath(), (String.join("\n", parityLines) + "\n").getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            Behavioral.LOG.error("Couldn't write {}", file, e);
        }
    }

    private void say(String message) {
        say(new ChatComponentText(message));
    }

    private void say(IChatComponent message) {
        Behavioral.LOG.info(
            "[gametest] {}",
            message.getUnformattedText()
                .replaceAll("\u00a7.", ""));
        boolean reporterGone = reporter instanceof EntityPlayerMP
            && ((EntityPlayerMP) reporter).playerNetServerHandler == null;
        if (reporter != null && reporter != MinecraftServer.getServer() && !reporterGone) {
            reporter.addChatMessage(message);
        }
    }

    private static String xml(String text) {
        return text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("§", "");
    }

    private static final class Result {

        final String name;
        final String failure;
        /** For a test that passed on its second try, how it failed the first time. */
        final String flaky;
        final double seconds;

        Result(String name, String failure, String flaky, double seconds) {
            this.name = name;
            this.failure = failure;
            this.flaky = flaky;
            this.seconds = seconds;
        }
    }
}
