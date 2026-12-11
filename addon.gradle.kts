tasks.withType<JavaExec>().configureEach {
    if (name.startsWith("runServer")) {
        // -PgameTests[=pattern] runs the game tests headless in a fresh world and exits with their result.
        val gameTests = providers.gradleProperty("gameTests").orNull
        // -PbareServer runs only Behavioral and its mixin runtime, so a Forge client with just the Behavioral and
        // UniMixins jars can join.
        val bareServer = providers.gradleProperty("bareServer").isPresent || gameTests != null
        val gameTestDir = layout.projectDirectory.dir("run/gametest").asFile
        if (gameTests != null) {
            systemProperty("behavioral.gametest", gameTests.ifEmpty { "all" })
            // Headless tests tick as fast as the machine does; -PgameTestRealtime keeps twenty ticks a second.
            if (providers.gradleProperty("gameTestRealtime").isPresent) {
                systemProperty("behavioral.gametest.realtime", "true")
            }
        }
        doFirst("stripClientOnlyMods") {
            // Declared inside the action so the configuration cache can serialize it
            val clientOnlyModIds = listOf("angelica", "ModularUI2")
            val devStack = listOf(
                "wawelauth", "hodgepodge", "notenoughitems", "codechickencore", "gtnhlib", "modularui",
                "et-futurum", "etfuturum", "archaicfix", "angellib", "forgelin", "vintageresourcify", "vrap",
                "catalogue", "baubles", "gtnhextlib"
            )
            classpath = classpath.filter { file ->
                clientOnlyModIds.none { file.name.contains(it, ignoreCase = true) } &&
                    (!bareServer || devStack.none { file.name.contains(it, ignoreCase = true) })
            }
        }
        doFirst("prepareGameTestServer") {
            if (gameTests != null) {
                gameTestDir.mkdirs()
                java.io.File(gameTestDir, "world").deleteRecursively()
                java.io.File(gameTestDir, "eula.txt").writeText("eula=true\n")
                java.io.File(gameTestDir, "server.properties").writeText(
                    listOf(
                        "online-mode=false",
                        "server-ip=127.0.0.1",
                        "server-port=25566",
                        "level-type=FLAT",
                        "generate-structures=false",
                        // Without animals and NPCs allowed the server kills test cows and villagers at once; the
                        // runner turns natural spawning off with a game rule instead.
                    ).joinToString("\n", postfix = "\n")
                )
                workingDir = gameTestDir
            }
        }
    }
}
