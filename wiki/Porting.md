# Porting mobs to Behavioral

How to put a mob on Behavioral, from "runs its own AI inside a brain" to "rewritten natively", and how to check
the result against the original. The ports under `industries.angelic.behavioral.vanilla` are worked examples.

## Three routes

### 1. Bridge: the mob's own AI inside a brain

`LegacyAi` runs a mob's AI unchanged inside a brain. Nothing about what the mob does changes, but the trace, the
inspector, banners, game tests and the foreign-write check now work for it, and reflexes or native activities can
pre-empt it.

* New-AI mobs (`isAIEnabled()` true): the mob's own `targetTasks` and `tasks` pick goals exactly as in vanilla,
  including goals other mods added, and its navigator follows paths. What the goals ask of the vanilla move, look
  and jump helpers becomes channel requests, so the brain's motor is still the only writer of the body. Helpers a
  mod replaced with its own classes run as they are.
* Old-AI mobs (`updateEntityActionState`, as Mo' Creatures uses everywhere): the mob's own routine runs as one
  step, and the inputs it set are requested again so the motor keeps them.
* Mobs that override `updateAITasks` with code of their own, such as the bat's flight or the wither's heads, run
  that whole override instead, and the inputs it set are requested again.

Turn it on for any mob by entity name, without code, in `config/behavioral.cfg`:

```
replacements {
    S:bridge <
        MoCreatures.Bear
     >
}
```

or in game, until the server stops:

```
/behavioral bridge MoCreatures.Bear
```

In code: `Replacements.register("mymod.bear", EntityBear.class, LegacyAi.behavior(), false)`. `LegacyAi.node()`
wraps the mob's AI as one node to combine with native activities, and both take goal classes to leave out, so
goals can be replaced one at a time.

Checked in the full Adventura Arcana pack: with every replacement on and bridges for Mo' Creatures (bear, deer, bird,
snake, ostrich, scorpion), Mutant Creatures (mutant zombie, spider pig), Natura (imp), Special Mobs (fire zombie,
armour creeper), Twilight Forest (minotaur, redcap, troll, yeti, wild boar, naga) and Project Zulu (armadillo),
all ran for 30 seconds with no foreign writes, no errors and their models drawn as usual. `/behavioral report` shows
what each brain costs: there, 19 brains took 0.28 ms a tick together (about 15 microseconds each, including the
bridged mobs' own AI), and the slowest single tick was 1.85 ms, a bridged mutant zombie's own path search. The
cost game tests compare crowds of ported mobs with vanilla's, and [Levels of detail](Levels-Of-Detail.md) has
measurements of bigger ones. The report gives the tick of each brain's slowest one. A brain's first tick also loads and compiles its classes, so a peak at tick 1 is warm-up: a
golem re-planning toward a target it couldn't reach peaked at 9.4 ms on tick 1, then ran at about 0.1 ms a tick.
Later peaks are real work. With every vanilla port and the bridges on in the pack (29 brains, 1.75 ms a tick
together), the largest were a bridged spider pig's own AI at 15.4 ms and a ported villager at 9.6 ms, most likely
a synchronous path search in the old vanilla-style goals.
Those were measured before the search cache, which cut such searches by 30 percent for walkers and 60 for
golem-sized bodies.

Parity checked against vanilla, same scenario, 4 mobs each: witches (hits in 20 s: 13.8 vanilla, 13.0 bridged),
slimes (first hit 156 / 155 ticks), chickens (blocks walked in a minute: 20.6 / 22.6).

### 2. Native goals: vanilla's goal selector, on channels

`GoalSelector` (in the Minecraft-free core) runs `Goal`s with `EntityAITasks`' exact rules: priorities, mutex
flags, evaluation every 3 ticks, interruption, restart in the same evaluation. A `Goal` has vanilla's shape
(`canStart` = `shouldExecute`, `canContinue` = `continueExecuting`, `onStart`, `update`, `onHalt` =
`resetTask`). The one difference: a goal never writes the body. It requests the `MOVE` and `LOOK` channels, and
its flags are also its channel claims, so a goal that requests a channel it didn't claim fails loudly.

This is the route for vanilla mobs and for mods built on vanilla goals: a goal list ports line by line. The
vanilla library (`vanilla.ai`) has the 1.7.10 goals with vanilla's numbers: wander, look idle, watch closest,
attack on collide, arrow attack, panic, avoid entity, tempt, mate, follow parent, follow owner, sit, beg, leap,
flee sun, restrict sun, move towards restriction, and the target goals (hurt by, nearest attackable, owner hurt
by, owner hurt, non-tamed). `Village` has zombies walking through villages and golems guarding them,
`Villagers` the villager's own goals (trading, going indoors and shutting itself in at night, mating, children
playing and taking golems' flowers), `Doors` opening and breaking doors on the path, and `ControlledByPlayer` the
pig's carrot-on-a-stick steering. `ZombieBehavior` is the shortest full example; `SkeletonBehavior` shows a goal
that depends on the held item, `WolfBehavior` a pet.

Old-AI vanilla mobs port as tasks with vanilla's numbers. `CreatureOldAi` is `EntityCreature`'s whole old AI
(target, path, attack, stroll, idle spin), with targeting and attacking as policies. By default they call the
mob's own `findPlayerToAttack` and `attackEntity`, so a mod's old-AI creature can move onto it before its policies
are rewritten. `SpiderBehavior` is the example.

Native ports so far, each with game tests: zombie, spider, cave spider, skeleton, creeper, witch, slime, magma
cube, blaze, ghast, zombie pigman, enderman, cow, mooshroom, sheep, chicken, pig (with carrot-on-a-stick steering),
horse, wolf, ocelot, squid, bat, villager, silverfish, iron golem, snow golem and wither. Most also have parity
tests against vanilla. Zombies break doors on hard, as the ones that spawn able to do in vanilla.

Goals other mods add to a vanilla mob keep working under its port, and vanilla goals they take away stay away.
`VanillaAi.tasks()` and `targetTasks()` look through the mob's own task lists on its first tick. A spare mob of the
class, built once, tells how many goals of each class vanilla's constructor adds. For each class the first entries,
as many as vanilla adds or the port has goals standing for it (only some zombies get door breaking), are the
port's; entries past those were added by other mods, usually when the mob joined the world, and run as
`Injected.ForeignGoal`s after the port's own, at their priority and with their mutex bits as flags. What one tells
the vanilla helpers becomes its requests, and one that claims movement keeps the vanilla navigator going. A class
with fewer entries than vanilla adds was removed by a mod, usually to put its own goal in its place, and the port's
goals standing for it stay off. Goals vanilla itself swaps by state (the skeleton's bow and melee goals, door
breaking) don't count as removed, and goals a mod adds from the constructor can't be told from vanilla's. What
each mob class gained and lost is logged once. In the Adventura Arcana pack ten vanilla classes gain goals: Biomes
O' Plenty's armour tempting on farm animals, Netherlicious's golems watching piglins, Salty Mod's grass eating on
sheep, Eyes in the Shadows' and MobRewind's targets on wolves and villagers, and more.

Some mobs keep AI outside their AI tick. The enderman turns to its target in `onLivingUpdate`, and the wither
turns to where it flies; small mixins (`MixinEntityEnderman`, `MixinEntityWither`) skip that while a native port
drives them, checking `Hosts.isPorted`, and leave a bridged mob's own code alone. `WitherBehavior` shows a boss: a
spawning phase picked by `Nodes.variant`, vanilla's goals for the middle head, and a task for what its AI tick did
besides (side heads with their own targets and timers, breaking out after a hit, healing). Mod mobs that steer
from `onLivingUpdate` need the same treatment, which the foreign-write check finds for them.

### Modern goals

For mobs backported from modern versions, `compat.modern` takes goals written the modern way: `ModernGoal` has
`canUse`, `canContinueToUse`, `start`, `stop`, `tick` and sets its flags in its constructor. Goals reach the mob's
shared controls through `navigation()`, `moveControl()`, `lookControl()` and `jumpControl()`, which become the
brain's requests once a tick through `ModernGoals.controls()`. The common base goals are there with modern numbers:
float, melee attack (with modern's working attack cooldown), random stroll, look at player, random look around,
panic, move to block, hurt by target, nearest attackable target, breed, tempt, follow parent, avoid entity, try
find water, breathe air, random swimming, follow boat, sit when ordered to, follow owner, the owner target goals and
the universal anger reset (with `NeutralMob`). A modern mob's custom move control becomes its motor (`SteerMotor`
for flyers and swimmers), and walkers take `WalkProfile.NATURAL`, which turns them as fast as their size allows and
slows them into tight turns. Porting a goal is mostly replacing `mob.getNavigation()` with `navigation()`; as in
modern versions, asking the navigation again for the block it already heads to keeps the path, so goals can call
`moveTo` every tick. Modern selectors keep modern's cadence: goals are checked every other tick and, but for those
that `requiresUpdateEveryTick()`, tick only then, and `adjustedTickDelay` and `reducedTickDelay` convert as in modern
versions, so a ported goal keeps its original counters and chances. `RandomPos` gives modern's random positions on
ground or in water the body can reach. Other
Behavioral goals, such as the vanilla ports, go into a modern selector with their flags:
`add(priority, EnumSet.of(Flag.MOVE), name, goal)`. `ModernGoals.onlyWhen(condition, goal)` and `onlyWhile` stand
in for the anonymous subclasses modern mobs write to add a condition to a goal. `compat.modern.ModernGameTests` has a zombie and a foraging pig
on modern goals. [Porting Alex's Mobs](Alexs-Mobs.md) covers Alex's Mobs, whose shared goals are all in `compat.alexsmobs`.

### Modern brains

Modern mobs written with a `Brain` (memory modules, sensors, behaviours with entry conditions, activities and
schedules) port onto `compat.modern.brain.ModernBrain`, which runs as one task. A `ModernTask` is a modern
`Behavior`: entry conditions on memories (`VALUE_PRESENT`, `VALUE_ABSENT`, `REGISTERED`), a random duration,
`checkExtraStartConditions`, `canStillUse`, `start`, `tick` and `stop`. Each tick runs as the modern brain does:
sensors at their scan rate, then every task of the core activity and the chosen one that isn't running tries to
start, in priority order, then every running task ticks or stops. The activity besides core is the first valid
one by memory requirements, or follows a `Schedule`; leaving an activity erases the memories it lists.
`Memory.setFor` is `setWithExpiry`. As in modern versions, tasks mostly act through memories: `WALK_TARGET` and
`LOOK_TARGET` are carried out by `MoveToTargetSink` and `LookAtTargetSink` in core. `Memories`, `Sensors` and
`Tasks` hold the common ones under vanilla's names (nearest living entities, nearest visible player, hurt by;
random stroll, run one, do nothing, set entity look target, animal panic, start attacking, stop attacking if
target invalid, set walk target from attack target, melee attack). Build the brain inside the node factory, so
each mob gets its own tasks. `ModernBrainGameTests` has a cow and a zombie on modern brains.

### 3. Native activities: describe what the mob wants

For mobs being rewritten rather than copied, `ActivitySelector` picks one activity at a time by rank and score,
with commitment (inertia, minimum run time, interrupts, fading interest, resuming after an interruption).
Activities run trees, state machines for multi-step moves, or teleo-reactive lists; reflexes pre-empt everything
while the body needs them (`LeaveLiquid`). `TestCowBehavior` and `testmob.HerdPigBehavior` are examples.

Primitives taken from the literature (`core.steer`, `entity.act`):

* `Flocking`: Couzin et al. (2002) zones of repulsion, orientation and attraction. The zone widths alone switch a
  group between swarming and parallel travel; a unit test checks exactly that. `Herd` runs it, steering around
  obstacles.
* `Escape`: flight initiation distance as an economic choice (Ydenberg and Dill 1986): it grows with how fast and
  how directly a threat approaches and shrinks while the prey is invested. Escape headings are sampled from a
  sector on either side (Domenici et al. 2011). `Flee.sense` and `Flee.Run` use it. In game a player walking
  straight at a pig spooks it at about 23 blocks, one walking past at about 15.
* `Guidance`: proportional navigation and mixed pursuit laws (Brighton et al. 2017, 2019), which lead a crossing
  target instead of chasing its tail.
* `ContextMap`: Fray's context steering. Behaviours write interest and danger per heading instead of averaging
  vectors, so "go there" and "not into that wall" combine.
* `RandomWalk`: a correlated random walk (Kareiva and Shigesada 1983).

For bosses and complex mod mobs (`core.node`, `core.nav`, `core.steer`, `entity.act`, `entity.body`):

* `Phases`: a state machine that moves on, never back, as health falls past thresholds, with entry actions.
* `Region` and `NavProfile.within(region)`: keep every path inside an arena or territory.
* `Minions`: summon with a cap, send after the master's target, dismiss when the master dies
  (`Behavior.Builder.onDeath`).
* `Teleport`: enderman-style teleports onto open, dry ground, through `EnderTeleportEvent`.
* `Carry`: hold another entity in front of the carrier without the rider slot, released whenever the task stops.
* `Fling`: throw (`launch`, `push`, `awayFrom`) or reel in (`Pull`) another entity. A player's velocity is sent to
  its client, as vanilla's knockback is; `Pull` lets go whenever it stops.
* `Squad`: a band's shared blackboard: members, a leader (the first in line still alive, so it re-elects itself),
  and a target that any hurt member raises the alarm for. `Squad.Formation` keeps followers in a wedge behind
  the leader.
* `RiderControl`: a player steers a mount with their movement keys and view.
* `Projectiles` and `Ballistics`: shots that lead a moving target, with gravity and drag.
* `SegmentedBody` with `Chain`: hitbox parts that trail the head at a fixed spacing and bend limit, for serpents.
  A mixin on `Chunk` lets entity searches find parts far from their mob's own box, which vanilla doesn't.
* `Forage`: walk to dropped items that pass a test and take them (eat, hold, breed).
* `BlockEdits`: break blocks only with `mobGriefing` and Forge's `canEntityDestroy`; find the nearest matching block.
* `DamageFilter` (`Behavior.Builder.blocksDamage`): blows that don't land at all, e.g. `DamageFilters.fromFront(120)`
  for a shield or `whileRemembering(key)` for an invulnerable phase; the brain hears of each blocked blow.
* `Nodes.variant`: run a different behaviour per variant, for mobs that transform mid-life.
* `WorldSenses`: day, night, light, open sky and sunlight as considerations.

## Tuning

Structure stays in Java; numbers become `Param`s of a `Tuning`, with a default, range and unit:

```java
static final Tuning TUNING = Tuning.of("mymod", "deer");
static final Param FLEE_SPEED = TUNING.number("flee.speed", 1.6, 0.5, 3, "x speed");
```

Code reads `FLEE_SPEED.get()` each time; activities take parameters for inertia, minimum run time, retry wait and
cooldown.

Which entities a goal is about, such as what a mob hunts or flees, become `Relation`s of the same tuning, lists of
selectors, so a pack maker can change them without code:

```java
static final Relation HUNTS = TUNING.relation("hunts", "player", "Villager");
// in a target goal's predicate
target -> Selectors.in(HUNTS, target)
```

A selector is `player`, an entity's name as `/summon` takes it (`Villager`, `Squid`, `mymod.deer`), or a group:
`#monster`, `#animal`, `#water`, `#ambient`, `#golem`, `#tamed`, `#boss`, `#living`. `!` before one leaves it out:
`["#animal", "!Cow"]`.

Overrides go in `config/behavioral/<mod>/<mob>.json`: names to numbers, and relation names to lists. A list replaces
the mob's own; `"hunts+"` and `"hunts-"` add to it and take from it, so a pack needn't copy what it keeps:

```json
{ "flee.speed": 2.0, "hunts+": ["#water"], "hunts-": ["Villager"] }
```

Each load writes `<mob>.defaults.json` beside it listing every parameter and relation. Unknown names, wrong types,
values out of range and selectors that take nothing are reported, and keep the default. Reload on a running server:

```
/behavioral reload
```

## Bodies

* `WalkMotor` turns `Move` requests into the vanilla inputs and keeps the body's physics: `setAIMoveSpeed` for
  new-AI mobs, `moveForward` with the fixed 0.1 factor for old-AI mobs. It strafes, faces one way while walking
  another, jumps on request, and takes `Move.launch` for leaps. `WalkProfile.VANILLA` copies vanilla's move and look
  helpers (30 degree turns, no slowdown, no jump on bumping).
* `SteerMotor` is for flyers and swimmers: velocity steering with an acceleration cap, hovering or drifting, and
  launches for impulse-driven flight like the ghast's.
* Mob-specific actuators get channels of their own (`Behavior.Builder.channel`). The squid's port only chooses a
  swim direction and writes it into the squid's own swim stroke; `rotationOwnedByMob()` tells the brain the squid
  turns itself.

## Saving

Memory keys made with `Persistence.PERSIST` are saved with the mob; `REDERIVE` and `TRANSIENT` keys are worked out
again or forgotten. When a saved key changes, give it a version and an upgrade,
`key.version(1, (old, value) -> ...)`: entries saved under another version or type go through it. Numbers convert
to the key's number type on their own, and anything else is dropped with a warning instead of failing the load.

## Navigation

`NavProfile` holds a mobility and search limits. `Ground` follows vanilla's rules (doors, fences, trapdoors,
water, lava, step up 1, drop 3), sized to the body, and can also climb walls and ladders and keep to the shade.
`Free` moves in 3D through air or water; `Either` is amphibious and can dive. Searches run in slices of a few
hundred nodes per tick, within the world's search budget (`pathNodesPerTick`, 4000 by default): when a crowd
searches at once, the allowance is split among the searches and the longest-waiting go first, so they take turns
whatever order the world ticks them in. `PathMover.tryMoveTo` accepts a pending route. A short route can be
ready immediately. Keep calling `update` to resume longer searches, and check `failed()` for a delayed failure.
Repeated requests for the same destination preserve the search. Use `pathNow` or `Navigator.searchNow` only
when a caller must inspect a path immediately. These probes run synchronously and charge the budget afterwards.
Each search keeps a cache that reads every cell from the world once and
remembers whether a body fits and stands at a position, since a search asks that of a position from each of its
neighbours: a 2000-node search in a real world takes about 1.9 ms for a walker and 2.8 ms for a golem-sized body.
The navigator a mob follows a path with is in its `following` memory, for goals that act on the path ahead
(`Doors.Open`, `Doors.Break`), and `doorsShut` keeps every navigator of the mob to its side of doors, as vanilla's
villagers shut themselves in at night. `PathMover`
gives goals vanilla's `PathNavigate` semantics ("no path" once the end is reached). Sun avoidance is shared through
the `avoidSun` memory key, as `EntityAIRestrictSun` shares it through the navigator.
Long bodies that turn wide plan with `turning`, `rigid` and `roomy`, and big swimmers that hold their depth with
`Level`; see [Bodies and blocks](Bodies.md).

