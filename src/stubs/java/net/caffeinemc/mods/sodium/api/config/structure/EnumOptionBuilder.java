package net.caffeinemc.mods.sodium.api.config.structure;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.caffeinemc.mods.sodium.api.config.StorageEventHandler;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.minecraft.network.chat.Component;

public interface EnumOptionBuilder<E extends Enum<E>> extends StatefulOptionBuilder<E> {
    EnumOptionBuilder<E> setName(Component c);
    EnumOptionBuilder<E> setTooltip(Component c);
    EnumOptionBuilder<E> setStorageHandler(StorageEventHandler h);
    EnumOptionBuilder<E> setImpact(OptionImpact i);
    EnumOptionBuilder<E> setDefaultValue(E v);
    EnumOptionBuilder<E> setBinding(Consumer<E> set, Supplier<E> get);
    EnumOptionBuilder<E> setElementNameProvider(Function<E, Component> f);
}
