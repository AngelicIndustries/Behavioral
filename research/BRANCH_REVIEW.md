# Reviewing `porting-framework`

The branch was written unsupervised, from `main` at 7daff3b, to make Behavioral a framework that vanilla's mobs, the
Adventura Arcana pack's mobs and Alex's Mobs can be ported to. If it doesn't hold up, `main` is the point to go back
to. This page says what is on it, how to check it, and what it doesn't do.

## What is on it

About 110 commits, about 34,000 lines, most of them tests and ports. In order of dependence:

| Part | What | Where |
|---|---|---|
| Hosting | A brain on any `EntityLiving` by mixin, replacing its whole AI tick on both AI paths; a registry of replacements by exact class, with config switches and `/behavioral replace` | `host/`, `mixins/early/` |
| Bridge | Any mob's own AI run inside a brain, its helper writes turned into channel requests; mobs that override their AI tick run that override | `host/LegacyAi.java` |
| Navigation | Time-sliced A* over voxel cells with vanilla's rules, bodies of any size, climbing, flying, swimming, amphibious; a per-world search budget; a per-search cell cache | `core/nav/`, `entity/nav/` |
| Decisions | A goal selector with vanilla's exact semantics, beside the activities, state machines and reflexes `main` had; goals other mods inject into vanilla mobs run in it | `core/decide/`, `vanilla/ai/Injected.java` |
| Motors | Walking (vanilla's numbers), steering for flyers and swimmers, flight, hopping, aquatic and dolphin motors, an amphibious switch between two motors, mob-specific channels | `entity/*Motor.java` |
| Vanilla ports | 27 native ports, every vanilla mob but the ender dragon, most with parity tests against vanilla | `vanilla/` |
| Toolkit | Arenas, phases, minions, teleports, carrying, throwing and pulling, riding, leads, leading shots, multipart bodies, foraging, block edits, doors, damage filters, variants, squads, world senses | `entity/act/`, `entity/body/`, `entity/Leash.java`, `core/steer/` |
| Literature | Couzin flocking, economic escape, proportional navigation, context steering, correlated random walks, with statistical tests | `core/steer/`, `research/LITERATURE.md` |
| Backports | Modern goals and modern brains (memories with expiry, sensors, activities, schedules) on 1.7.10 mobs | `compat/modern/` |
| Alex's Mobs | Its shared goals and mob helpers as adapters; Mob Rewind runs all of Alex's Mobs' mobs on them | `compat/alexsmobs/`, `docs/ALEXS_MOBS.md` |
| Tuning, saving | JSON-tuned parameters with `/behavioral reload`; versioned saved memory | `core/tune/`, `entity/MemoryCodec.java` |
| Testing | A game test runner with scripted real players, lanes, and parity by mean and standard error | `gametest/` |
| Survey | `/behavioral survey`: every registered mob's AI path, goals, helpers, overrides, self-turning (from bytecode), parts and a suggested route; the pack's 528 mobs inventoried | `command/Survey.java`, `research/PACK_INVENTORY.md` |

`wiki/Porting.md` is the guide, `research/FRAMEWORK_BRIEF.md` section 9 the status by phase,
`research/PORTING_SURVEY.md` the pack's needs and where each stands, `research/PACK_INVENTORY.md` every pack mob by
route, `research/ECS_STUDY.md` why there is no ECS.

## How to check it

* Unit tests (187, Minecraft-free core plus the memory codec): `./gradlew test`.
* Game tests (144, headless server, fresh world each run, about 30 minutes): `./gradlew runServer -PgameTests`, or
  a comma-separated list of name prefixes such as `-PgameTests=zombie,village`. Results and parity numbers are in
  the log and `run/gametest/gametest-results/parity.txt`; a failing test leaves each mob's trace in
  `run/gametest/logs/behavioral/gametest/`. The last full run, on 2026-12-05, passed all 144 without a retry.
* In the pack: put the jar in, then `/behavioral replace all on`, `/behavioral bridge <mob>` for mod mobs, and
  `/behavioral report` for costs and foreign writes. Checked through the harness pack instance: 30 brains, ported
  vanilla mobs and bridged ones from six mods, cost 1.4 ms a tick together with no foreign writes and no errors. With
  Mob Rewind, on 2026-12-05: 260 calm mobs in a pen (228 of Alex's Mobs' and 32 vanilla ports) cost 4.2 ms a tick
  together, the slowest tick 7.3 ms, and the Overworld kept 20 TPS at 7.6 ms a tick (1.9 ms before them); a mixed
  crowd of 272 that fought fell to 87 brains in 30 seconds, costing 3.1 ms. No foreign writes, no errors.
* Visual check: `/behavioral banners` names each brain's mob and state above it.

## What to look at first

1. `vanilla/ZombieBehavior.java` and `vanilla/ZombieGameTests.java`: a port and its parity test, the pattern every
   vanilla port follows.
2. `host/LegacyAi.java` with `mixins/early/minecraft/MixinEntityLivingBase.java`: how a brain takes over a mob.
3. `core/decide/GoalSelector.java`: vanilla's selection rules, kept exact.
4. `wiki/Porting.md`, sections "Three routes" and "Checking a port".

## Known limits

* The ender dragon stays vanilla: its own update has no AI tick to replace.
* Parity is measured within 1.7.10 only. The 1.20.1 recorder's traces of Alex's Mobs (`research/AM_TRACES.md`) show
  what the originals did, as a reference rather than a pass mark.
* Path searches that vanilla-style goals need at once (as vanilla's navigator does them) can still cost a few
  milliseconds in hard terrain; sliced searches share the world budget.
* Goals a mod adds from a vanilla mob's constructor can't be told from vanilla's, and so are replaced by the port
  like vanilla's own.
* Ports aim at what players expect rather than vanilla's bugs; where they differ for the better, `wiki/Porting.md`
  lists it under "Improvements".
* Bridged mod mobs run their own code, so their cost and quirks are theirs: a bridged Twilight Forest naga can take
  40 ms in a tick.
