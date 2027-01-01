# Natural spawning

Start the game once with compatible builds of Behavioral and the mods you want to configure.
Edit `config/<modid>/spawning.cfg` in the server or single-player instance, then restart.
Each participating mod writes its own file. Use the generated species names.

Adventura Arcana Core uses the same rules as Mob Rewind. Enable `mobs.giraffe` to generate
`config/adventuraarcanacore/spawning.cfg`. The `giraffe` entry controls natural spawning.
For an external spawner, use the entity ID `adventuraarcanacore.giraffe`.

For example, to allow built-in Grottol spawns in dimensions 0 and -15 between Y 5 and 40, edit
`config/mobrewindmm/spawning.cfg`.

```text
spawning {
    grottol {
        S:mode=builtin
        S:dimensions=0,-15
        I:minY=5
        I:maxY=40
    }
}
```

| Mode | Spawn selection |
| --- | --- |
| `builtin` | Keep the mod's spawn entries, weights and placement rules. Apply dimension and Y limits to natural candidates. |
| `external` | Skip the mod's registration for this species. Add an entry in JAS, RiftFlux or another spawner. Its spawn policy replaces the built-in one, including height limits. |
| `disabled` | Skip registration and reject the species in the natural candidate list and the mob's placement check. |

In builtin mode, `dimensions=default` keeps the original dimension rules. A comma-separated
list of signed dimension IDs admits only those dimensions. Use `*` to allow all dimensions.
Invalid lists produce a warning and fall back to the original dimension rules. An invalid
list leaves valid height settings in effect. External mode ignores these limits.

All participating mods get the Forge and passive generation filters. To expand an existing
dimension restriction the mob must also use `NaturalSpawns.dimensionRule()` for its own
dimension check, as Mob Rewind MM does. Custom spawn handlers can call
`NaturalSpawns.allows(type, y, dimension)`. Biome, terrain and lighting checks still apply.

Bounds include both endpoints. The defaults are `minY=0` and `maxY=-1` (no upper limit).
Y is the proposed placement height, before any lift for flying mobs. A height range can
narrow an existing habitat. It cannot make an otherwise unsuitable biome or cave eligible.
Check the log for invalid ranges or unrecognized modes. Those entries use the original behavior.

External mode keeps collision and fluid checks. Keep the mob itself enabled, even when an
external spawner owns its placement. For independent spawners that force placement without
calling normal checks, disable unwanted entries in that spawner too. Use the mode per species.
Installing JAS or RiftFlux alone leaves existing settings in effect.

For aquatic mobs, Behavioral checks every block in the center column of the hitbox for
water. Shore species can also use dry ground with solid support if the mod calls
`NaturalSpawns.allowShore`. These checks do not measure the size of the pool.

With Rift Flux 1.5.5B, Behavioral identifies external swimmers that use land mob classes
as water creatures. This adds no spawn entries. Supply the species, biomes and dimensions
in the Rift Flux whitelist. If another mod forces a spawn and skips the entity check,
it also skips these safeguards.

## How the checks work

Behavioral filters the candidate list returned by Forge before weighted selection. It retains
the order, weights and pack sizes of the remaining entries. It never edits the shared biome
list. With no active restrictions the list passes through unchanged.

With matching builds, a mod can register additional built-in checks through
`NaturalSpawns.candidateRules()` after configuring its species. For example, a night-only
fish contributes no weight during the day. These checks run at the proposed block in a
loaded chunk. Keep them deterministic and cheap. Leave random rolls, group spacing and
collision checks on the entity, since later pack members can land at different positions.
External species skip the built-in checks.

Some Biomic layers share a biome's spawn list. A mod can use `NaturalSpawns.registerLayer`
to supply entries for the stored key at the proposed position. Behavioral offers these
entries to Forge listeners before filtering the result. Listeners can remove entries,
change weights or cancel the event. A spawner that reads the raw biome list directly
will miss these position-specific changes.

Minecraft chooses a passive pack before finding its height during chunk generation. Each
placement is checked once the height is known, so a rejected position can be retried.
Structure generation, breeding, commands, spawn eggs and vanilla spawner blocks keep their
own rules. This setting does not remove mobs already in the world.
