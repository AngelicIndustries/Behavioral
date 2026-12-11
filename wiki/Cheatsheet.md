# Behavioral cheat sheet

Every command is on a line of its own. All of them need op.

## Inspector

Look at a mob (up to 32 blocks, through walls) and press `I` (rebindable under Controls, "Behavioral"). The screen
shows every activity with an on/off switch, its rank, score and the running one's time, the running state machines,
and memory with editable values: click a value, type, press Enter. `x` clears an entry. The bottom row toggles the
HUD trace, banners and NoAI, and dumps the trace. `I` or Esc closes it. Ops only.

## Posing a mob

To show where a mob should end up, as the end of a lunge, freeze it and pose it by hand. Look at it and press numpad
Enter: its brain stops, it holds still and the pose editor opens over the world. Drag its arrows to move it ahead, to
its right and up, the flat ring to turn it and the upright ring to pitch it. For a mob whose model has bones
(`PosableBones`), each bone has a dot and the list at the right names them: click one, then drag its three rings to
turn it. A second click on dots on top of each other picks the next one. The camera moves as in a CAD: right-drag
looks round, middle-drag (or ctrl and right-drag) pans, the wheel zooms along the view, and the movement keys fly it,
faster with sprint.

Save pose writes `config/behavioral/poses/`: where it is and how it faces, how far that is from where it was frozen,
its bones' turns, which of its parts are in blocks, and where the entities nearest it are, in its own frame. Done
closes the editor with the mob still frozen, and numpad Enter opens it again; Let it go puts the mob back where it was
frozen and starts its brain. Op only. A mob frozen when the server stops is let go first, so no save keeps it frozen.

## Spawning

Spawn test cows around you (at most 32):

```
/behavioral spawn 3
```

## Traits

Per mob, saved with it. Show the nearest or watched mob's activities as clickable chips (click one to toggle it):

```
/behavioral traits
```

Toggle an activity on the nearest or watched mob:

```
/behavioral toggle flee
```

Toggle it on a specific mob by id:

```
/behavioral toggle flee 14
```

The test cow's activities: `leaveLiquid` (reflex), `behave` (the whole behaviour), `headbutt`, `flee`, `graze`,
`walk`, `gaze`.

## Banners

Turn banners above mobs within 24 blocks on or off:

```
/behavioral banners
```

Print one mob's banner as text, which also works from the server console:

```
/behavioral banners 14
```

Banner colours:

- Header status: green `ok`, red `foreign <n>`, dark red `FAILED`, dark grey `NoAI`.
- Reflexes: aqua.
- Activities: red for the highest rank, gold for the next, green below. The running one is underlined.
- State-machine states: purple.
- Turned-off activities: struck through in grey.

## Live trace

Stream the nearest mob's full decision trace to the left of your HUD:

```
/behavioral watch
```

Stop:

```
/behavioral unwatch
```

## Memory

Applies to the watched mob. Make the cow graze now:

```
/behavioral set hunger 1
```

Remove an entry. For hunger, the cow then starts again at 0.5:

```
/behavioral set hunger clear
```

The test cow's memory keys: `hunger`, `grazes`, `threat`, `attacker` (forgotten 10 seconds after the last hit),
`charging`, `wetTicks`, `disabledActivities`.

## Reports

List every brain-driven mob:

```
/behavioral report
```

Write the watched mob's last minute of trace to `logs/behavioral/`:

```
/behavioral dump
```

Same, for a specific mob by id:

```
/behavioral dump 14
```

## Replacements

Which mobs Behavioral drives. Native ports replace vanilla AI; bridges run a mob's own AI inside a brain. All are
off by default and have switches under `replacements` in `config/behavioral.cfg`. Loaded mobs switch over on
their next tick.

List them, green when on:

```
/behavioral replace
```

Turn the zombie port on or off:

```
/behavioral replace minecraft.zombie on
```

```
/behavioral replace minecraft.zombie off
```

The native ports: `minecraft.zombie`, `minecraft.spider`, `minecraft.skeleton`, `minecraft.cow`, `minecraft.wolf`,
`minecraft.squid`, `minecraft.ghast`, `minecraft.creeper`, `minecraft.blaze`, `minecraft.zombie_pigman`,
`minecraft.enderman`, `minecraft.cave_spider`, `minecraft.sheep`, `minecraft.ocelot`, `minecraft.horse`,
`minecraft.iron_golem`, `minecraft.snow_golem`, `minecraft.mooshroom`, `minecraft.slime`, `minecraft.magma_cube`,
`minecraft.bat`, `minecraft.witch`, `minecraft.chicken`, `minecraft.pig`, `minecraft.villager`,
`minecraft.silverfish`, `minecraft.wither`.

Turn them all on or off at once:

```
/behavioral replace all on
```

List mob names, for bridging, filtered by part of the name:

```
/behavioral mobs MoCreatures
```

Run any mob's own AI inside a brain until the server stops, by its `/summon` name; the config's `bridge` list makes
it stay:

```
/behavioral bridge Creeper
```

Survey every registered mob for porting: its AI path, goals, helpers, overrides, whether it turns itself outside
its AI tick, its parts and a suggested route, written to `behavioral-survey.csv` in the game directory:

```
/behavioral survey
```

## Tuning

Behaviour numbers, and what a mob hunts, flees and so on, live in `config/behavioral/<mod>/<mob>.json`: numbers, and
lists of selectors (`player`, entity names, `#monster`, `#animal`, `#water`, ...; `!` leaves one out), which replace a
mob's own, or with `"hunts+"` and `"hunts-"` add to it and take from it. Every load writes `<mob>.defaults.json` beside
it with each parameter's default, range and unit and each relation's selectors. Reapply the files on a running server:

```
/behavioral reload
```

List the tunings, then one tuning's values:

```
/behavioral tuning
```

```
/behavioral tuning behavioral/testcow
```

## Game tests

They run in an arena 40 blocks east of spawn. A failed test writes its mobs' traces to
`logs/behavioral/gametest/`.

List the tests as clickable chips:

```
/behavioral test
```

Run them all:

```
/behavioral test all
```

Run a group, or one test by name:

```
/behavioral test testcow
```

```
/behavioral test testcow.hitCowHeadbuttsThenFlees
```

Stop a run:

```
/behavioral test stop
```

Run them headless from the Behavioral directory, in a fresh world on port 25566. A failed test runs once more; one
that passes then counts as passed but is listed as flaky. The build fails if a test fails twice, and the report goes
to `run/gametest/gametest-results/`:

```
VERSION=0.1.0 ./gradlew runServer -PgameTests
```

Only some groups or tests, comma separated:

```
VERSION=0.1.0 ./gradlew runServer -PgameTests=testcow
```

```
VERSION=0.1.0 ./gradlew runServer -PgameTests=zombie,spider
```

A headless run ticks as fast as the machine does, not twenty times a second: the server's loop is told 51 ms pass
each time round and doesn't sleep, so the whole suite takes about 20 seconds where it took 40 minutes. Tests count
ticks, so they run the same. `-PgameTestRealtime` keeps twenty ticks a second, as for watching a run from a client.
A cost measured in wall time reads high while other servers share the machine.

The groups: `testcow`, `zombie`, `spider`, `legacy`, `flyandswim`, `petandfarm`, `monster`, `farmandvillage`, `herd`,
`toolkit`, `modern`, `serpent`, `tuning`, `interaction`, `alexsmobs`, `alexsmobswater`. Parity results go to
`run/gametest/gametest-results/parity.txt`.