## Replacing a mob's AI

`Replacements.register(name, class, behavior, enabledByDefault)` replaces the AI of exactly that class, not its
subclasses. Mixins on `EntityLivingBase.onLivingUpdate` run the brain instead of the whole AI tick on either path,
after vanilla's bookkeeping (entity age, despawning, the sensing cache and the mob's `updateAITick`, which holds
village and love timers). Every replacement has a config switch under `replacements`, off for the vanilla ports.
In game:

```
/behavioral replace
```

```
/behavioral replace minecraft.zombie on
```

Loaded mobs switch over on their next tick.

## Checking a port

Game tests (`gametest`) build an arena, spawn mobs and scripted test players (real server players behind a silent
connection), and run steps. For parity:

* `t.replace(name)` turns a replacement on for one test.
* `t.spawnVanilla(...)` spawns a mob that keeps vanilla AI next to replaced ones.
* `t.lanes(n, halfLength)` walls the arena into lanes, so vanilla and ported mobs run side by side without seeing
  each other; roof them for mobs that need the dark.
* `t.parity(metric)` collects samples from both; `check(absolute, relative)` passes when the means differ by no more
  than the largest of the two tolerances and three standard errors of the difference, so noisy measurements need
  more trials rather than looser tolerances (three, because a full run checks a few dozen measurements);
  `atMost(absolute, relative)` only fails a port that comes out higher, for measurements where lower is better,
  such as ticks to the first hit; `report()` only records. Results go to the log and to
  `run/gametest/gametest-results/parity.txt`.
