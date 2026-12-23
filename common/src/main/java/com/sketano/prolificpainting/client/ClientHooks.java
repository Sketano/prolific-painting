package com.sketano.prolificpainting.client;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.bucket.BucketContents;
import com.sketano.prolificpainting.cauldron.PaintCauldronBlock;
import com.sketano.prolificpainting.client.blockentity.BlockEntityPainting;
import com.sketano.prolificpainting.client.blockentity.SkullPainting;
import com.sketano.prolificpainting.client.texture.PaintableSprites;
import com.sketano.prolificpainting.color.PaintColors;
import com.sketano.prolificpainting.interaction.PaintInteractions;
import com.sketano.prolificpainting.painted.PaintedBlock;
import com.sketano.prolificpainting.painting.PaintMapColors;
import com.sketano.prolificpainting.roller.client.RollerSpin;
import com.sketano.prolificpainting.splotch.client.ClientSplotches;
import com.sketano.prolificpainting.splotch.client.SplotchTextures;
import com.sketano.prolificpainting.sponge.client.ScrubBob;
import com.sketano.prolificpainting.spray.client.SprayLoopSound;
import com.sketano.prolificpainting.spray.client.SprayPush;
import com.sketano.prolificpainting.tools.PaintTools;
import com.sketano.prolificpainting.tools.PaintTooltips;
import com.sketano.prolificpainting.tools.ToolEvents;
import com.sketano.prolificpainting.tools.client.BrushDrip;
import com.sketano.prolificpainting.tools.client.HandMotion;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColor;
import net.minecraft.client.color.item.ItemColor;
import net.minecraft.client.renderer.item.ClampedItemPropertyFunction;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

/**
 * What the mod does on general client events (ticks, logging out, reloads, tooltips), and the
 * color and model-property functions both loaders register. Each loader calls these from its own
 * events so both behave the same. Client only: never load this on a dedicated server.
 */
public final class ClientHooks {
    private ClientHooks() {}

    /** Connects shared code to client-only lookups. Call once while the client starts. */
    public static void init() {
        PaintSettings.onTextureSettingsChanged = () -> Minecraft.getInstance().execute(() -> Minecraft.getInstance().reloadResourcePacks());
        PaintInteractions.clientIsPainted = ClientPaintCache::isPainted;
        PaintMapColors.clientPaint = PaintLookup::get;
        ToolEvents.clientDipped = HandMotion::dipped;
        ToolEvents.clientBrushStroke = HandMotion::brushStroke;
    }

    /** End of every client tick. Each feature returns at once when it has nothing to do. */
    public static void onClientTick() {
        HeldToolClient.tick();
        RollerSpin.tick();
        SprayPush.tick();
        ScrubBob.tick();
        HandMotion.tick();
        BrushDrip.tick();
        ClientSplotches.tick(PaintSettings.rainWashMultiplier, PaintSettings.waterWashMultiplier);
        ClientMovingPaint.tick();
        SplotchTextures.tick();
        SkullPainting.tick();
        SprayLoopSound.clientTick();
    }

    /** Leaving a world or server: drop everything cached for it. */
    public static void onLoggedOut() {
        ClientPaintCache.clear();
        ClientFallingPaint.clear();
        ClientMovingPaint.clear();
        ClientSplotches.clear();
        SplotchTextures.clear();
        SkullPainting.clear();
    }

    public static void onChunkUnloaded(ChunkPos pos) {
        ClientPaintCache.removeChunk(pos);
    }

    /** An entity left the client's level. */
    public static void onEntityLeave(Entity entity) {
        ClientFallingPaint.forget(entity);
    }

    /** Resource reload (skins, resource packs, paint brightness): rebuild splotch and painted-head textures on next use. */
    public static void onResourcesReloaded() {
        SplotchTextures.clear();
        SkullPainting.clear();
    }

    /** A texture atlas was (re)built: forget sprite lookups made against the old one. */
    public static void onAtlasStitched(TextureAtlas atlas) {
        if (atlas.location().equals(InventoryMenu.BLOCK_ATLAS)) PaintableSprites.clearCache();
        BlockEntityPainting.onAtlasStitched(atlas);
    }

    /** Extra tooltip lines: the paint on a painted block item, and the vanilla brush's paint. */
    public static void appendTooltip(ItemStack stack, List<Component> tooltip) {
        PaintedBlock paint = stack.get(ModContent.paintedBlock.get());
        if (paint != null) tooltip.add(1, paint.describe());
        PaintTooltips.appendBrush(stack, tooltip);
    }

    /** Items that show the paint meter where the durability bar goes. */
    public static List<Item> paintMeterItems() {
        return List.of(Items.BRUSH, ModContent.detailBrush.get(), ModContent.paintRoller.get(), ModContent.sprayCan.get(), ModContent.paintGun.get(),
                ModContent.palette.get(), ModContent.paintBucket.get());
    }

    /** Items whose paint areas are tinted by {@link #toolColor()}. */
    public static List<Item> tintedToolItems() {
        return List.of(Items.BRUSH, ModContent.detailBrush.get(), ModContent.paintRoller.get(), ModContent.sprayCan.get(), ModContent.palette.get(),
                ModContent.paintBucket.get(), ModContent.paintGun.get());
    }

    /** Paint areas on tools, in the paint's color (or a palette's held in the other hand). */
    public static ItemColor toolColor() {
        return (stack, layer) -> PaintTools.tint(stack, otherHand(Minecraft.getInstance().player, stack), layer);
    }

    /** Cauldron and bucket liquids (tint index 0): the color index is in the block state. */
    public static BlockColor paintLiquidColor() {
        return (state, level, pos, tintIndex) -> tintIndex == 0
                ? 0xFF000000 | PaintColors.rgb(state.getValue(PaintCauldronBlock.COLOR))
                : -1;
    }

    /** Model property {@code prolificpainting:filled} on the paint bucket: 1 when it holds paint. */
    public static ClampedItemPropertyFunction bucketFilled() {
        return (stack, level, entity, seed) -> BucketContents.paint(stack) != null ? 1.0f : 0.0f;
    }

    /** Model property {@code prolificpainting:filled} on the paint gun and Detail Brush: 1 when it shows paint (its own, or a palette's in the other hand). */
    public static ClampedItemPropertyFunction toolFilled() {
        return (stack, level, entity, seed) -> {
            ItemStack other = entity instanceof Player player ? otherHand(player, stack) : ItemStack.EMPTY;
            return PaintTools.shownPaint(stack, other) != null ? 1.0f : 0.0f;
        };
    }

    /**
     * The item in the other hand of whoever holds {@code stack}, so a tool can show the color of a
     * palette held next to it. Empty if nobody (we know of) is holding it.
     */
    public static ItemStack otherHand(@Nullable LivingEntity holder, ItemStack stack) {
        if (holder == null) return ItemStack.EMPTY;
        if (holder.getMainHandItem() == stack) return holder.getItemInHand(InteractionHand.OFF_HAND);
        if (holder.getOffhandItem() == stack) return holder.getItemInHand(InteractionHand.MAIN_HAND);
        return ItemStack.EMPTY;
    }
}
