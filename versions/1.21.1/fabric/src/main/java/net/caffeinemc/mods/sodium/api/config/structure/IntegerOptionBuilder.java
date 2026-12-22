package net.caffeinemc.mods.sodium.api.config.structure;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.caffeinemc.mods.sodium.api.config.StorageEventHandler;
import net.caffeinemc.mods.sodium.api.config.option.ControlValueFormatter;
import net.minecraft.network.chat.Component;

/**
 * Compile-time stub of Sodium's config API; see {@link net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint}.
 */
public interface IntegerOptionBuilder extends OptionBuilder {

    IntegerOptionBuilder setName(Component name);

    IntegerOptionBuilder setStorageHandler(StorageEventHandler handler);

    IntegerOptionBuilder setTooltip(Component tooltip);

    IntegerOptionBuilder setDefaultValue(Integer value);

    IntegerOptionBuilder setRange(int min, int max, int step);

    IntegerOptionBuilder setValueFormatter(ControlValueFormatter formatter);

    IntegerOptionBuilder setBinding(Consumer<Integer> setter, Supplier<Integer> getter);
}