* `TestPlayer.undying()`, `hits()`, `firstHitTick()` and `attacks()` measure combat.
* Every brain counts foreign writes: changes to the body's yaw, head yaw or pitch between brain ticks.

Ports aim at the behaviour players expect, not at vanilla's bugs: where vanilla's AI fails, a port that doesn't
is an improvement. Differences found so far:

* Improvements: vanilla zombies sometimes stand next to a player without attacking, when the path to them comes
  back empty, and vanilla squids beach themselves several times as often (about 75 ticks out of the water in 30
  seconds, against 15). The ports don't. Time out of water is reported, not checked. Mobs that avoid others
  (villagers fleeing zombies, ocelots shy of players) move vanilla's random refuge to a height they can stand at,
  where vanilla plans into the air and gives up on most tries; a villager gets 8 blocks from a zombie in about 50
  ticks rather than by luck. A ported silverfish keeps a target within biting reach when its path ends: its paths
  to a target it touches end at once, and dropping the target then, as vanilla's rule says, cost it most of its
  bites. With the change it bites as often as vanilla's. Ported slimes land their first hit at the fast end of
  vanilla's spread, which the first-hit check allows.
* To look into: bridged slimes may hit slightly more often than vanilla ones, about 4.9 against 3.8 hits in 20
  seconds over five runs.
