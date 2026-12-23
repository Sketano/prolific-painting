package com.sketano.prolificpainting.painted.client;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.client.ClientPaintCache;
import com.sketano.prolificpainting.painted.PaintedBlock;
import com.sketano.prolificpainting.painting.PaintEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Creative Ctrl + middle-click (vanilla's "copy with data") on a painted block gives the painted
 * block item. Same steps as vanilla's pick-block, plus the paint; everything else is left to vanilla.
 * NeoForge calls {@link #tryPick} from its pick-block event and cancels vanilla's pick when it
 * returns true. Fabric lets vanilla pick as usual and adds the paint to the picked stack through
 * Fabric API's pick event ({@link #paintPicked}).
 */
public final class PaintedBlockPick {
    private PaintedBlockPick() {}

    /** The item a block gives on pick-block. Loaders differ: NeoForge lets blocks see the hit and the player. */
    @FunctionalInterface
    public interface CloneStack {
        ItemStack get(BlockState state, BlockHitResult hit, ClientLevel level, BlockPos pos, Player player);
    }

    /** Gives the painted block if the player Ctrl-picked one in creative. True if it did (skip vanilla's pick). */
    public static boolean tryPick(CloneStack cloneStack) {
        Minecraft mc = Minecraft.getInstance();
        PaintEntry paint = pickedPaint(mc);
        if (paint == null) return false;
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        BlockHitResult hit = (BlockHitResult) mc.hitResult;
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        ItemStack stack = cloneStack.get(state, hit, level, pos, player);
        if (!(stack.getItem() instanceof BlockItem)) return false;

        BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
        if (blockEntity != null) { // what vanilla's Ctrl-pick copies
            CompoundTag tag = blockEntity.saveCustomAndMetadata(level.registryAccess());
            blockEntity.removeComponentsFromTag(tag);
            BlockItem.setBlockEntityData(stack, blockEntity.getType(), tag);
            stack.applyComponents(blockEntity.collectComponents());
        }
        stack.set(ModContent.paintedBlock.get(), PaintedBlock.of(paint, state));

        Inventory inventory = player.getInventory();
        inventory.setPickedItem(stack);
        mc.gameMode.handleCreativeModeItemAdd(player.getItemInHand(InteractionHand.MAIN_HAND), 36 + inventory.selected);
        return true;
    }

    /**
     * The stack vanilla picked (block entity data already copied), with the block's paint added when
     * the player Ctrl-picked a painted block in creative; otherwise the stack unchanged.
     */
    public static ItemStack paintPicked(ItemStack picked) {
        if (!(picked.getItem() instanceof BlockItem)) return picked;
        Minecraft mc = Minecraft.getInstance();
        PaintEntry paint = pickedPaint(mc);
        if (paint == null) return picked;
        BlockState state = mc.level.getBlockState(((BlockHitResult) mc.hitResult).getBlockPos()); // both checked by pickedPaint
        ItemStack painted = picked.copy();
        painted.set(ModContent.paintedBlock.get(), PaintedBlock.of(paint, state));
        return painted;
    }

    /** The paint to give the picked block: only for creative Ctrl + pick on a block with current paint. Else null. */
    @org.jetbrains.annotations.Nullable
    private static PaintEntry pickedPaint(Minecraft mc) {
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (!PaintSettings.paintedBlockItems || player == null || level == null || mc.gameMode == null
                || !player.getAbilities().instabuild || !Screen.hasControlDown()
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        PaintEntry paint = ClientPaintCache.get(hit.getBlockPos());
        return paint != null && paint.block() == level.getBlockState(hit.getBlockPos()).getBlock() ? paint : null;
    }
}
