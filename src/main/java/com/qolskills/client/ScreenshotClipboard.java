package com.qolskills.client;

import java.io.File;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.Locale;
import net.minecraft.Util;
import net.neoforged.neoforge.client.event.ScreenshotEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Cada captura (F2) se copia también al portapapeles como imagen. */
public final class ScreenshotClipboard {
    private ScreenshotClipboard() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(ScreenshotClipboard::shot);
    }

    private static void shot(ScreenshotEvent e) {
        if (e.isCanceled()) return;
        byte[] png;
        try {
            png = e.getImage().asByteArray();
        } catch (Exception ex) {
            return;
        }
        Util.ioPool().execute(() -> copy(png));
    }

    private static void copy(byte[] png) {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        try {
            if (os.contains("win")) {
                File f = temp(png);
                run(null, "powershell", "-STA", "-NoProfile", "-Command",
                        "Add-Type -AssemblyName System.Windows.Forms; Add-Type -AssemblyName System.Drawing; "
                                + "$i=[System.Drawing.Image]::FromFile('" + f.getAbsolutePath().replace("'", "''") + "'); "
                                + "[System.Windows.Forms.Clipboard]::SetImage($i); $i.Dispose()");
            } else if (os.contains("mac")) {
                File f = temp(png);
                run(null, "osascript", "-e", "set the clipboard to (read (POSIX file \"" + f.getAbsolutePath() + "\") as «class PNGf»)");
            } else if (System.getenv("WAYLAND_DISPLAY") != null && exists("wl-copy")) {
                run(png, "wl-copy", "--type", "image/png");
            } else {
                run(png, "xclip", "-selection", "clipboard", "-t", "image/png", "-i");
            }
        } catch (Exception ignored) {
            // sin herramienta de portapapeles: solo se guarda el archivo, como siempre
        }
    }

    private static File temp(byte[] png) throws Exception {
        File f = File.createTempFile("qolskills-shot", ".png");
        f.deleteOnExit();
        Files.write(f.toPath(), png);
        return f;
    }

    private static boolean exists(String cmd) {
        for (String dir : System.getenv().getOrDefault("PATH", "").split(File.pathSeparator))
            if (new File(dir, cmd).canExecute()) return true;
        return false;
    }

    private static void run(byte[] stdin, String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        try (OutputStream o = p.getOutputStream()) {
            if (stdin != null) o.write(stdin);
        }
        p.waitFor(10, java.util.concurrent.TimeUnit.SECONDS);
    }
}
