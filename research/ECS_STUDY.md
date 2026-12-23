# ECS study

Section 5 of `FRAMEWORK_BRIEF.md` asked whether Behavioral should move to an entity component system, mainly to
attach behaviour to mobs it doesn't own, and listed six questions. This answers them from what building the
framework showed, and ends with a recommendation.

## What the framework already is

Behavioral grew into most of what an ECS would give it, without the storage model:

| ECS idea | Behavioral today |
|---|---|
| Components on any entity | A brain in a slot the `MixinEntityLiving` mixin adds to every `EntityLiving`; typed memory keys hold per-mob state |
| Composition, not inheritance | A `Behavior` is assembled from reflexes, selectors, goals, sensors, motors and channels; ports share primitives, not base classes |
| Systems with declared reads and writes | Sensors write memory; tasks write only channel requests; one sink per channel writes the body; goal flags are checked against the channels a goal requests |
| Disjoint writes for determinism | One writer per channel, enforced at bind time; foreign writes to rotation are counted |
| Data separate from logic | Memory, requests, paths and traces are plain data; core logic (selection, navigation, steering, ballistics) is Minecraft-free and unit-tested |

What it doesn't have is ECS storage and scheduling: state lives per agent, and each mob runs its whole pipeline in
the world's entity order.

## The six questions

1. **Storage: per-entity map or world-level sparse sets?** Per entity, for now. Mobs change capabilities often
   (tamed, ridden, transformed), and memory keys already make adding and removing state free. Sparse sets pay off
   for passes over many entities with the same components, which nothing here needs yet: in the pack, 19 brains
   cost 0.28 ms a tick together, so iteration overhead isn't the bottleneck.
2. **Scheduling: per-entity pipeline or world-level passes?** Keep the per-entity pipeline as the default; it
   matches how 1.7.10 ticks entities and keeps each mob's tick self-contained, which made halting, NoAI, death and
   reload simple. Two world-level services are worth adding when crowds grow: a shared path-search budget per
   world tick (searches are already time-sliced, so a queue is a small change) and a level-of-detail scheduler that
   ticks the decision layer of far-away mobs less often while their motors keep committing every tick.
3. **Foreign entities.** Solved without an ECS: the brain slot mixin, the replacement registry keyed by exact class,
   the legacy bridge for a mob's own AI, and per-class suppression mixins where a mob steers outside its AI tick
   (`MixinEntityEnderman`). Checked in the full pack with mobs from six mods.
4. **Saving.** The persistence contract (persist, re-derive, transient keys) covers it; persisted keys are written
   under one NBT tag per mob. Versioning is the missing piece: when a key changes type, `MemoryCodec` should read
   the old form or drop it with a warning. That is a small addition, not a reason for ECS.
5. **Client mirror.** Presentation stays derived: vanilla and mod renderers read vanilla fields, which the motors
   keep up, and multipart bodies run the same chain on both sides. Syncing extra presentation state (animation
   phases, a held victim) should go through a small per-mob sync channel built on the DataWatcher, not a component
   mirror.
6. **Prior art (HECATE, Polyphony).** Their useful lessons are already in: behaviour selected by what a mob has
   (Polyphony's component presence is the replacement registry plus behaviour composition), explicit system order
   (the fixed tick order: memory, sensors, tree, commit), and agents as data (HECATE).

## Recommendation

Don't move to ECS storage. Behavioral already has the properties the literature credits ECS with here
(composition, explicit write sets, deterministic writes, foreign attachment), and the remaining reason, raw
iteration speed over thousands of agents, doesn't apply to a Minecraft server's few hundred mobs. Put the effort
into the two world-level services from question 2 and memory key versioning from question 4.

The brief's exit criterion still applies to those: a world-level path budget or level-of-detail scheduler is done
when traces of the reference mobs match the per-entity version within the parity tolerances (differential test,
McKeeman) and tick time doesn't go up.

## Follow-up

* **Path budget: done.** `SearchBudget` gives each world a node allowance per tick (`pathNodesPerTick`, 4000 by
  default). It splits the allowance among the searches and, when the shares don't go round, serves the
  longest-waiting first, so a crowd takes turns whatever order the world ticks it in. Searches finished at once are
  charged afterwards. In the crowd game test, 20 mobs searching around a wall against a 300-node allowance peaked
  at exactly 300 nodes a tick, and no search waited more than one tick. Under the default allowance, eight walkers
  can search at full speed at once, so the rest of the suite runs as before (all game tests pass).
* **Level of detail: done, with a budget.** See [Levels of detail](../wiki/Levels-Of-Detail.md). Like the LOD Trader,
  it spends a fixed brain time per tick where players would notice it.
* **Component storage: measured again with 1000 to 2000 mobs, still no.** Going through entities and their brains
  hardly shows in profiles. The time goes to chunk lookups, scans for mobs nearby, movement and the network tracker,
  which component storage would leave as they are.
* **Archetype queries: done.** What an ECS does better here is asking for all entities with some type.
  `entity/EntityIndex.java` keeps each world's entities by class, so a search for a rare class, by any mod, goes
  through the few there are instead of every mob in the chunks nearby. It also knows when no entity in the world can
  block movement, which spares every moving mob a scan.
* **Flow fields: not worth it.** With 1000 zombies after one player, path searches took 8% of the mobs' time.
* **Memory key versions: done.** A persisted key can carry a version and an upgrade; its version is saved beside
  the value. An entry saved under another version or type goes through the upgrade, numbers convert to the key's
  number type on their own, and anything else is dropped with a warning. Before, a key that changed type could
  throw while the chunk loaded.
