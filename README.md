# Disintegration Necklace

**Maintainer:** swartzz

Disintegration Necklace is a Fabric mod for Minecraft 26.3 that adds an epic, single-stack magical relic. Its use begins a server-authoritative holy-light strike centered on the selected target's bounding-box footprint, with enormous overhead seals, a descending vertical pillar, a localized impact, and progressive luminous disintegration.

## Features

- Original pixel-art textures for the necklace and spell effects.
- A 48-block, line-of-sight target check for living entities; the impact point is locked to the selected entity's bounding-box center and feet, never to the caster's facing direction.
- Expansive, layered overhead seals, a warning circle, a descending multi-layer pillar with a brilliant white core, moving light streaks, shockwaves, and white-gold-violet fragments.
- A 5.5-block-radius vertical impact cylinder extending 48 blocks above the target area. Living-entity bounding boxes are checked against the cylinder; the caster is excluded, and each affected entity is struck once.
- Server-authoritative damage, impact-target synchronization, duplicate-cast prevention, and body-surface dissolution for multiple targets.
- Entities with at least 200 maximum health cannot be reduced below 1 health by the spell. Terrain is never changed.
- The server broadcasts the authoritative spell age every tick, so visual phases follow server TPS rather than a client wall clock.

## Requirements

- Minecraft 26.3
- Fabric Loader 0.19.5 or newer
- Fabric API 0.161.0+26.3
- Java 25

## Installation

Install Fabric Loader and Fabric API for Minecraft 26.3, then place the built mod JAR in the `mods` folder. For multiplayer, install the mod on both the server and each client so the item is registered and the client visuals are available.

## Getting the necklace in survival

The Wither drops a Disintegration Necklace. It can also be crafted with:

- 1 Nether Star
- 4 Echo Shards
- 4 Amethyst Shards

Arrange the ingredients in a 3×3 crafting grid as follows:

```text
A E A
E N E
A E A
```

`A` is an Amethyst Shard, `E` is an Echo Shard, and `N` is a Nether Star. The recipe unlocks when you obtain a Nether Star.

## How to use it

Hold the necklace and right-click a visible living target within 48 blocks. A wall blocks targeting. The spell locks onto the target's bounding-box center and feet when cast, then forms circles above that impact area and drives a vertical light pillar down from the sky; it never beams horizontally from the player. If there is no valid target or another cast is active, the necklace is not consumed. A successful cast consumes it in survival; creative players keep it. A 96-tick cooldown applies after a successful use.

The visual sequence runs for about 4.1 seconds, with impact after about 2.5 seconds. At impact, living entities whose bounding boxes overlap the vertical cylinder each receive one magic strike; the caster cannot be hit. Ordinary targets receive a lethal strike, while targets with at least 200 maximum health take a single non-lethal hit and cannot be reduced below 1 health. The server controls damage and sends the exact affected entity IDs and tick age to clients. No blocks are destroyed or modified.

## Known limitations

- Spell audio is currently absent: no original `.ogg` assets or custom sound events could be produced here, so unrelated vanilla sounds were removed rather than presented as a finished soundtrack.
- Dissolution uses buffered per-vertex alpha with a moving noisy edge and white-gold/violet tint; it is mesh-resolution rather than a custom per-pixel shader, so the edge follows each entity model's vertex density.
- The necklace keeps its custom 2D item sprite and glint; a separate 3D held-item renderer was not added.
- A global camera shake/full-screen flash is not applied; impact feedback remains in-world to avoid obscuring play.
- The overhaul has not been independently built or gameplay-tested in this editor session.
- This project does not include Gradle wrapper files. Use the editor's **Compile** action to build and download the mod JAR.

## Build and download

1. Click **Compile** in the project editor's top bar.
2. Click **Compile** in the build window.
3. After a successful build, click **Download** for that build.

## Project structure

- `src/main/java/com/disintegration/` — item registration, targeting, server spell timing, cylinder damage, and networking payloads.
- `src/client/java/com/disintegration/client/` — vertical spell geometry, authoritative-tick synchronization, and reusable per-vertex dissolve buffering.
- `src/client/java/com/disintegration/mixin/client/` — entity render-state lookup, translucent dissolve rendering, and model-vertex interception.
- `src/main/resources/assets/disintegration/` — item definition/model, textures, and English localization.
- `src/main/resources/data/disintegration/` — crafting recipe and recipe-unlock advancement.