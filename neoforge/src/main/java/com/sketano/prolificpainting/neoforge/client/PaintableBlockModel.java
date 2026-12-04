package com.sketano.prolificpainting.neoforge.client;

import com.sketano.prolificpainting.bucket.PaintHolderBlock;
import com.sketano.prolificpainting.client.ClientPaintCache;
import com.sketano.prolificpainting.client.PaintedQuads;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintFamilies;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Wraps every block model so painted blocks swap their own faces for painted ones while the chunk
 * is built. Nothing is drawn on top, so there's no flicker, and smooth lighting just works.
 *
 * How it works: while meshing, NeoForge asks each block's model for "model data" at its position.
 * We look the position up in the client paint cache; if it's painted we attach the paint to the
 * model data, and getQuads() then returns painted copies of the faces. Unpainted blocks cost one
 * lock-free map lookup and return the original data and quads untouched. Sodium on NeoForge calls
 * the same two methods, so it's covered too.
 */
public final class PaintableBlockModel extends BakedModelWrapper<BakedModel> {
    public static final ModelProperty<PaintEntry> PAINT = new ModelProperty<>();

    public PaintableBlockModel(BakedModel original) {
        super(original);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
        ModelData data = super.getModelData(level, pos, state, modelData);
        PaintEntry paint = com.sketano.prolificpainting.client.PaintLookup.get(level, pos);
        if (paint == null || !PaintFamilies.keepsPaint(paint.block(), state)) return data;
        return data.derive().with(PAINT, paint).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData extraData, @Nullable RenderType renderType) {
        List<BakedQuad> quads = super.getQuads(state, side, rand, extraData, renderType);
        if (state == null) return quads;
        // Glow paint inside a cauldron or bucket lights up its liquid.
        if (state.getBlock() instanceof PaintHolderBlock holder && holder.glowingContents(state)) {
            quads = PaintedQuads.glowLiquid(quads);
        }
        PaintEntry paint = extraData.get(PAINT);
        return paint == null ? quads : PaintedQuads.paint(state, quads, paint);
    }
}
