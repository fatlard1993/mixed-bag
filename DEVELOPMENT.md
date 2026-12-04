# Mixed Bag - Development Guide

For what the mod is and how it plays, see [README.md](README.md).

## Installation

Install on the server beside Pandorical, which it depends on and compiles against as a sibling
checkout (`../pandorical`, included as a subproject). Vanilla clients can still use the bag: the
enchantment is data, sent to every client as it joins, and the blocks it places are vanilla; only
the settings screen needs Pandorical on the client. Version targets live in
`gradle.properties` (Minecraft, loader, Fabric API) and `fabric.mod.json` (Java).

## How it works

| File | What it does |
|------|-------------|
| `Main.java` | Makes bundles enchantable at the table, and listens for clicks |
| `Mixing.java` | Draws a block from the bag, weighted by count or next in the pattern, places it, takes it out; refuses the bundle use a vanilla client sends straight after; opens the settings on a sneaking use in the air |
| `MixSettings.java` | The bag's mode, pattern and place in it, kept in its `minecraft:custom_data` so vanilla clients carry it |
| `MixingScreen.java` | The settings as a Pandorical screen, rebuilt after every press; a client without Pandorical's screens is told it needs them |
| `data/mixed-bag-justfatlard/enchantment/mixing.json` | The enchantment: bundles only, one level |
| `data/minecraft/tags/enchantment/non_treasure.json` | Puts it in the table's, the loot's and the librarians' lists, which vanilla builds from this tag |
| `enchantment_descriptions/mixing.json` | Its line in Disenchanting Lectern's prose, inert without it |
| `pvp-dimensions/demo.json` | Its demo in PvP Dimensions' onboarding, inert without it |

## Testing

`./gradlew runClientGameTest` checks Mixing reaches the table, the loot and the librarians, then
empties a mixed bag onto the ground a click at a time: as many of each as it held, nothing from a
bundle without it, and the rest kept in the bag when a vanilla client's use follows the click. Then
a patterned bag lays its pattern in order and skips a step it has run out of, and the settings
screen opens on a sneaking use, builds, trims and clears a pattern from presses, refuses a block
the bag does not hold, and leaves the bag's contents alone. The full run
(`-Ptest.level=full`) covers all of it.

## Art

`generate_icon.py` cuts the icon out of the vanilla jar: a bundle with a mix of blocks at its mouth. Deterministic; re-run it after a Minecraft version bump.
