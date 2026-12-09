# Classic Plus Fixes

Performance fixes made for the Classic Plus 1.20.1 modpack (Forge 47.4.10).

## Mob activation range

Mobs far from every player run their full tick only once every few ticks (4 by default).
Paper servers have done this for years; this is the same idea for Forge, limited to mobs.

A mob always ticks at full speed when it is:

- within 48 blocks of a player (in every direction)
- in a chunk claimed with **FTB Chunks** (any team) - claim your mob farms, animal pens and villager halls
- named, tamed, leashed, carrying a rider or riding something
- fighting something, or hurt in the last few seconds
- part of an active raid
- a boss (`forge:bosses` / `c:bosses` tags, or any mob that can't change dimensions)
- listed in `exemptEntities` in the config

Throttled mobs still age and despawn normally.

Config: `config/classicplusfixes-common.toml`. In game: `/cpfixes status`.

## Building

Push to GitHub. The "Build mod" action builds the jar; download it from the run's
**Artifacts** section (`classicplusfixes-jar`).
