package com.qolskills.storage.client;

import com.qolskills.storage.StationMenu;
import com.qolskills.storage.Storage;
import com.qolskills.storage.TerminalMenu;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

public final class StorageClient {
    private StorageClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> {
            e.register(Storage.TERMINAL_MENU.get(), TerminalScreen::new);
            e.register(Storage.STATION_MENU.get(), StationScreen::new);
        });
    }

    public static void list(Storage.TermList p) {
        var pl = Minecraft.getInstance().player;
        if (pl != null && pl.containerMenu instanceof TerminalMenu m && m.containerId == p.id()) {
            m.items = p.items();
            m.counts = p.counts();
            m.sources = p.sources();
            m.stations = p.stations();
            m.channel = p.channel();
            m.version++;
        }
    }

    public static void station(Storage.StationInfo p) {
        var pl = Minecraft.getInstance().player;
        if (pl != null && pl.containerMenu instanceof StationMenu m && m.containerId == p.id()) m.info = p;
    }

    /** 1234 -> 1234, 12345 -> 12.3k, 1234567 -> 1.2M */
    public static String count(long n) {
        if (n < 10_000) return String.valueOf(n);
        if (n < 1_000_000) return String.format(java.util.Locale.ROOT, n < 100_000 ? "%.1fk" : "%.0fk", n / 1000.0);
        if (n < 1_000_000_000) return String.format(java.util.Locale.ROOT, n < 100_000_000 ? "%.1fM" : "%.0fM", n / 1_000_000.0);
        return String.format(java.util.Locale.ROOT, "%.1fG", n / 1_000_000_000.0);
    }
}
