# Behavioral

An entity AI framework for Minecraft 1.7.10 that makes complex mob behaviour easy to define and modern mob mods easy
to backport.

[![hub](images/badges/github.png)](https://github.com/AngelicIndustries/Behavioral/releases)
![forge](images/badges/forge.png)
[![cord](images/badges/cord.png)](https://discord.gg/xAWCqGrguG)

<!-- Not published yet
[![67](images/badges/67.png)](https://67minecraft.com/mod/behavioral)
[![maven](images/badges/maven.png)](https://maven.angelic.industries/#/releases/industries/angelic/behavioral/Behavioral)
[![curse](images/badges/curse.png)](https://www.curseforge.com/minecraft/mc-mods/behavioral)
[![modrinth](images/badges/modrinth.png)](https://modrinth.com/mod/behavioral)
-->

## Features

* Mob AI built from behaviour trees, scored activities, state machines and vanilla-style goal lists, with exactly
  one writer for a mob's movement and looking, so goals can't fight over the body.
* Pathfinding for walkers of any size, climbers, flyers, swimmers and amphibious mobs, sliced over ticks within a
  per-world budget.
* Replaces the AI of any mob class, vanilla or modded, with config switches; goals other mods add keep running.
* Native ports of 27 vanilla mobs.
* Adapters for modern goals and brains, with every goal Alex's Mobs shares between its mobs, for backports such as
  [Mob Rewind](https://github.com/AngelicIndustries/MobRewind).
* `/behavioral` shows each mob's decisions above it and on the HUD, reports costs, and surveys every registered
  mob for porting.
* In-world game tests with scripted players, and parity tests against vanilla.

Guides and details are in the [wiki](wiki/Home.md).

## Dependencies

* [UniMixins](https://github.com/LegacyModdingMC/UniMixins) [![curse](images/icons/curse.png)](https://www.curseforge.com/minecraft/mc-mods/unimixins) [![modrinth](images/icons/modrinth.png)](https://modrinth.com/mod/unimixins/versions) [![git](images/icons/git.png)](https://github.com/LegacyModdingMC/UniMixins/releases)

## Building

`./gradlew build`.

## Credits

* [Alex's Mobs](https://github.com/AlexModGuy/AlexsMobs) by Alex and its contributors, whose shared goals the
  adapters port
* [GT:NH buildscript](https://github.com/GTNewHorizons/ExampleMod1.7.10)

## License

`LGPL-3.0-only`.

<br>

![license](images/license_small.png)
