tasks.withType<JavaExec>().configureEach {
    if (name.startsWith("runServer")) {
        // -PbareServer runs only Behavioral, so a plain Forge client with just the Behavioral jar can join.
        val bareServer = providers.gradleProperty("bareServer").isPresent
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
    }
}
