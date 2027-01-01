package industries.angelic.behavioral;

import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.registry.EntityRegistry;
import industries.angelic.behavioral.command.CommandBehavioral;
import industries.angelic.behavioral.compat.modern.Controls;
import industries.angelic.behavioral.compat.modern.ModernGameTests;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.core.decide.ActivitySelector;
import industries.angelic.behavioral.core.memory.Memory;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.entity.EventRouter;
import industries.angelic.behavioral.entity.OwnHelpers;
import industries.angelic.behavioral.entity.nav.Navigator;
import industries.angelic.behavioral.entity.tune.TuningFiles;
import industries.angelic.behavioral.gametest.GameTestRunner;
import industries.angelic.behavioral.gametest.GameTests;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.inspect.Banners;
import industries.angelic.behavioral.inspect.InspectService;
import industries.angelic.behavioral.inspect.PoseService;
import industries.angelic.behavioral.network.Network;
import industries.angelic.behavioral.testmob.EntityTestBird;
import industries.angelic.behavioral.testmob.EntityTestBiter;
import industries.angelic.behavioral.testmob.EntityTestCow;
import industries.angelic.behavioral.testmob.EntityTestFish;
import industries.angelic.behavioral.testmob.EntityTestGazelle;
import industries.angelic.behavioral.testmob.EntityTestSerpent;
import industries.angelic.behavioral.testmob.EntityTestTurtle;
import industries.angelic.behavioral.testmob.HerdGameTests;
import industries.angelic.behavioral.testmob.InteractionGameTests;
import industries.angelic.behavioral.testmob.PickEggGameTests;
import industries.angelic.behavioral.testmob.SerpentGameTests;
import industries.angelic.behavioral.testmob.TestCowGameTests;
import industries.angelic.behavioral.testmob.ToolkitGameTests;
import industries.angelic.behavioral.testmob.TuningGameTests;
import industries.angelic.behavioral.vanilla.CostGameTests;
import industries.angelic.behavioral.vanilla.FarmAndVillageGameTests;
import industries.angelic.behavioral.vanilla.FlyAndSwimGameTests;
import industries.angelic.behavioral.vanilla.LegacyGameTests;
import industries.angelic.behavioral.vanilla.MonsterGameTests;
import industries.angelic.behavioral.vanilla.PetAndFarmGameTests;
import industries.angelic.behavioral.vanilla.SpiderGameTests;
import industries.angelic.behavioral.vanilla.VanillaReplacements;
import industries.angelic.behavioral.vanilla.VillageGameTests;
import industries.angelic.behavioral.vanilla.ZombieGameTests;
import industries.angelic.behavioral.vanilla.ai.Injected;

public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        Config.loadConfig(Behavioral.confFile);
        Network.init();
        if (Loader.isModLoaded("etfuturum")) industries.angelic.behavioral.compat.EtFuturumBoats.register();
        // Always registered so client and server agree; only spawning it is gated.
        EntityRegistry.registerModEntity(EntityTestCow.class, "TestCow", 0, Behavioral.instance, 80, 3, true);
        EntityRegistry.registerModEntity(EntityTestSerpent.class, "TestSerpent", 1, Behavioral.instance, 80, 1, true);
        EntityRegistry.registerModEntity(EntityTestFish.class, "TestFish", 2, Behavioral.instance, 80, 3, true);
        EntityRegistry.registerModEntity(EntityTestGazelle.class, "TestGazelle", 3, Behavioral.instance, 80, 3, true);
        EntityRegistry.registerModEntity(EntityTestBiter.class, "TestBiter", 4, Behavioral.instance, 80, 3, true);
        EntityRegistry.registerModEntity(EntityTestBird.class, "TestBird", 5, Behavioral.instance, 80, 3, true);
        EntityRegistry.registerModEntity(EntityTestTurtle.class, "TestTurtle", 6, Behavioral.instance, 80, 3, true);
        GameTests.register(TestCowGameTests.class);
        VanillaReplacements.register();
        industries.angelic.behavioral.host.Replacements
            .own("behavioral.testgazelle", EntityTestGazelle.class, EntityTestGazelle.BEHAVIOR);
        GameTests.register(ZombieGameTests.class);
        GameTests.register(SpiderGameTests.class);
        GameTests.register(LegacyGameTests.class);
        GameTests.register(FlyAndSwimGameTests.class);
        GameTests.register(PetAndFarmGameTests.class);
        GameTests.register(MonsterGameTests.class);
        GameTests.register(FarmAndVillageGameTests.class);
        GameTests.register(CostGameTests.class);
        GameTests.register(VillageGameTests.class);
        GameTests.register(industries.angelic.behavioral.command.SurveyGameTests.class);
        GameTests.register(HerdGameTests.class);
        GameTests.register(ToolkitGameTests.class);
        GameTests.register(ModernGameTests.class);
        GameTests.register(industries.angelic.behavioral.compat.modern.brain.ModernBrainGameTests.class);
        GameTests.register(SerpentGameTests.class);
        GameTests.register(TuningGameTests.class);
        GameTests.register(InteractionGameTests.class);
        if (System.getProperty("behavioral.gametest") != null) PickEggGameTests.register();
        GameTests.register(industries.angelic.behavioral.entity.DetailGameTests.class);
        GameTests.register(industries.angelic.behavioral.entity.body.BodyClearanceGameTests.class);
        GameTests.register(industries.angelic.behavioral.entity.body.TailGameTests.class);
        GameTests.register(industries.angelic.behavioral.entity.nav.LongBodyGameTests.class);
        GameTests.register(industries.angelic.behavioral.compat.alexsmobs.AlexsMobsGameTests.class);
        GameTests.register(industries.angelic.behavioral.compat.alexsmobs.AlexsMobsWaterGameTests.class);
        GameTests.register(industries.angelic.behavioral.compat.alexsmobs.AlexsMobsFlightGameTests.class);
        if (Loader.isModLoaded("nimble-spiders"))
            GameTests.register(industries.angelic.behavioral.compat.nimble.ClimbingSpiderGameTests.class);
        Behavioral.LOG.info("Behavioral " + Tags.VERSION);
    }

    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(new Banners());
        FMLCommonHandler.instance()
            .bus()
            .register(new InspectService());
        FMLCommonHandler.instance()
            .bus()
            .register(new PoseService());
        FMLCommonHandler.instance()
            .bus()
            .register(new industries.angelic.behavioral.entity.Detail.Clock());
        MinecraftForge.EVENT_BUS.register(new EventRouter());
        MinecraftForge.EVENT_BUS.register(new TestPlayer.Events());
        FMLCommonHandler.instance()
            .bus()
            .register(new GameTestRunner.TickHandler());
    }

    public void postInit(FMLPostInitializationEvent event) {
        Config.applyReplacements();
    }

    public void serverStarting(FMLServerStartingEvent event) {
        // Let LaunchWrapper transform the movement code during startup. Nested tasks and search
        // nodes would otherwise load individually inside the first server tick that needs them.
        long start = System.nanoTime();
        Navigator.prepare();
        for (Class<?> type : new Class<?>[] { OwnHelpers.class, Memory.class, Status.class, ActivitySelector.class,
            Controls.class, RandomPos.class, Injected.class }) type.getDeclaredClasses();
        Behavioral.LOG.debug("Prepared movement classes in {} ms", (System.nanoTime() - start) / 1000000);
        event.registerServerCommand(new CommandBehavioral());
        TuningFiles.loadAll(
            Loader.instance()
                .getConfigDir());
    }
}
