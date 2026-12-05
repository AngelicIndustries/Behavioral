# Commands

`/behavioral` needs op. It lists behaviour-driven entities, streams one entity's decisions to your HUD, dumps traces
to `logs/behavioral/`, and switches replacements. The [cheat sheet](Cheatsheet.md) has every command on one page.

## The test cow

The dev environment registers a test cow. It flees from players and otherwise chooses between grazing, walking
and looking around. Hunger rises over time and makes grazing more attractive. Hit it in survival and it winds up,
charges and headbutts you, once per hit; it remembers a hit for 10 seconds. Push it into water and it swims to the
nearest shore by reflex.

1. `/behavioral spawn 3` spawns three around you.
2. `/behavioral traits` lists the nearest (or watched) cow's activities as clickable chips: green is on, red and
   struck through is off. Click one to toggle it for that cow; it stays toggled across restarts. Hover for its
   selector and rank. The `[banners]` chip at the end toggles banners.
3. `/behavioral banners` shows an inspection banner above every brain-driven mob within 24 blocks:
   * name, health and status: `ok`, `foreign <n>`, `FAILED` or `NoAI`;
   * a running reflex, in aqua;
   * each running selector's activity and how long it has run, then every option's score, the running one
     underlined. Colours follow rank: red for the highest, gold for the next, green below. Struck-through grey
     means off;
   * running state machines, in purple, with time in state;
   * memory, then the activities turned off.
4. `/behavioral watch` streams the full decision trace of one cow to the left of the HUD. `/behavioral unwatch`
   hides it.
5. `/behavioral set <key> <value>` changes the watched cow's memory, e.g. `/behavioral set hunger 1` to make it
   graze now.
6. `/behavioral report` lists every brain-driven mob with its cost and foreign writes; `/behavioral dump` writes the
   watched one's trace to `logs/behavioral/`; `/behavioral banners <id>` prints one banner as text, e.g. from the
   server console.
