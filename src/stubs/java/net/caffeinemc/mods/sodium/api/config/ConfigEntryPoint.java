package net.caffeinemc.mods.sodium.api.config;

/** Solo para compilar (no va en el jar): firma de la API de Sodium 0.8. */
public interface ConfigEntryPoint {
    default void registerConfigEarly(net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder b) {}

    void registerConfigLate(net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder b);
}
