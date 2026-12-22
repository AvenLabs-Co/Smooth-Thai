package net.caffeinemc.mods.sodium.api.config.structure;

import net.minecraft.network.chat.Component;

/**
 * Compile-time stub of Sodium's config API; see {@link net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint}.
 */
public interface OptionGroupBuilder {

    OptionGroupBuilder setName(Component name);

    OptionGroupBuilder addOption(OptionBuilder option);
}
