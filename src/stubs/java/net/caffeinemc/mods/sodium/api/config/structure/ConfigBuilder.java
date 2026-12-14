package net.caffeinemc.mods.sodium.api.config.structure;

import net.minecraft.resources.ResourceLocation;

public interface ConfigBuilder {
    ModOptionsBuilder registerOwnModOptions();
    OptionPageBuilder createOptionPage();
    OptionGroupBuilder createOptionGroup();
    BooleanOptionBuilder createBooleanOption(ResourceLocation id);
    <E extends Enum<E>> EnumOptionBuilder<E> createEnumOption(ResourceLocation id, Class<E> c);
}
