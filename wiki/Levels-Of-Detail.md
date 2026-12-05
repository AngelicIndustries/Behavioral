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
* **Timers** a behaviour counts in its own ticks run slower to match: a far mob lives slower rather than skipping
  ahead. Timers in the entity's own update, such as growing up or breeding cooldowns, are unaffected.
* **Opting out:** `Behavior.builder().fullDetail()` for a boss or a body whose parts its brain places. Bridged mobs
  always think every tick.
* **Config:** the `detail` category of `behavioral.cfg` turns it off and sets the three distances.
* **Tests:** the game-test runner turns levels of detail off, since tests watch mobs from wherever their players
  stand; `TestContext.levelsOfDetail()` turns them on for one test. `-PgameTests=detail` runs their own tests.

## Measured

300 ported cows 70 blocks from the only player, in the game-test world: about 3.5 ms a tick thinking every tick,
about 2.2 ms with levels of detail. Most of what remains is the cows' own update: movement, collisions and timers.

## Next

Dormant mobs could also skip most of their entity update, as Spigot's entity activation range does, waking for
fire, damage, timers and being pushed; that is where crowds far from players cost vanilla servers most.
