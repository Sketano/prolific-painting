package com.sketano.prolificpainting.compat;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Mixins into other mods (Create, Flywheel, Sable) apply only when that mod is installed, so a
 * missing mod can never cause a crash. The mod ID is taken from the mixin's package:
 * {@code ...compat.<modid>.mixin}. Each loader subclasses this with its own "is this mod loaded?"
 * check and names the subclass as the "plugin" in its optional Mixin configs.
 *
 * <p>This runs while Mixin is starting up, before any of our other classes may load, so the
 * subclass must ask the loader's early mod list directly (not through PlatformHelper, whose
 * implementation touches game classes).
 */
public abstract class OptionalModMixinPlugin implements IMixinConfigPlugin {
    private static final String MARKER = ".compat.";

    /** Whether a mod with this ID is installed. Called during Mixin startup. */
    protected abstract boolean isModLoaded(String modId);

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        int start = mixinClassName.indexOf(MARKER) + MARKER.length();
        String modId = mixinClassName.substring(start, mixinClassName.indexOf('.', start));
        return isModLoaded(modId);
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
