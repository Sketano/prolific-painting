package com.sketano.prolificpainting.client.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sketano.prolificpainting.ProlificPainting;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.minecraft.util.ExtraCodecs;

/**
 * Re-registers an existing animated texture under a new name with a different animation speed.
 *
 * Stand-in for the paint textures ({@code prolificpainting:block/paint_still}, {@code paint_flow}):
 * a slowed-down copy of vanilla's water, made at runtime (nothing of Mojang's is shipped). As soon as
 * a real file exists for the sprite (textures/block/paint_still.png, from the mod or a resource pack),
 * that file is used instead, with its own .mcmeta animation, so nothing else has to change.
 */
public record RetimedTextureSource(ResourceLocation texture, ResourceLocation sprite, int frametime) implements SpriteSource {
    public static final MapCodec<RetimedTextureSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceLocation.CODEC.fieldOf("texture").forGetter(RetimedTextureSource::texture),
            ResourceLocation.CODEC.fieldOf("sprite").forGetter(RetimedTextureSource::sprite),
            ExtraCodecs.POSITIVE_INT.fieldOf("frametime").forGetter(RetimedTextureSource::frametime)
    ).apply(i, RetimedTextureSource::new));
    public static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);
    public static final ResourceLocation TYPE_ID = ProlificPainting.id("retimed");

    @Override
    public void run(ResourceManager resources, Output output) {
        Optional<Resource> own = resources.getResource(sprite.withPath(p -> "textures/" + p + ".png"));
        if (own.isPresent()) {
            output.add(sprite, own.get()); // the real texture exists: use it as is
            return;
        }
        Optional<Resource> file = resources.getResource(texture.withPath(p -> "textures/" + p + ".png"));
        if (file.isEmpty()) {
            ProlificPainting.LOGGER.warn("Retimed texture {}: {} not found", sprite, texture);
            return;
        }
        output.add(sprite, loader -> load(file.get()));
    }

    private SpriteContents load(Resource file) {
        try (InputStream in = file.open()) {
            NativeImage image = NativeImage.read(in);
            AnimationMetadataSection original = file.metadata().getSection(AnimationMetadataSection.SERIALIZER)
                    .orElse(AnimationMetadataSection.EMPTY);
            FrameSize frame = original.calculateFrameSize(image.getWidth(), image.getHeight());
            // Empty frame list = every frame in order, each shown for `frametime` ticks.
            AnimationMetadataSection slower = new AnimationMetadataSection(List.of(), frame.width(), frame.height(),
                    frametime, original.isInterpolatedFrames());
            ResourceMetadata metadata = new ResourceMetadata.Builder().put(AnimationMetadataSection.SERIALIZER, slower).build();
            return new SpriteContents(sprite, frame, image, metadata);
        } catch (IOException | RuntimeException ex) {
            ProlificPainting.LOGGER.warn("Couldn't build retimed texture {}", sprite, ex);
            return null;
        }
    }

    @Override
    public SpriteSourceType type() {
        return TYPE;
    }
}
