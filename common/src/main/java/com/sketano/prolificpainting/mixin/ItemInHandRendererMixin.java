package com.sketano.prolificpainting.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sketano.prolificpainting.tools.client.HandMotion;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * First-person tool motion (HandMotion): moves a paint tool, the palette or the Scrubbing Sponge
 * just before vanilla draws it in your hand, once the hand has been placed. Every other item
 * returns after an item check.
 *
 * Why a Mixin: Fabric has no hook here at all. NeoForge has one, IClientItemExtensions
 * .applyForgeHandTransform, but it is registered per item and only once per item (a second
 * registration crashes the game, ClientExtensionsManager), so we can't use it for vanilla's brush
 * without risking a crash with any mod that also registers it. One shared Mixin keeps both loaders
 * alike. Replaces the Fabric-only sponge Mixin and the NeoForge sponge hook (Dec 4).
 */
@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void prolificpainting$toolMotion(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swingProgress,
                                            ItemStack stack, float equipProgress, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        HandMotion.apply(pose, player, hand, stack, partialTick);
    }
}
