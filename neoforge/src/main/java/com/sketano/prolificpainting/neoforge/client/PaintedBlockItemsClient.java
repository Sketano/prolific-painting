package com.sketano.prolificpainting.neoforge.client;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.client.ClientPaintCache;
import com.sketano.prolificpainting.client.PaintedQuads;
import com.sketano.prolificpainting.painted.PaintedBlock;
import com.sketano.prolificpainting.painting.PaintEntry;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.Nullable;

/** Client side of painted block items: tooltip, Ctrl + pick-block, and the painted look in hand and inventory. */
final class PaintedBlockItemsClient {
    private PaintedBlockItemsClient() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> {
            PaintedBlock paint = event.getItemStack().get(ModContent.paintedBlock.get());
            if (paint != null) event.getToolTip().add(1, paint.describe());
        });
        NeoForge.EVENT_BUS.addListener(PaintedBlockItemsClient::onPickBlock);
    }

    /**
     * Creative Ctrl + middle-click (vanilla's "copy with data") on a painted block gives the painted
     * block. Same steps as vanilla's pick-block, plus the paint; everything else is left to vanilla.
     */
    private static void onPickBlock(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (!event.isPickBlock() || !PaintSettings.paintedBlockItems || player == null || level == null || mc.gameMode == null
                || !player.getAbilities().instabuild || !Screen.hasControlDown()
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        PaintEntry paint = ClientPaintCache.get(pos);
        BlockState state = level.getBlockState(pos);
        if (paint == null || paint.block() != state.getBlock()) return;
        ItemStack stack = state.getCloneItemStack(hit, level, pos, player);
        if (!(stack.getItem() instanceof BlockItem)) return;

        BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
        if (blockEntity != null) { // what vanilla's Ctrl-pick copies
            CompoundTag tag = blockEntity.saveCustomAndMetadata(level.registryAccess());
            blockEntity.removeComponentsFromTag(tag);
            BlockItem.setBlockEntityData(stack, blockEntity.getType(), tag);
            stack.applyComponents(blockEntity.collectComponents());
        }
        stack.set(ModContent.paintedBlock.get(), new PaintedBlock(paint.color(), paint.glow()));

        Inventory inventory = player.getInventory();
        inventory.setPickedItem(stack);
        mc.gameMode.handleCreativeModeItemAdd(player.getItemInHand(InteractionHand.MAIN_HAND), 36 + inventory.selected);
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    /**
     * Wraps every block item's model so a painted stack is drawn painted.
     * Skips models drawn by code (chests, beds, Create-style block items): they have no quads to
     * paint, and their renderers often look the model up again and cast it to their own type
     * (Create's CustomRenderedItemModelRenderer does), which a wrapper breaks.
     */
    static void wrapItemModels(Map<ModelResourceLocation, BakedModel> models) {
        for (Item item : BuiltInRegistries.ITEM) {
            if (!(item instanceof BlockItem)) continue;
            ModelResourceLocation key = ModelResourceLocation.inventory(BuiltInRegistries.ITEM.getKey(item));
            BakedModel model = models.get(key);
            if (model == null || model instanceof Wrapped || model.isCustomRenderer()) continue;
            models.put(key, new Wrapped(model));
        }
    }

    /** Unchanged model whose overrides swap in a painted copy for painted stacks. */
    private static final class Wrapped extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides overrides;

        Wrapped(BakedModel original) {
            super(original);
            this.overrides = new Overrides(original.getOverrides());
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }
    }

    private static final class Overrides extends ItemOverrides {
        /** Painted copies per (model, paint). Small and bounded: render thread only. */
        private static final int CACHE_SIZE = 64;
        private final ItemOverrides original;
        private final Map<Key, BakedModel> painted = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Key, BakedModel> eldest) {
                return size() > CACHE_SIZE;
            }
        };

        private record Key(BakedModel model, PaintedBlock paint) {}

        Overrides(ItemOverrides original) {
            this.original = original;
        }

        @Nullable
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
            BakedModel base = original.resolve(model, stack, level, entity, seed);
            PaintedBlock paint = stack.get(ModContent.paintedBlock.get());
            if (paint == null || base == null) return base;
            return painted.computeIfAbsent(new Key(base, paint), k -> new Painted(k.model(), k.paint()));
        }
    }

    /** A painted copy of an item model. Quads are converted once per side and kept. */
    private static final class Painted extends BakedModelWrapper<BakedModel> {
        private final PaintedBlock paint;
        private final Map<Direction, List<BakedQuad>> sides = new EnumMap<>(Direction.class);
        private List<BakedQuad> general;

        Painted(BakedModel original, PaintedBlock paint) {
            super(original);
            this.paint = paint;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
            return getQuads(state, side, rand, ModelData.EMPTY, null);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType type) {
            if (side == null) {
                if (general == null) general = paint(originalModel.getQuads(state, null, rand, data, type));
                return general;
            }
            return sides.computeIfAbsent(side, s -> paint(originalModel.getQuads(state, s, rand, data, type)));
        }

        private List<BakedQuad> paint(List<BakedQuad> quads) {
            List<BakedQuad> out = new ArrayList<>(quads.size());
            for (BakedQuad quad : quads) out.add(PaintedQuads.paint(quad, paint.color(), paint.glow()));
            return out;
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this); // the wrapped model would otherwise draw itself, unpainted
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            // Apply the original's hand/GUI positioning, but keep drawing the painted copy
            // (the wrapper default would hand back the original model here).
            originalModel.applyTransform(context, pose, leftHand);
            return this;
        }
    }
}
