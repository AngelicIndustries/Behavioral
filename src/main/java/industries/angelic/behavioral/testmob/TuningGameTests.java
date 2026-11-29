package industries.angelic.behavioral.testmob;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import cpw.mods.fml.common.Loader;
import industries.angelic.behavioral.entity.tune.TuningFiles;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;

/** Tuning files changing a behaviour on a running server. */
public final class TuningGameTests {

    private TuningGameTests() {}

    @GameTest(timeout = 200, description = "a tuning file and a reload shrink how far the test cow notices players")
    public static void tuningChangesBehaviourLive(TestContext t) {
        File file = new File(
            Loader.instance()
                .getConfigDir(),
            "behavioral/behavioral/testcow.json");
        t.onEnd(() -> {
            file.delete();
            TuningFiles.loadAll(
                Loader.instance()
                    .getConfigDir());
        });
        EntityTestCow untuned = t.spawn(EntityTestCow::new, -10, -6);
        t.player("Near", -5, -6);
        t.sequence()
            .waitUntil("an untuned cow notices a player 5 blocks off", () -> t.remembers(untuned, "threat"), 40)
            .then(() -> {
                try {
                    file.getParentFile()
                        .mkdirs();
                    Files.write(
                        file.toPath(),
                        "{\"flee.notice\": 2, \"flee.forget\": 3}".getBytes(StandardCharsets.UTF_8));
                } catch (IOException e) {
                    t.fail("couldn't write " + file + ": " + e);
                }
                TuningFiles.loadAll(
                    Loader.instance()
                        .getConfigDir());
                t.check(TestCowBehavior.NOTICE_RANGE.get() == 2, "the file wasn't applied");
            })
            .waitTicks(40)
            .then(() -> t.check(!t.remembers(untuned, "threat"), "the tuned cow still minds a player 5 blocks off"))
            .then(() -> t.check(new File(file.getParentFile(), "testcow.defaults.json").isFile(), "no defaults file"))
            .succeed();
    }
}
