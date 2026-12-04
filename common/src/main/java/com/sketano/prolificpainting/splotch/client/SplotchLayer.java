package com.sketano.prolificpainting.splotch.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sketano.prolificpainting.PaintSettings;
import com.sketano.prolificpainting.splotch.Splotch;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/**
 * Draws paint splotches on any mob or player: the entity's own model is drawn again with its paint
 * layer ({@link SplotchCanvas}): blobs cut out of a grayscale copy of its own skin, tinted.
 * Same "Color" blend as painted blocks. Because it reuses the model and its animation, it works for
 * every mob without per-mob art, and the splotches move with the body. Splotches with a hit point
 * sit where the paint hit ({@link SplotchPlacement}); the rest use a fixed spot per variant.
 */
public class SplotchLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    public SplotchLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        // Paint on an invisible mob or player stays visible, in its own colors (Nov 30, Sketano): the
        // body stays invisible, only the paint shows. A world rule (paintRevealsInvisible) can turn it off.
        if (!PaintSettings.showSplotches || (entity.isInvisible() && !PaintSettings.paintRevealsInvisible)) return;
        List<Splotch> splotches = ClientSplotches.get(entity.getId());
        if (splotches.isEmpty()) return;
        ResourceLocation skin = getTextureLocation(entity);
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0f);
        SplotchCanvas.render(entity, splotches, skin, getParentModel(), pose, buffers, light, overlay, partialTick);
    }
}