* Not ported: the ender dragon stays vanilla. Its own `onLivingUpdate` replaces the one that runs a mob's AI, so
  no brain, ported or bridged, ever ticks for it.

## What is missing

`/behavioral survey` writes a porting inventory of every registered mob, and `research/PACK_INVENTORY.md` is the
pack's: 528 mobs from 23 mods, sorted by the route each takes. `research/PORTING_SURVEY.md` ranks what the pack's
mobs need. Taming, breeding, herding, squads, multipart bodies,
carrying, throwing and pulling players, riding, arenas, phases, summons, teleports, leading shots, foraging, block
breaking, doors, damage filters, variants, world senses, a shared path search budget, modern goals and modern
brains have primitives now. Of vanilla's mobs only the ender dragon is left as it is: it has no AI tick at all,
everything is in its own update, which no brain reaches.

## Sharing mob mechanics

The following helpers live in `industries.angelic.behavioral.entity`. Register them in preInit.

* `ItemMobSpawnEgg` takes a mod ID, entity name, colors, factory and availability check. Register the item
  and call `registerDispenserBehavior()`. Override `onSpawn` for variant selection.
* `BoatRegistry` recognizes vanilla boats and Et Futurum boats and seats. Register other hulls with a driver
  lookup and secondary seats with a hull lookup. `FollowBoatGoal` follows the driver.
