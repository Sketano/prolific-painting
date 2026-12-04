package com.sketano.prolificpainting.fabric.client;

import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.roller.client.RollerItemRendering;
import com.sketano.prolificpainting.spray.client.SprayCanItemRendering;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;

/**
 * Hooks our models into Fabric's model loading: loads the extra models (tool parts, painted brush
 * tip) and wraps block and item models, the way NeoForge's ModifyBakingResult listener does.
 */
final class FabricModels {
    private FabricModels() {}

    static void register() {
        ModelLoadingPlugin.register(context -> {
            // Asked here, on every model load, not at startup: Fabric API's renderer (Indigo) registers
            // itself after our client entry point runs, so a startup check always said "no renderer"
            // and left every block unpainted (Sketano's first Fabric test, Dec 4).
            // Without a renderer that supports Fabric's rendering API, painted blocks can't be drawn:
            // leave block models as they are (blocks simply look unpainted) and say why.
            boolean canPaintBlocks = RendererAccess.INSTANCE.hasRenderer();
            if (!canPaintBlocks) {
                ProlificPainting.LOGGER.warn("No renderer supports Fabric's rendering API, so painted blocks will look unpainted. "
                        + "Fabric API's own renderer (Indigo) or Sodium provides one; check that it isn't turned off.");
            }
            context.addModels(PaintedItemModels.PAINTED_BRUSH);
            context.addModels(RollerItemRendering.MODELS);
            context.addModels(SprayCanItemRendering.MODELS);
            // Wrap last, after other mods have swapped in their own models, so we see the final ones.
            context.modifyModelAfterBake().register(ModelModifier.WRAP_LAST_PHASE, (model, ctx) -> {
                ModelResourceLocation id = ctx.topLevelId();
                if (model == null || id == null) return model; // extra models we loaded by file: leave alone
                if (!id.variant().equals(ModelResourceLocation.INVENTORY_VARIANT)) {
                    return canPaintBlocks && !(model instanceof PaintableFabricModel) ? new PaintableFabricModel(model) : model;
                }
                return wrapItemModel(id, model);
            });
        });
    }

    private static BakedModel wrapItemModel(ModelResourceLocation id, BakedModel model) {
        if (id.id().getNamespace().equals("minecraft") && id.id().getPath().equals("brush")) return PaintedItemModels.brush(model);
        if (!model.isCustomRenderer() && BuiltInRegistries.ITEM.get(id.id()) instanceof BlockItem) return PaintedItemModels.blockItem(model);
        return model;
    }
}
