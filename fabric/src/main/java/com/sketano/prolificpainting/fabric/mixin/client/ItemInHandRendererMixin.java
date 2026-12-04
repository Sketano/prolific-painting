package com.sketano.prolificpainting.fabric.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sketano.prolificpainting.ModContent;
import com.sketano.prolificpainting.sponge.client.ScrubBob;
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
 * The Scrubbing Sponge moves up and down in first person while scrubbing. NeoForge lets an item add
 * to its hand placement; Fabric has no such hook, so this nudges the item just before vanilla
 * draws it in hand. Every other item returns after one item check.
 */
@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void prolificpainting$scrubBob(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swingProgress,
                                          ItemStack stack, float equipProgress, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!stack.is(ModContent.scrubbingSponge.get())) return;
        float offset = ScrubBob.offset(partialTick);
        if (offset != 0f) pose.translate(0f, offset, 0f);
    }
}
