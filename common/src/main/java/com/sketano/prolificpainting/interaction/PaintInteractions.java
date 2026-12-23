package com.sketano.prolificpainting.interaction;

import net.minecraft.world.phys.EntityHitResult;

import net.minecraft.world.entity.LivingEntity;

import net.minecraft.world.entity.Entity;

import com.sketano.prolificpainting.splotch.EntityPainting;

import com.sketano.prolificpainting.tools.held.HeldPaintTool;

import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.bucket.BucketContents;
import com.sketano.prolificpainting.bucket.PaintBucketBlock;
import com.sketano.prolificpainting.cauldron.PaintCauldronBlock;
import com.sketano.prolificpainting.color.DyePaintColors;
import com.sketano.prolificpainting.color.PaintColors;
import com.sketano.prolificpainting.painting.PaintManager;
import com.sketano.prolificpainting.palette.PaletteContents;
import com.sketano.prolificpainting.tools.PaintLoad;
import com.sketano.prolificpainting.tools.PaintTools;
import com.sketano.prolificpainting.tools.ToolEvents;
import com.sketano.prolificpainting.tools.PaintTooltips;
import java.util.OptionalInt;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import com.sketano.prolificpainting.platform.Services;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Every right-click-on-a-block behavior of the mod, in one place. Loaders call
 * {@link #onUseBlock} from their "player used an item on a block" event, before vanilla handles
 * the click. Runs on both client and server: the client only predicts (so the hand swings and
 * vanilla doesn't also act), the server does the real work.
 *
 * Order matters: paint containers (cauldrons, buckets) win over painting, so dipping a tool never
 * paints the container. The roller and spray can aren't handled here: they work while held down
 * (see their item classes); only their dipping and washing is.
 */
public final class PaintInteractions {
    /** Set by the client: "does the client think this block is painted?". Never used on the server. */
    public static volatile Predicate<BlockPos> clientIsPainted = pos -> false;

    private PaintInteractions() {}

    /** @return the result to use, or null if this click isn't ours and vanilla should handle it */
    @Nullable
    public static InteractionResult onUseBlock(Player player, Level level, BlockPos pos, Direction face, InteractionHand hand, ItemStack stack) {
        if (player.isSpectator() || stack.isEmpty()) return null;
        BlockState state = level.getBlockState(pos);

        InteractionResult container = null;
        if (state.is(Blocks.WATER_CAULDRON)) container = useOnWaterCauldron(player, level, pos, state, stack);
        else if (state.is(ModContent.paintCauldron.get())) container = useOnPaintCauldron(player, level, pos, state, stack);
        else if (state.is(Blocks.CAULDRON)) container = useOnEmptyCauldron(player, level, pos, stack);
        else if (state.is(ModContent.paintBucketBlock.get())) container = useOnPlacedBucket(player, level, pos, state, stack);
        if (container != null) return container;

        if (PaintSettings.debugDyeClicks && player.isShiftKeyDown()) {
            OptionalInt color = DyePaintColors.colorOf(stack);
            if (color.isPresent()) {
                if (level instanceof ServerLevel server && canEdit(player, server, pos)) {
                    if (PaintManager.paint(server, pos, color.getAsInt())) paintEffects(server, pos, face, color.getAsInt());
                }
                return InteractionResult.sidedSuccess(level.isClientSide());
            }
        }
        return null;
    }

    /**
     * A paint tool, Scrubbing Sponge or wet sponge used on a block, after the block had its turn: called only when the
     * block has no right-click action of its own (or the player is sneaking, which skips it, like
     * placing a block against a chest). So doors open, chests open and machines take the tool, and
     * every other block gets painted; sneak to paint those too. Null = not ours.
     */
    @Nullable
    public static InteractionResult afterBlock(Player player, Level level, BlockPos pos, Direction face, InteractionHand hand, ItemStack stack) {
        if (player.isSpectator() || stack.isEmpty()) return null;
        if (stack.is(Items.BRUSH)) {
            PaintTools.Source source = PaintTools.source(player, hand);
            if (source != null) {
                if (level instanceof ServerLevel server && !player.getCooldowns().isOnCooldown(stack.getItem()) && canEdit(player, server, pos)
                        && PaintManager.paint(server, pos, source.paint().color(), source.paint().glow())) {
                    paintEffects(server, pos, face, source.paint().color());
                    source.use(1);
                    com.sketano.prolificpainting.advancement.PaintAdvancements.painted(player);
                } else if (level.isClientSide() && !player.getCooldowns().isOnCooldown(stack.getItem())) {
                    ToolEvents.clientBrushStroke.accept(player, hand); // first-person dab
                }
                // Always "ours" while there's paint, so archaeology brushing doesn't start.
                return InteractionResult.sidedSuccess(level.isClientSide());
            }
        }
        if (stack.is(Items.WET_SPONGE) && PaintSettings.vanillaWetSpongeScrubs && isPainted(level, pos)) {
            // Only when there's paint, so placing wet sponges still works normally. A bare face of a
            // painted block counts too: the click was meant to scrub, so it shouldn't place the sponge.
            if (level instanceof ServerLevel server && canEdit(player, server, pos) && PaintManager.clearFace(server, pos, face)) {
                scrubEffects(server, pos, face);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if (stack.getItem() instanceof HeldPaintTool tool && tool.canHold(player, hand, stack)) {
            // Real players paint by holding the button (the client starts that). Machines that
            // simulate a player, like Create's deployer, click once at a time: one stroke per click.
            if (player instanceof ServerPlayer server && Services.PLATFORM.isFakePlayer(player)
                    && !player.getCooldowns().isOnCooldown(stack.getItem())) {
                tool.heldAct(server, hand, stack);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return null;
    }

    /**
     * Right-click with an item that reached the item itself: in the air, or at a mob whose own action
     * (trading, leashing, brushing an armadillo...) didn't take the click. A dipped brush paints the
     * mob under the crosshair where it points; a wet sponge scrubs it. Null = not ours.
     */
    @Nullable
    public static InteractionResult onUseItem(Player player, Level level, InteractionHand hand, ItemStack stack) {
        if (player.isSpectator() || stack.isEmpty() || !PaintSettings.entityPaintEnabled) return null;
        if (stack.is(Items.BRUSH)) {
            PaintTools.Source source = PaintTools.source(player, hand);
            if (source == null) return null;
            EntityHitResult hit = EntityPainting.target(player, 0);
            if (hit == null) return null;
            if (!player.getCooldowns().isOnCooldown(stack.getItem())) {
                if (!level.isClientSide()) EntityPainting.paint(player, (LivingEntity) hit.getEntity(), hit.getLocation(), source);
                else ToolEvents.clientBrushStroke.accept(player, hand);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if (stack.is(Items.WET_SPONGE) && EntityPainting.spongeScrubs() && !level.isClientSide()) {
            EntityHitResult hit = EntityPainting.target(player, 0);
            if (hit != null && EntityPainting.scrub(player, (LivingEntity) hit.getEntity())) return InteractionResult.SUCCESS;
        }
        return null;
    }

    /**
     * Sneak + right-click on a mob with a dipped brush or wet sponge, before the mob reacts: always
     * paints (or scrubs), like sneaking does for blocks. Held tools handle sneaking themselves.
     */
    @Nullable
    public static InteractionResult onSneakUseOnEntity(Player player, Level level, InteractionHand hand, ItemStack stack, Entity target) {
        if (!player.isSecondaryUseActive() || !(target instanceof LivingEntity living) || !PaintSettings.entityPaintEnabled) return null;
        if (stack.is(Items.BRUSH)) {
            PaintTools.Source source = PaintTools.source(player, hand);
            if (source == null) return null;
            if (level.isClientSide() && !player.getCooldowns().isOnCooldown(stack.getItem())) {
                ToolEvents.clientBrushStroke.accept(player, hand);
            } else if (!level.isClientSide() && !player.getCooldowns().isOnCooldown(stack.getItem())) {
                EntityHitResult hit = EntityPainting.target(player, 0);
                var at = hit != null && hit.getEntity() == target ? hit.getLocation() : target.getBoundingBox().getCenter();
                EntityPainting.paint(player, living, at, source);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if (stack.is(Items.WET_SPONGE) && EntityPainting.spongeScrubs()) {
            if (!level.isClientSide()) EntityPainting.scrub(player, living);
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return null;
    }

    /**
     * Blocks a paint tool is dipped into or washed in. Clicking one must stay a normal right-click
     * even when the tool has paint, so the client doesn't turn it into "keep painting".
     */
    public static boolean isDipContainer(BlockState state) {
        return state.is(ModContent.paintCauldron.get()) || state.is(Blocks.WATER_CAULDRON)
                || state.is(ModContent.paintBucketBlock.get());
    }

    // --- Cauldrons ---

    @Nullable
    private static InteractionResult useOnWaterCauldron(Player player, Level level, BlockPos pos, BlockState state, ItemStack stack) {
        // Dye + water = paint (keeps the water level).
        DyeColor dye = DyePaintColors.dyeOf(stack);
        if (dye != null) {
            if (level instanceof ServerLevel server) {
                BlockState paint = PaintCauldronBlock.withPaint(ModContent.paintCauldron.get(),
                        state.getValue(LayeredCauldronBlock.LEVEL), PaintColors.indexOf(dye), false);
                server.setBlockAndUpdate(pos, paint);
                server.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
                stack.consume(1, player);
                server.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0f, 1.0f);
                server.sendParticles(dust(PaintColors.rgb(PaintColors.indexOf(dye))), pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 8, 0.25, 0.05, 0.25, 0);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        // Painted tool or palette + water = clean (uses a level, like washing dyed leather armor).
        boolean toolWithPaint = PaintTools.isTool(stack) && stack.has(ModContent.paint.get());
        boolean paletteWithPaint = PaintTools.isPalette(stack)
                && !stack.getOrDefault(ModContent.paletteContents.get(), PaletteContents.EMPTY).isEmpty();
        if (toolWithPaint || paletteWithPaint) {
            if (level instanceof ServerLevel server) {
                stack.remove(ModContent.paint.get());
                stack.remove(ModContent.paletteContents.get());
                LayeredCauldronBlock.lowerFillLevel(state, server, pos);
                server.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.6f, 1.2f);
                server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 10, 0.2, 0.05, 0.2, 0);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return null;
    }

    @Nullable
    private static InteractionResult useOnPaintCauldron(Player player, Level level, BlockPos pos, BlockState state, ItemStack stack) {
        int index = state.getValue(PaintCauldronBlock.COLOR);
        boolean glow = state.getValue(PaintCauldronBlock.GLOW);

        if (stack.is(Items.GLOW_INK_SAC) && PaintSettings.glowPaintEnabled) {
            return makeGlow(player, level, pos, state, stack, glow, state.setValue(PaintCauldronBlock.GLOW, true));
        }
        if (PaintTools.isBucket(stack)) {
            PaintLoad inBucket = BucketContents.levels(stack);
            int bucketLevels = inBucket == null ? 0 : inBucket.amount();
            boolean samePaint = inBucket == null || (BucketContents.colorIndex(inBucket) == index && inBucket.glow() == glow);
            int cauldronLevel = state.getValue(LayeredCauldronBlock.LEVEL);
            if (player.isShiftKeyDown()) {
                // Pour one level back in (same paint only).
                if (inBucket == null || !samePaint || cauldronLevel >= LayeredCauldronBlock.MAX_FILL_LEVEL) return InteractionResult.FAIL;
                if (level instanceof ServerLevel server) {
                    server.setBlockAndUpdate(pos, state.setValue(LayeredCauldronBlock.LEVEL, cauldronLevel + 1));
                    BucketContents.setLevels(stack, inBucket, bucketLevels - 1);
                    server.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6f, 1.2f);
                }
                return InteractionResult.sidedSuccess(level.isClientSide());
            }
            // Take one level into the bucket (empty bucket, or the same paint and not full).
            if (!samePaint || bucketLevels >= PaintSettings.PAINT_BUCKET_CAPACITY) return InteractionResult.FAIL;
            if (level instanceof ServerLevel server) {
                PaintLoad paint = inBucket != null ? inBucket : load(index, glow, 0);
                BucketContents.setLevels(stack, paint, bucketLevels + 1);
                LayeredCauldronBlock.lowerFillLevel(state, server, pos);
                server.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.6f, 1.2f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if (PaintTools.isTool(stack) || PaintTools.isPalette(stack)) {
            return dip(player, level, pos, stack, index, glow, server -> LayeredCauldronBlock.lowerFillLevel(state, server, pos));
        }
        // Buckets, bottles and other cauldron items do nothing to paint. Without this the click
        // falls through to the item itself, and a water bucket pours water on top of the cauldron.
        // (Topping paint up with water isn't allowed either: it would make endless paint from one dye.)
        boolean cauldronItem = CauldronInteraction.EMPTY.map().containsKey(stack.getItem())
                || CauldronInteraction.WATER.map().containsKey(stack.getItem());
        return cauldronItem ? InteractionResult.FAIL : null;
    }

    /** A paint bucket can pour into an empty cauldron, one level per click. */
    @Nullable
    private static InteractionResult useOnEmptyCauldron(Player player, Level level, BlockPos pos, ItemStack stack) {
        if (!PaintTools.isBucket(stack)) return null;
        PaintLoad inBucket = BucketContents.levels(stack);
        if (inBucket == null) return null;
        if (level instanceof ServerLevel server) {
            server.setBlockAndUpdate(pos, PaintCauldronBlock.withPaint(ModContent.paintCauldron.get(), 1,
                    BucketContents.colorIndex(inBucket), inBucket.glow()));
            BucketContents.setLevels(stack, inBucket, inBucket.amount() - 1);
            server.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6f, 1.2f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** A placed paint bucket works like a cauldron for dipping. Empty-hand pickup is in the block itself. */
    @Nullable
    private static InteractionResult useOnPlacedBucket(Player player, Level level, BlockPos pos, BlockState state, ItemStack stack) {
        int levels = state.getValue(PaintBucketBlock.PAINT);
        boolean glow = state.getValue(PaintCauldronBlock.GLOW);
        if (stack.is(Items.GLOW_INK_SAC) && PaintSettings.glowPaintEnabled && levels > 0) {
            return makeGlow(player, level, pos, state, stack, glow, state.setValue(PaintCauldronBlock.GLOW, true));
        }
        if (PaintTools.isTool(stack) || PaintTools.isPalette(stack)) {
            if (levels == 0) return InteractionResult.FAIL;
            return dip(player, level, pos, stack, state.getValue(PaintCauldronBlock.COLOR), glow,
                    server -> server.setBlockAndUpdate(pos, state.setValue(PaintBucketBlock.PAINT, levels - 1)));
        }
        return null;
    }

    private static InteractionResult makeGlow(Player player, Level level, BlockPos pos, BlockState state, ItemStack stack, boolean alreadyGlowing, BlockState glowing) {
        if (alreadyGlowing) return InteractionResult.FAIL;
        if (level instanceof ServerLevel server) {
            server.setBlockAndUpdate(pos, glowing);
            stack.consume(1, player);
            server.playSound(null, pos, SoundEvents.GLOW_INK_SAC_USE, SoundSource.BLOCKS, 1.0f, 1.0f);
            com.sketano.prolificpainting.advancement.PaintAdvancements.madeGlowPaint(player);
            server.sendParticles(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 10, 0.2, 0.05, 0.2, 0);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /**
     * Dips a tool or palette into a paint container: the tool is filled (replacing any other color),
     * a palette gets the paint in a slot. Uses one level, even in creative like vanilla bottles.
     */
    private static InteractionResult dip(Player player, Level level, BlockPos pos, ItemStack stack, int colorIndex, boolean glow,
                                         java.util.function.Consumer<ServerLevel> drainOneLevel) {
        if (level instanceof ServerLevel server) {
            PaintLoad load = load(colorIndex, glow, PaintTools.capacity(stack));
            if (PaintTools.isPalette(stack)) {
                PaletteContents contents = stack.getOrDefault(ModContent.paletteContents.get(), PaletteContents.EMPTY);
                int slot = contents.slotFor(load);
                PaletteContents filled = contents.withSlot(slot, load);
                stack.set(ModContent.paletteContents.get(), new PaletteContents(filled.slots(), slot));
                player.displayClientMessage(Component.translatable("message.prolificpainting.palette.filled", slot + 1, PaintTooltips.paintName(load)), true);
            } else {
                stack.set(ModContent.paint.get(), load);
            }
            drainOneLevel.accept(server);
            server.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.6f, 1.4f);
            // Short pause before a tool can paint (vanilla item cooldown: synced, and shown on the hotbar).
            // Not for palettes: they don't paint themselves, and a cooldown would block switching slots.
            if (PaintSettings.dipCooldownTicks > 0 && PaintTools.isTool(stack)) player.getCooldowns().addCooldown(stack.getItem(), PaintSettings.dipCooldownTicks);
        } else {
            ToolEvents.clientDipped.dipped(player, stack, PaintColors.rgb(colorIndex)); // first-person dip (and the brush's drip)
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static PaintLoad load(int colorIndex, boolean glow, int amount) {
        return new PaintLoad(PaintColors.rgb(colorIndex), PaintColors.dye(colorIndex).getName(), glow && PaintSettings.glowPaintEnabled, amount);
    }

    // --- Helpers ---

    private static boolean isPainted(Level level, BlockPos pos) {
        return level instanceof ServerLevel server ? PaintManager.isPainted(server, pos) : clientIsPainted.test(pos);
    }

    /** Same rules as placing a block: no adventure mode, no spawn protection. */
    public static boolean canEdit(Player player, ServerLevel level, BlockPos pos) {
        return player.getAbilities().mayBuild && level.mayInteract(player, pos);
    }

    /**
     * {@link #canEdit} plus claim mods, for paint that doesn't come from a real right-click or
     * projectile hit (those already pass through the events claim mods watch).
     */
    public static boolean canEditRemotely(Player player, ServerLevel level, BlockPos pos) {
        if (!canEdit(player, level, pos)) return false;
        return !PaintSettings.claimCheck || !(player instanceof ServerPlayer serverPlayer)
                || Services.PLATFORM.claimsAllowEdit(serverPlayer, level, pos);
    }

    public static void paintEffects(ServerLevel level, BlockPos pos, Direction face, int color) {
        level.playSound(null, pos, SoundEvents.BRUSH_GENERIC, SoundSource.BLOCKS, 0.8f, 1.1f);
        var at = pos.getCenter().relative(face, 0.52);
        level.sendParticles(dust(color), at.x, at.y, at.z, 6, 0.25, 0.25, 0.25, 0);
    }

    /** Sponge sound and bubbles where paint was scrubbed off a block (wet sponge and Scrubbing Sponge). */
    public static void scrubEffects(ServerLevel level, BlockPos pos, Direction face) {
        level.playSound(null, pos, SoundEvents.SPONGE_ABSORB, SoundSource.BLOCKS, 0.8f, 1.3f);
        var at = pos.getCenter().relative(face, 0.52);
        level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y, at.z, 8, 0.25, 0.25, 0.25, 0.02);
    }

    public static DustParticleOptions dust(int rgb) {
        return new DustParticleOptions(new Vector3f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f), 1.0f);
    }
}