* `body.MultipartRegistry.register` takes the parent class, maximum reach in blocks and a function returning
  its hittable parts. Both crosshair and projectile queries check parts outside the parent's box.
* `MobLocomotion.protectPackage` keeps damage from changing gait for a mob package and its subclasses.
  When custom travel skips vanilla animation, call `MobLocomotion.updateHorizontalGait` once per tick.
* Before constructing effects, use `PotionSlots.forRegistry(configPath, legacyCapacity)` in preInit.
  Call `add(key, id, min, legacyMax)` for each effect, then `check()`. With the EndlessIDs potion module,
  the upper limit follows the actual potion table. Leave range annotations off potion IDs so GTNHLib
  passes the configured numbers through unchanged. Use `new PotionSlots(configPath)` for fixed ranges.
  Conflicts stop startup and list IDs free at that point. Check later mods before choosing replacements.
  Keep the same IDs on both sides. Changing IDs can change the meaning of effects in saved data.

## Spawn biomes

Give each natural spawn or generated site a string list under `spawning`, with `@default` as its
only default entry. Build one `new SpawnBiomes(defaultHabitat, entries)` after loading the config.
Each other entry is a biome name, matched without regard to case. Remove `@default` for a strict
whitelist. An empty list accepts no biomes. Changes require a restart.

Use the same predicate for spawn list registration and the mob's own biome check. When a spawner
such as JAS selects biomes, let packs skip the second check. Keep light, terrain, dimension and
other placement checks separate. A generated site only needs the predicate during generation.
