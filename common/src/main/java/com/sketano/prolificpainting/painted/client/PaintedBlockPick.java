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
 * Each loader calls {@link #tryPick} from its own pick-block hook and cancels vanilla's pick when it
 * returns true.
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
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (!PaintSettings.paintedBlockItems || player == null || level == null || mc.gameMode == null
                || !player.getAbilities().instabuild || !Screen.hasControlDown()
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
        BlockPos pos = hit.getBlockPos();
        PaintEntry paint = ClientPaintCache.get(pos);
        BlockState state = level.getBlockState(pos);
        if (paint == null || paint.block() != state.getBlock()) return false;
        ItemStack stack = cloneStack.get(state, hit, level, pos, player);
        if (!(stack.getItem() instanceof BlockItem)) return false;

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
        return true;
    }
}
