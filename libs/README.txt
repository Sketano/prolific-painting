distanthorizons-api-3.3.3.jar: the API classes (com.seibel.distanthorizons.api / coreapi) from
DistantHorizons-3.3.3-1.21.1-fabric-neoforge.jar, used at compile time only (never shipped in our jar).
Distant Horizons is LGPL-3.0; licenses alongside. To update: extract those two packages from a newer DH jar.

distanthorizons-internals-3.3.3.jar: ChunkWrapper_neoforge and core/wrapperInterfaces from the same DH jar,
only so neoforge/.../compat/PaintAwareChunkWrapper compiles (DH has no API to skip its "chunk unchanged" check).

jade-api-15.10.6.jar: the API classes (snownee/jade/api) from Jade-1.21.1-NeoForge-15.10.6.jar, compile only, never shipped.
Jade is by Snownee, licensed CC BY-NC-SA 4.0 (https://github.com/Snownee/Jade).

create-stubs-6.0.10.jar: a few Create 6.0.10 classes (Contraption, StructureTransform, ClientContraption, VirtualRenderWorld, ScrollInstance,
ScrollTransformedInstance), catnip's SpriteShiftEntry (Ponder, bundled with Create) and
Flywheel's VisualizationLevel, compile only, for the optional Create mixins. Create and Flywheel are MIT licensed.
sable-stubs-2.0.6.jar: Sable's SubLevelAssemblyHelper (+ AssemblyTransform), compile only, for the optional Sable mixin.
Sable is PolyForm Shield 1.0.0. Never shipped in our jar.

flywheel-api-1.0.6.jar: Flywheel 1.0.6's API and lib packages (dev/engine_room/flywheel/api, /lib), taken from the flywheel jar bundled in
Create 6.0.10, compile only, for the optional Flywheel paint (neoforge/.../compat/flywheel). Flywheel is MIT licensed
(flywheel-LICENSE.md). Never shipped in our jar.
