tasks.withType<JavaExec>().configureEach {
    if (name.startsWith("runServer")) {
        // -PgameTests[=pattern] runs the game tests headless in a fresh world and exits with their result.
        val gameTests = providers.gradleProperty("gameTests").orNull
        // -PbareServer runs only Behavioral, so a plain Forge client with just the Behavioral jar can join.
        val bareServer = providers.gradleProperty("bareServer").isPresent || gameTests != null
        val gameTestDir = layout.projectDirectory.dir("run/gametest").asFile
        if (gameTests != null) {
            systemProperty("behavioral.gametest", gameTests.ifEmpty { "all" })
        }
        doFirst("stripClientOnlyMods") {
            // Declared inside the action so the configuration cache can serialize it
            val clientOnlyModIds = listOf("angelica", "ModularUI2")
            val devStack = listOf(
                "wawelauth", "hodgepodge", "notenoughitems", "codechickencore", "gtnhlib", "modularui",
                "et-futurum", "etfuturum", "archaicfix", "angellib", "forgelin", "vintageresourcify", "vrap",
                "catalogue", "baubles", "unimixins", "gtnhmixins", "mixinbooter", "spongemixins", "mixinextras",
                "mixingasm", "gtnhextlib"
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
                        "spawn-animals=false",
                        "spawn-monsters=false",
                        "spawn-npcs=false",
                    ).joinToString("\n", postfix = "\n")
                )
                workingDir = gameTestDir
            }
        }
    }
}
