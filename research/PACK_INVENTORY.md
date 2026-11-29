# Adventura Arcana mob inventory

What `/behavioral survey` found in the Adventura Arcana pack on 2026-11-29: every registered mob class, 528 of
them from 23 mods, with the route to Behavioral each suggests. The full table, with every mob's goals, helpers and
overrides, is `pack-survey.csv` beside this file; the survey writes `behavioral-survey.csv` in the game directory.

## Routes

* **Ported (27):** vanilla's mobs with native ports.
* **Vanilla goals only (196):** new-AI mobs built from vanilla's goals. They bridge as they are, and port line by
  line from the vanilla goal library. Project Zulu's 51 and most of Twilight Forest's are here.
* **Goals of their own (111):** new-AI mobs with goals vanilla doesn't have. They bridge as they are; a native port
  rewrites their own goals one at a time, the rest coming from the library.
* **Old AI (188):** mobs on `updateEntityActionState`. They bridge as they are and port onto `CreatureOldAi` with
  their own targeting and attack policies. Nearly all of Mo' Creatures and the Aether, and half of Special Mobs.
* **Own update (6):** mobs whose `onLivingUpdate` never reaches an AI tick, so no brain runs for them until a mixin
  hooks their update: vanilla's and Et Futurum's ender dragons, the Aether's crystal and genesis dragons, the
  Twilight Forest hydra, and Mo' Creatures' egg.

| Mod | Mobs | Ported | Vanilla goals | Own goals | Old AI | Own update | Own helpers | Turn in update | Parts |
|---|---|---|---|---|---|---|---|---|---|
| SpecialMobs | 106 | 0 | 38 | 21 | 47 | 0 | 21 | 1 | 0 |
| TwilightForest | 59 | 0 | 45 | 5 | 8 | 1 | 5 | 1 | 4 |
| MoCreatures | 58 | 0 | 1 | 0 | 56 | 1 | 0 | 13 | 0 |
| aether_legacy | 55 | 0 | 6 | 2 | 45 | 2 | 0 | 2 | 5 |
| mobrewind | 53 | 0 | 4 | 49 | 0 | 0 | 43 | 10 | 4 |
| ProjectZulu | 51 | 0 | 51 | 0 | 0 | 0 | 0 | 0 | 0 |
| minecraft | 29 | 27 | 0 | 0 | 1 | 1 | 2 | 2 | 1 |
| wildmobsmod | 24 | 0 | 19 | 1 | 4 | 0 | 1 | 0 | 0 |
| netherlicious | 20 | 0 | 3 | 2 | 15 | 0 | 0 | 0 | 0 |
| uraltezauber | 18 | 0 | 13 | 1 | 4 | 0 | 1 | 1 | 0 |
| MutantCreatures | 15 | 0 | 1 | 14 | 0 | 0 | 0 | 0 | 0 |
| etfuturum | 12 | 0 | 5 | 4 | 2 | 1 | 3 | 2 | 1 |
| BiomesOPlenty | 7 | 0 | 1 | 1 | 5 | 0 | 1 | 0 | 0 |
| mowziesmobs | 7 | 0 | 0 | 7 | 0 | 0 | 0 | 0 | 0 |
| Natura | 4 | 0 | 2 | 2 | 0 | 0 | 2 | 0 | 0 |
| others (8 mods) | 10 | 0 | 7 | 2 | 1 | 0 | 0 | 1 | 1 |

"Own helpers" are custom move, look or jump helpers, which become a motor in a native port. "Turn in update" means
the mob's `onLivingUpdate` (or a mod superclass's) writes its rotation or calls `faceEntity` outside the AI tick,
read from its bytecode: a native port needs a small mixin there, as the enderman and the wither have. Bridged mobs
need nothing; the foreign-write check just counts it.

## Mobs that need more than a bridge to port

* **Turn in their update (33):** Mo' Creatures' fishy, flame wraith, goat, horse mob, kitty, medium fish, mouse,
  pet scorpion, piranha, scorpion, small fish, snake and wraith; MobRewind's bald eagle, blobfish, cachalot whale,
  cave centipede, colossoteus, enderiophage, kangaroo, leafcutter ant, orca and snow leopard; the Aether's crystal
  and genesis dragons; Et Futurum's ender dragon and shulker; Special Mobs' ender creeper; Twilight Forest's hydra;
  Village Names' guardian; Uralte Zauber's vex minion; vanilla's ender dragon and squid (the squid's port lets it).
* **Parts (16):** the ender dragons (vanilla, Et Futurum, the Aether's two), the Twilight Forest hydra (39 parts),
  naga, snow queen and block-and-chain goblin, the Aether's three sun spirits, and MobRewind's bone serpent,
  cachalot whale, cave centipede and colossoteus. `SegmentedBody` covers chains such as the serpents and the naga;
  the hydra's independently moving heads need its own parts kept.

## Where to start

Project Zulu (51) and the vanilla-goal half of Twilight Forest and Special Mobs port line by line from the vanilla
library, with parity tests against their bridged selves. Mo' Creatures and the Aether are almost all old AI:
`CreatureOldAi` with their own policies, plus mixins for the 13 Mo' Creatures mobs that turn in their update.
MobRewind's 53, nearly all with their own goals and helpers, are what the planned restart on Behavioral rewrites
natively.
