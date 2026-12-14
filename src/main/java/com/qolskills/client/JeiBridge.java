package com.qolskills.client;

import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * JEI: por defecto la lista de ingredientes solo aparece cuando escribes en el buscador (la barra sigue ahí).
 * Se impone sobre la config de JEI y de otros mods cada vez que se abre un inventario, salvo que en el engranaje
 * actives "JEI siempre visible". Sin dependencia: por reflexión, y si JEI no está no hace nada.
 */
public final class JeiBridge {
    private static boolean broken;

    private JeiBridge() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (e.getScreen() instanceof AbstractContainerScreen<?>) apply();
        });
    }

    private static Object call(Object o, String name) throws Exception {
        Method m = o.getClass().getMethod(name);
        m.setAccessible(true);
        return m.invoke(o);
    }

    static void apply() {
        if (broken || !ModList.get().isLoaded("jei")) return;
        try {
            Optional<?> cfgs = (Optional<?>) Class.forName("mezz.jei.common.Internal").getMethod("getOptionalClientConfigs").invoke(null);
            if (cfgs.isEmpty()) return;
            Object client = call(cfgs.get(), "getClientConfig");
            Object value = call(client, "hideIngredientsWhenNotSearching");
            boolean want = !HudConfig.jeiAlways();
            if (Boolean.valueOf(want).equals(call(value, "get"))) return;
            for (Method s : value.getClass().getMethods())
                if (s.getName().equals("set") && s.getParameterCount() == 1) { s.setAccessible(true); s.invoke(value, want); return; }
        } catch (Throwable t) {
            broken = true;
            com.qolskills.QolSkills.LOG.info("JEI: no se pudo ajustar 'ocultar hasta buscar' ({})", t.toString());
        }
    }
}
