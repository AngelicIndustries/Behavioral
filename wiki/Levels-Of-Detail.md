# Levels of detail

A brain far from every player thinks less often, after Sunshine-Hill's "LOD Trader" (see
[Literature](../research/LITERATURE.md), section 7): the mobs players see act in full, and the crowd beyond them costs
less. `entity/Detail.java` holds the levels.

| level | thinks | when |
|---|---|---|
| full | every tick | within 24 blocks of a player, or engaged |
| near | every other tick | within 48 blocks |
| far | every fourth tick | within 96 blocks |
| dormant | once a second, standing still | farther, out of every player's tracking range |

* **Engaged** mobs think every tick wherever they are: with a target, hurt or hurt by someone within five seconds,
  ridden, riding, led or falling. An event for the brain, such as a hurt, also wakes it at once.
* **Budget:** `Detail` adds up the time brains take each server tick. When its mean passes `budgetMillis` (5 by
  default, 0 for no limit) a load factor grows, up to 4, and mobs count as that many times farther off, and twice
  that when no player faces them. Mobs with a target then go by distance too, though never below far. A mob within 8
  blocks of a player, or hurt, ridden, riding, led or falling, thinks every tick whatever the load. The load falls
  again once brains fit. `Detail.load()` reads it.
* **Between thoughts** the motor and the look controller get their last requests again, without a launch or a jump,
  so a far mob keeps its pace and turns smoothly, and a flyer keeps flying. A dormant brain clears its body's inputs
  after each thought instead.
* **Dormant navigation:** a dormant brain's modern navigation neither searches nor follows; a goal asking for a path
  then gets none, and any path is kept for when it wakes. Goals that ask for a path every time they think would
  otherwise search once a second for a mob that doesn't move.
* **Timers** a behaviour counts in its own ticks run slower to match: a far mob lives slower rather than skipping
  ahead. Timers in the entity's own update, such as growing up or breeding cooldowns, are unaffected.
* **Opting out:** `Behavior.builder().fullDetail()` for a boss or a body whose parts its brain places. Bridged mobs
  always think every tick.
* **Config:** the `detail` category of `behavioral.cfg` turns it off and sets the three distances.
* **Tests:** the game-test runner turns levels of detail off, since tests watch mobs from wherever their players
  stand; `TestContext.levelsOfDetail()` turns them on for one test. `-PgameTests=detail` runs their own tests.

* **Sleeping:** a dormant mob also skips its whole update most ticks, movement, collisions and its own timers
  included, as Spigot's entity activation range skips far entities. It updates in full once a second, so its brain
  notices a player coming, and whenever it burns, is hurt, has a potion effect, moves fast or is engaged; babies keep
  growing up on time. A despawnable mob still ages and checks for players every tick while it sleeps, so vanilla
  despawning, and with it the mob caps near players, keeps its pace. `dormantSleep` in the `detail` category turns
  sleeping off.
* **Resting:** a far mob that stands on the ground, going nowhere, skips its update the same way between its thoughts.
* **Pushing:** a mob that isn't at full detail looks for mobs to push only on the ticks it thinks. Others still push it.

## Measured

300 ported cows in the game-test world, LOD off against on (`-PgameTests=detail`):

| where the only player is | thinking every tick | with levels of detail |
|---|---|---|
| 70 blocks off (far) | about 3.75 ms a tick | about 2.4 ms |
| 150 blocks off (dormant, asleep) | about 3.8 ms a tick | about 0.85 ms |
| 110 blocks off, 300 despawnable zombies (dormant, asleep) | about 3.2 ms a tick | about 0.85 ms |

Far mobs that walk still pay for their own update: movement, collisions and timers. Asleep, a mob costs almost
nothing until a player comes within 96 blocks.

Whole server ticks in millions of instructions, which other programs on the machine don't disturb as they do times.
One player held in the middle, 300 ticks each, with Hodgepodge installed. The vanilla mobs run vanilla's AI beside
Behavioral, so they gain from its cheaper entity searches too:

| crowd | vanilla | ports, full detail | ports, levels of detail |
|---|---|---|---|
| 1000 zombies, 2 blocks apart | 63 | 57 | 56 |
| 2000 mixed mobs, 1.2 blocks apart | 87 | 76 | 76 |
| 2000 mixed mobs, 4.5 blocks apart | 81 or 223 | 57 | 35 |

In a fight around one player nearly every mob is close enough to think often, so levels of detail save little there.
Spread out they save the most. The two vanilla figures are two worlds: in the second its mobs search for paths much
more, and the ports don't. Instructions aren't time: in the packed crowds the ports ran fewer of them but took up to a
third more processor cycles than vanilla's mobs. Small calm herds gain nothing either: 200 ported cows cost about
1.2 times what vanilla's do, 200 wolves about the same.
