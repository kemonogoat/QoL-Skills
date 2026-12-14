package com.qolskills.client;

import com.qolskills.QolSkills;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.minecraft.network.chat.Component;

/**
 * Página "QoL & Skills" en el menú de vídeo de Sodium (API de Sodium 0.8, se carga desde neoforge.mods.toml con
 * "sodium:config_api_user"; sin Sodium esta clase no se usa nunca).
 */
public class SodiumOptions implements ConfigEntryPoint {
    @Override
    public void registerConfigLate(ConfigBuilder b) {
        var mode = b.createEnumOption(QolSkills.id("dynamic_lights"), DynLights.Mode.class)
                .setName(Component.translatable("qolskills.dynlights"))
                .setTooltip(Component.translatable("qolskills.dynlights.tip"))
                .setImpact(OptionImpact.MEDIUM)
                .setDefaultValue(DynLights.Mode.FAST)
                .setElementNameProvider(m -> Component.translatable("qolskills.dynlights." + m.name().toLowerCase(java.util.Locale.ROOT)))
                .setBinding(DynLights::setMode, DynLights::mode)
                .setStorageHandler(HudConfig::save);
        var items = b.createBooleanOption(QolSkills.id("dynamic_lights_items"))
                .setName(Component.translatable("qolskills.dynlights.items"))
                .setTooltip(Component.translatable("qolskills.dynlights.items.tip"))
                .setImpact(OptionImpact.LOW)
                .setDefaultValue(true)
                .setBinding(DynLights::setItems, DynLights::items)
                .setStorageHandler(HudConfig::save);
        b.registerOwnModOptions().addPage(b.createOptionPage()
                .setName(Component.translatable("qolskills.dynlights.page"))
                .addOptionGroup(b.createOptionGroup().setName(Component.translatable("qolskills.dynlights")).addOption(mode).addOption(items)));
    }
}
