package com.sketano.prolificpainting.painted;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.painting.PaintEntry;
import com.sketano.prolificpainting.painting.PaintManager;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Painted blocks as items: placing a painted block item paints it, and breaking a painted block
 * with Silk Touch drops it painted (normal breaking drops it plain). Server only.
 */
public final class PaintedBlocks {
    /**
     * Paint of blocks broken this tick. Paint is cleared the moment a block is removed, which is
     * before its drops are made, so it's noted when breaking starts. Cleared every tick.
     */
    private static final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<PaintEntry>> BROKEN = new HashMap<>();

    private PaintedBlocks() {}

    /** A player placed blocks (several for beds and doors). Paints them if the item was painted. */
    public static void onPlaced(Player player, ServerLevel level, List<BlockPos> positions, BlockState placed) {
        if (!PaintSettings.paintedBlockItems) return;
        PaintedBlock paint = paintIn(player, placed);
        if (paint == null) return;
        PaintEntry entry = paint.placedAs(placed);
        for (BlockPos pos : positions) PaintManager.place(level, pos, entry);
    }

    /** The paint on the item that placed this block. Both loaders call this before the placed item is used up. */
    @Nullable
    private static PaintedBlock paintIn(Player player, BlockState placed) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            PaintedBlock paint = stack.get(ModContent.paintedBlock.get());
            if (paint != null && stack.getItem() instanceof BlockItem item && item.getBlock() == placed.getBlock()) return paint;
        }
        return null;
    }

    /** A player is about to break a block. */
    public static void onBreaking(ServerLevel level, BlockPos pos) {
        if (!PaintSettings.paintedBlockItems || !PaintManager.isPainted(level, pos)) return;
        PaintEntry entry = PaintManager.get(level, pos);
        if (entry != null) BROKEN.computeIfAbsent(level.dimension(), k -> new Long2ObjectOpenHashMap<>()).put(pos.asLong(), entry);
    }

    /** The block's drops, as item entities (NeoForge's drops event): with Silk Touch, the block's own item keeps the paint. */
    public static void onDrops(ServerLevel level, BlockPos pos, BlockState state, List<ItemEntity> drops, ItemStack tool) {
        PaintedBlock paint = takeSilkTouchPaint(level, pos, state, tool);
        if (paint == null) return;
        for (ItemEntity drop : drops) {
            ItemStack stack = drop.getItem();
            if (applyTo(stack, state, paint)) drop.setItem(stack);
        }
    }

    /** The same for drops still as item stacks, before they're spawned (Fabric, which has no drops event). */
    public static void onDropStacks(ServerLevel level, BlockPos pos, BlockState state, List<ItemStack> drops, ItemStack tool) {
        PaintedBlock paint = takeSilkTouchPaint(level, pos, state, tool);
        if (paint == null) return;
        for (ItemStack stack : drops) applyTo(stack, state, paint);
    }

    /** The paint the broken block's item should keep, or null. Forgets the noted paint either way. */
    @Nullable
    private static PaintedBlock takeSilkTouchPaint(ServerLevel level, BlockPos pos, BlockState state, ItemStack tool) {
        Long2ObjectOpenHashMap<PaintEntry> broken = BROKEN.get(level.dimension());
        PaintEntry entry = broken == null ? null : broken.remove(pos.asLong());
        if (entry == null || entry.block() != state.getBlock() || !hasSilkTouch(level, tool)) return null;
        return PaintedBlock.of(entry, state);
    }

    /** Paints the stack if it is the broken block's own item. */
    private static boolean applyTo(ItemStack stack, BlockState state, PaintedBlock paint) {
        if (!(stack.getItem() instanceof BlockItem item) || item.getBlock() != state.getBlock()) return false;
        stack.set(ModContent.paintedBlock.get(), paint);
        return true;
    }

    private static boolean hasSilkTouch(ServerLevel level, ItemStack tool) {
        return !tool.isEmpty() && level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(Enchantments.SILK_TOUCH)
                .map(silk -> EnchantmentHelper.getItemEnchantmentLevel(silk, tool) > 0).orElse(false);
    }

    /** End of each server tick. */
    public static void tick() {
        if (!BROKEN.isEmpty()) BROKEN.clear();
    }
}
