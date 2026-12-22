package net.caffeinemc.mods.sodium.api.config;

import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;

/**
 * Compile-time stub of Sodium's config API entry point.
 *
 * <p>Sodium 0.8.x is published with a newer Fabric Loom than this project uses, so Loom refuses to
 * remap the real jar (and there is no way to opt out of that check). These minimal stubs mirror the
 * exact signatures Sodium 0.8.15 exposes for the calls SmoothThai makes. They are excluded from the
 * published jar (see {@code jar { exclude 'net/caffeinemc/**' }} in {@code build.gradle}); the real
 * Sodium classes are used at runtime.</p>
 */
public interface ConfigEntryPoint {

    default void registerConfigEarly(ConfigBuilder builder) {
    }

    void registerConfigLate(ConfigBuilder builder);
}
