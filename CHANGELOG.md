# Changelog

All notable changes to Prolific Painting, newest first. Written for players and pack makers.

## Unreleased

- New tool: the Detail Brush. It paints only the block face you click, so one block can have up to six different paints, glow paint included. Dip it like the regular brush, or paint from a palette or paint bucket in your other hand. Doors, chests, plants and similar blocks are still painted whole. New options: turn it off, and strokes per dip.
- Blocks painted by face keep each face when pushed by pistons, falling, broken with Silk Touch and placed again, or saved in structures, and the paint turns with the block. A painted block item names all its paints. Jade shows the paint of the face you look at.
- The Scrubbing Sponge and wet sponge scrub only the face you point at if the block was painted by face. Blocks painted whole are still scrubbed whole.
- Painting in heavily painted areas takes less work for the game, and a roller stroke now reaches other players as one update per chunk instead of one per block. Painted chunks also take less data to send and save.
- Worlds painted in earlier versions load as before and are converted as they save. Back up first if you might go back: older versions of the mod can't read block paint saved by this one.
- Multiplayer: the server and all players need to update together. On NeoForge a mismatch is refused when joining; on Fabric, players on another version won't see block paint.
- Painted blocks, pistons and piston heads now stay painted while a piston moves them, instead of going bare until they land.
- Distant Horizons 3.4.1: new paint should no longer go missing in the distance when Distant Horizons was busy with that chunk while you painted.

## 0.2.0-beta

- Fabric version: Prolific Painting now runs on Fabric for Minecraft 1.21.1 as well as NeoForge, with the same features and the same config files. On Fabric it needs Fabric API and Forge Config API Port; install Mod Menu to open the config screen. Works with Sodium, Iris, Jade and Distant Horizons. Not on Fabric: Create and Flywheel support (Create has no Fabric version for 1.21.1) and Sable support. Claim protection on Fabric works with claim mods that support the Common Protection API.
- The paint gun kicks back on each shot in first person (it trembles with the Spray enchantment), replacing the small dip each shot used to give. Other first-person tool motion (brush, roller, spray can, palette, dipping) is in an early state and will be improved in a later version. Each tool's motion can be turned off in the client config (new options: Animate Brush, Animate Palette, Animate Tool Dipping).
- Paint gives away invisible mobs and players: mobs see them as if they weren't invisible until the paint fades or washes off. The effect stays, and their body still doesn't show. Server option Paint Reveals Invisible to Mobs turns it off.
- The Scrubbing Sponge now scrubs painted cauldrons and painted paint buckets (sneak to scrub a placed paint bucket, since a normal click picks it up).
- Breaking or mining a painted block now throws particles in the paint's color, and glow paint's particles glow. Can be turned off with the client option Painted Particles.
- A tool held next to a palette or a paint bucket no longer shows its own paint meter, since it paints from the palette or bucket (which shows its own meter).
- Scrubbing the last paint off a chunk now leaves no empty paint record behind.
- For addon and modpack developers: the mod's Java code moved from `com.prolificpainting` to `com.sketano.prolificpainting`. Nothing changes in game, and worlds, configs, datapacks and item IDs are untouched.

## 0.1.4-beta

- The mod's code is now MIT licensed. Art, models and sounds stay All Rights Reserved. The mod list shows both, and both license files ship in the jar.
- Painted pistons keep their paint when they retract, and the piston head now wears the piston's paint. Painting or scrubbing an extended piston covers both base and head. (#2)
- Blocks pushed by a piston, or pulled by a sticky piston, keep their paint. Blocks a piston breaks still lose it.
- Glow paint now glows on moving Create contraptions, with Flywheel on or off.
- Paint now shows on placed mob and player heads, including the dragon and piglin heads. (#3)
- With Create and Sable, painted machine parts (cogwheels, shafts...) on a Sable sub-level now show their paint while Flywheel is on.

## 0.1.3-beta

- New tool: the Scrubbing Sponge. Hold right-click on painted blocks or mobs to scrub the paint off. It never dries out, needs no water, and never gets placed by accident. Crafted from one sponge; the recipe unlocks when you pick up a sponge.
- New advancement tab with two advancements: First Coat and Glow Up.

## 0.1.1-beta and 0.1.2-beta

- Painted blocks with connected textures (such as Create's fluid tanks and casings) no longer turn invisible.
- One-block Sable sub-levels now show their paint.

## 0.1.0-beta

- First public beta.
