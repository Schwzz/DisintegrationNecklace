# Disintegration Necklace

**Maintainer:** swartzz

Disintegration Necklace is a Fabric mod for Minecraft 26.3 that adds an epic, single-stack magical relic. Its use begins a server-authoritative spell sequence with animated sigils, a layered beam, luminous fragments, and a gradual target shrink.

## Features

- Original pixel-art textures for the necklace and spell effects.
- A 48-block, line-of-sight target check for living entities.
- A staged spell with rotating magical seals, a textured energy beam, and white, gold, and violet disintegration fragments.
- Server-side damage and duplicate-cast prevention, with spell visuals synchronized to nearby clients.
- Targets with at least 200 maximum health are protected from the lethal final strike; the spell cannot reduce them below 1 health.
- Distinct vanilla sound cues mark activation, formation, charging, release, impact, disintegration, and aftermath.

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

Hold the necklace and right-click a visible living target within 48 blocks. A wall blocks targeting. If there is no valid target, the cast does not start and the necklace is not consumed. A successful cast consumes the necklace in survival; creative players keep it. A 96-tick cooldown applies after a successful use.

The spell takes about 4.6 seconds to finish. Damage is applied in stages; ordinary targets receive a lethal final magic strike, while targets with at least 200 maximum health cannot be reduced below 1 health by the spell. The sequence and its damage are controlled by the server.

## Known limitations

- Audio uses distinct vanilla Minecraft sound events; this project does not currently include original sound recordings or generated `.ogg` assets.
- The mod has not been gameplay-tested in a live Minecraft session.
- This project does not include Gradle wrapper files. Use the editor's **Compile** action to build and download the mod JAR.

## Build and download

1. Click **Compile** in the project editor's top bar.
2. Click **Compile** in the build window.
3. After a successful build, click **Download** for that build.

## Project structure

- `src/main/java/com/disintegration/` — item registration, targeting, server spell timing, damage, and networking.
- `src/client/java/com/disintegration/client/` — client spell geometry and synchronized visual effects.
- `src/client/java/com/disintegration/mixin/client/` — entity render-state lookup and gradual target shrinking.
- `src/main/resources/assets/disintegration/` — item definition/model, textures, and English localization.
- `src/main/resources/data/disintegration/` — crafting recipe and recipe-unlock advancement.