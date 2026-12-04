package com.sketano.prolificpainting.gun;

import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.ProlificPainting;
import com.sketano.prolificpainting.spray.PaintShooting;
import com.sketano.prolificpainting.tools.PaintTools;
import com.sketano.prolificpainting.tools.PaintTooltips;
import com.sketano.prolificpainting.tools.held.HeldPaintTool;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

/**
 * Paint gun: fill its tank in a paint cauldron or bucket, hold the use button to fire paint blobs.
 * Blobs paint blocks and splotch mobs/players for a little damage (normal damage rules, including
 * the short invulnerability after each hit).
 *
 * Enchantments (data-driven, in data/prolificpainting/enchantment/):
 * - Viscosity I-III: more damage per level.
 * - Spray: fires every tick in a wider spray instead of single shots.
 */
public class PaintGunItem extends Item implements HeldPaintTool {
    public static final ResourceKey<Enchantment> VISCOSITY = ResourceKey.create(Registries.ENCHANTMENT, ProlificPainting.id("viscosity"));
    public static final ResourceKey<Enchantment> SPRAY = ResourceKey.create(Registries.ENCHANTMENT, ProlificPainting.id("spray"));
    private static final int ENCHANTABILITY = 10; // like iron tools
    private static final float SHOT_SPEED = 2.5f, SHOT_SPREAD = 0.5f;
    private static final float SPRAY_SPEED = 1.6f, SPRAY_SPREAD = 6.0f;

    public PaintGunItem(Properties properties) {
        super(properties);
    }

    private static int level(ServerPlayer player, ItemStack stack, ResourceKey<Enchantment> key) {
        return player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(key)
                .map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, stack)).orElse(0);
    }

    @Override
    public boolean canHold(Player player, InteractionHand hand, ItemStack stack) {
        return PaintSettings.paintGunEnabled && PaintTools.source(player, hand) != null;
    }

    @Override
    public int heldInterval(ServerPlayer player, ItemStack stack) {
        return 1; // single shots are paced by the item cooldown (see heldAct), Spray fires every tick
    }

    @Override
    public boolean waitsOutCooldown() {
        return true;
    }

    @Override
    public boolean heldAct(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        PaintTools.Source source = PaintTools.source(player, hand);
        if (source == null) return false;
        float damage = (float) (PaintSettings.paintGunDamage + level(player, stack, VISCOSITY) * PaintSettings.viscosityDamagePerLevel);
        boolean spray = level(player, stack, SPRAY) > 0;
        PaintShooting.fire(player, source, spray ? SPRAY_SPEED : SHOT_SPEED, spray ? SPRAY_SPREAD : SHOT_SPREAD, damage,
                spray ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.SLIME_SQUISH_SMALL, spray ? 0.12f : 0.6f, spray ? 1.9f : 1.6f);
        // Vanilla item cooldown (Nov 30, Sketano): the hotbar shows the white cooldown sweep, like ender pearls.
        if (!spray) {
            player.getCooldowns().addCooldown(this, PaintSettings.paintGunCooldown);
        }
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (PaintTools.switchesPalette(player, hand)) return InteractionResultHolder.pass(stack); // let the palette switch
        return canHold(player, hand, stack) ? InteractionResultHolder.consume(stack) : InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        return player != null && canHold(player, context.getHand(), context.getItemInHand()) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public int getEnchantmentValue() {
        return ENCHANTABILITY;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        PaintTooltips.appendLoad(stack, tooltip, "tooltip.prolificpainting.paint_gun.dip");
    }

    /**
     * Paint amounts change with every stroke; that alone shouldn't replay the "switched item"
     * animation (the tool would keep dipping out of view while in use). Loader hook: NeoForge's
     * IItemExtension method of the same name; Fabric's equivalent goes in its own module.
     */
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return PaintTools.reequips(oldStack, newStack, slotChanged);
    }
}
