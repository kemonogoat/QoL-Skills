package net.caffeinemc.mods.sodium.api.config.structure;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.caffeinemc.mods.sodium.api.config.StorageEventHandler;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.minecraft.network.chat.Component;

public interface BooleanOptionBuilder extends StatefulOptionBuilder<Boolean> {
    BooleanOptionBuilder setName(Component c);
    BooleanOptionBuilder setTooltip(Component c);
    BooleanOptionBuilder setStorageHandler(StorageEventHandler h);
    BooleanOptionBuilder setImpact(OptionImpact i);
    BooleanOptionBuilder setDefaultValue(Boolean v);
    BooleanOptionBuilder setBinding(Consumer<Boolean> set, Supplier<Boolean> get);
}
