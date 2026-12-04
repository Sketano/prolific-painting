# Changelog

All notable changes to Prolific Painting, newest first. Written for players and pack makers.

## Unreleased

- Groundwork for the upcoming Fabric version: shared code reorganised so both versions behave the same. Nothing changes in game.
- Fabric version in progress: the Fabric build now runs the whole server side (painting, tools, claims, saving) and draws everything: painted blocks and glow paint, the roller and spray can, painted items, paint on mobs and players, the paint meter, arm poses and painted falling blocks. Jade and Distant Horizons work on Fabric too: Jade shows a block's paint, and paint shows in distant terrain. Sable is not supported on Fabric yet. Install Mod Menu to open the config screen on Fabric. On Fabric, Forge Config API Port is required, and the same config files are used on both loaders. Create and Flywheel support stays NeoForge-only (Create has no Fabric version for 1.21.1).
- Paint tools move in your hands (first person): the brush dabs forward as it paints and drips after dipping, the roller pushes out and strokes back and forth while rolling, the spray can rattles when you start spraying after a pause and sputters when it runs dry, the paint gun kicks back on each shot (it trembles with Spray), the palette is held tilted toward you in your off hand, and every tool dips when you fill it. Each tool's motion can be turned off in the client config (new options: Animate Brush, Animate Palette, Animate Tool Dipping). The paint gun's kick replaces the small dip each shot used to give.
- Paint gives away invisible mobs and players: mobs see them as if they weren't invisible until the paint fades or washes off. The effect stays, and their body still doesn't show. Server option Paint Reveals Invisible to Mobs turns it off.
- The Scrubbing Sponge now scrubs painted cauldrons and painted paint buckets (sneak to scrub a placed paint bucket, since a normal click picks it up).
- Breaking or mining a painted block now throws particles in the paint's color, and glow paint's particles glow. Can be turned off with the client option Painted Particles.
- A tool held next to a palette or a paint bucket no longer shows its own paint meter, since it paints from the palette or bucket (which shows its own meter).
- Scrubbing the last paint off a chunk now leaves no empty paint record behind.
- For addon and modpack developers: the mod's Java code moved from `com.prolificpainting` to `com.sketano.prolificpainting`. Nothing changes in game, and worlds, configs, datapacks and item IDs are untouched.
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
