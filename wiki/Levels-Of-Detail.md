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

## Measured

300 ported cows in the game-test world, LOD off against on (`-PgameTests=detail`):

| where the only player is | thinking every tick | with levels of detail |
|---|---|---|
| 70 blocks off (far) | about 3.75 ms a tick | about 2.4 ms |
| 150 blocks off (dormant, asleep) | about 3.8 ms a tick | about 0.85 ms |
| 110 blocks off, 300 despawnable zombies (dormant, asleep) | about 3.2 ms a tick | about 0.85 ms |

Far mobs still pay for their own update: movement, collisions and timers. Asleep, a mob costs almost nothing until a
player comes within 96 blocks.
