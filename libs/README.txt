distanthorizons-api-3.3.3.jar: the API classes (com.seibel.distanthorizons.api / coreapi) from
DistantHorizons-3.3.3-1.21.1-fabric-neoforge.jar, used at compile time only (never shipped in our jar).
Distant Horizons is LGPL-3.0; licenses alongside. To update: extract those two packages from a newer DH jar.

distanthorizons-internals-3.3.3.jar: ChunkWrapper_neoforge and core/wrapperInterfaces from the same DH jar,
only so neoforge/.../compat/PaintAwareChunkWrapper compiles (DH has no API to skip its "chunk unchanged" check).
The API and internals jars were re-checked against DH 3.4.0 (Dec 2026): the 3.4.0 API only adds methods we don't use,
and the internals we use (ChunkWrapper_neoforge / ChunkWrapper constructors, IChunkWrapper.getBlockBiomeHashCode) are unchanged.
Re-checked against the 3.4.1 source (Dec 23 2026, not its jar): the API and those internals are unchanged. 3.4.1 does drop rebuild
requests for a chunk it is still converting; common/.../compat/distanthorizons/RebuildRequests asks again.

distanthorizons-fabric-stub-3.4.0.jar: a stand-in for DH's Fabric chunk wrapper (com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper),
compiled from stub-src/distanthorizons-fabric/ with Mojang names, so fabric/.../compat/distanthorizons/PaintAwareChunkWrapper compiles.
Only the constructor and getBlockBiomeHashCode() exist, both throw: the real class from DH is used at runtime. Never shipped.
DH's real class uses intermediary names (class_2791 = ChunkAccess); Loom remaps ours to match when the jar is built.
To rebuild (from the repo root, MC = the Mojang-named Minecraft jar Loom keeps in .gradle/loom-cache/minecraftMaven/.../minecraft-merged-*.jar):
  javac --release 21 -cp "MC;libs/distanthorizons-internals-3.3.3.jar" -d build/dhstub libs/stub-src/distanthorizons-fabric/com/seibel/distanthorizons/common/wrappers/chunk/ChunkWrapper.java
  jar cf libs/distanthorizons-fabric-stub-3.4.0.jar -C build/dhstub .

jade-api-15.10.6.jar: the API classes (snownee/jade/api) from Jade-1.21.1-NeoForge-15.10.6.jar, compile only, never shipped.
Jade-1.21.1-Fabric-15.10.6.jar has the same API (checked Dec 2026), so this one jar serves both loaders.
Jade is by Snownee, licensed CC BY-NC-SA 4.0 (https://github.com/Snownee/Jade).

create-stubs-6.0.10.jar: a few Create 6.0.10 classes (Contraption, StructureTransform, ClientContraption, VirtualRenderWorld, ScrollInstance,
ScrollTransformedInstance), catnip's SpriteShiftEntry (Ponder, bundled with Create) and
Flywheel's VisualizationLevel, compile only, for the optional Create mixins. Create and Flywheel are MIT licensed.
sable-stubs-2.0.6.jar: Sable's SubLevelAssemblyHelper (+ AssemblyTransform), compile only, for the optional Sable mixin.
Sable is PolyForm Shield 1.0.0. Never shipped in our jar.
sable-fabric-1.21.1-2.0.6 was checked (Dec 2026): the classes and methods our Sable mixins target exist with the same shape on Fabric.

flywheel-api-1.0.6.jar: Flywheel 1.0.6's API and lib packages (dev/engine_room/flywheel/api, /lib), taken from the flywheel jar bundled in
Create 6.0.10, compile only, for the optional Flywheel paint (neoforge/.../compat/flywheel). Flywheel is MIT licensed
(flywheel-LICENSE.md). Never shipped in our jar.
