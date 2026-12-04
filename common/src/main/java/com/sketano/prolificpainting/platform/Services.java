package com.sketano.prolificpainting.platform;

import com.sketano.prolificpainting.ProlificPainting;
import java.util.ServiceLoader;

/** Finds the loader-specific implementation of {@link PlatformHelper}. */
public final class Services {
    public static final PlatformHelper PLATFORM = load(PlatformHelper.class);

    private Services() {}

    private static <T> T load(Class<T> type) {
        T service = ServiceLoader.load(type, ProlificPainting.class.getClassLoader())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Prolific Painting: no " + type.getName() + " found. The loader module is missing its META-INF/services entry."));
        ProlificPainting.LOGGER.debug("Loaded {} for {}", service, type.getSimpleName());
        return service;
    }
}
