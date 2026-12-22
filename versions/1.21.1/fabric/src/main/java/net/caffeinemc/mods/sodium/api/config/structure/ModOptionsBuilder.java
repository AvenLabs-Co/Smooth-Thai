package net.caffeinemc.mods.sodium.api.config.structure;

import net.minecraft.resources.ResourceLocation;

/**
 * Compile-time stub of Sodium's config API; see {@link net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint}.
 */
public interface ModOptionsBuilder {

    ModOptionsBuilder setNonTintedIcon(ResourceLocation icon);

    ModOptionsBuilder addPage(PageBuilder page);
}
