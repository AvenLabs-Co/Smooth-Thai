package net.caffeinemc.mods.sodium.api.config.structure;

import net.minecraft.resources.ResourceLocation;

/**
 * Compile-time stub of Sodium's config API; see {@link net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint}.
 */
public interface ConfigBuilder {

    ModOptionsBuilder registerOwnModOptions();

    OptionPageBuilder createOptionPage();

    OptionGroupBuilder createOptionGroup();

    IntegerOptionBuilder createIntegerOption(ResourceLocation id);
}
