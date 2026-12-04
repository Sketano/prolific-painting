package com.sketano.prolificpainting.neoforge.compat;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Mixins into other mods (Create, Sable) apply only when that mod is installed, so a missing mod
 * can never cause a crash. The mod is taken from the mixin's package: {@code ...compat.<modid>.mixin}.
 */
public final class OptionalModMixinPlugin implements IMixinConfigPlugin {
    private static final String MARKER = ".compat.";

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        int start = mixinClassName.indexOf(MARKER) + MARKER.length();
        String modId = mixinClassName.substring(start, mixinClassName.indexOf('.', start));
        return LoadingModList.get().getModFileById(modId) != null;
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
