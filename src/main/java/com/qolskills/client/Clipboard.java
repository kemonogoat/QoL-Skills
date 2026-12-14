package com.qolskills.client;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.time.Duration;
import java.util.Locale;
import net.minecraft.client.Minecraft;

/** Leer una imagen del portapapeles del sistema (o una ruta / URL de imagen copiada como texto). */
public final class Clipboard {
    private Clipboard() {}

    /** Bytes de la imagen (PNG/JPG...) o null. Bloquea: llamar fuera del hilo del juego. */
    static byte[] image(String text) {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        try {
            byte[] b = null;
            if (os.contains("win")) {
                File f = File.createTempFile("qolskills-paste", ".png");
                f.delete();
                run("powershell", "-STA", "-NoProfile", "-Command",
                        "Add-Type -AssemblyName System.Windows.Forms; Add-Type -AssemblyName System.Drawing; "
                                + "$i=[System.Windows.Forms.Clipboard]::GetImage(); if($i){$i.Save('" + f.getAbsolutePath().replace("'", "''")
                                + "',[System.Drawing.Imaging.ImageFormat]::Png)}");
                if (f.exists()) { b = Files.readAllBytes(f.toPath()); f.delete(); }
                if (b == null || b.length <= 8) {   // archivo copiado (p. ej. un .gif desde el explorador)
                    String path = new String(run("powershell", "-STA", "-NoProfile", "-Command",
                            "Add-Type -AssemblyName System.Windows.Forms; $l=[System.Windows.Forms.Clipboard]::GetFileDropList(); if($l.Count -gt 0){$l[0]}")).trim();
                    File pf = new File(path);
                    if (!path.isEmpty() && pf.isFile() && pf.length() < 32L * 1024 * 1024) b = Files.readAllBytes(pf.toPath());
                }
            } else if (os.contains("mac")) {
                File f = File.createTempFile("qolskills-paste", ".png");
                run("osascript", "-e", "set f to open for access POSIX file \"" + f.getAbsolutePath() + "\" with write permission",
                        "-e", "write (the clipboard as «class PNGf») to f", "-e", "close access f");
                if (f.length() > 0) b = Files.readAllBytes(f.toPath());
                f.delete();
            } else if (System.getenv("WAYLAND_DISPLAY") != null && exists("wl-paste")) {
                String types = new String(run("wl-paste", "--list-types"));
                b = run("wl-paste", "--no-newline", "--type", types.contains("image/gif") ? "image/gif" : "image/png");
            } else {
                String types = new String(run("xclip", "-selection", "clipboard", "-t", "TARGETS", "-o"));
                b = run("xclip", "-selection", "clipboard", "-t", types.contains("image/gif") ? "image/gif" : "image/png", "-o");
            }
            if (b != null && b.length > 8) return b;
        } catch (Exception ignored) {}
        // texto copiado: ruta de archivo o URL de imagen
        if (text == null) return null;
        text = firstLine(text);
        try {
            File f = file(text);
            if (f != null) return Files.readAllBytes(f.toPath());
            if (text.startsWith("http://") || text.startsWith("https://")) {
                HttpClient c = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(8)).build();
                HttpResponse<byte[]> r = c.send(HttpRequest.newBuilder(URI.create(text)).timeout(Duration.ofSeconds(15)).build(), HttpResponse.BodyHandlers.ofByteArray());
                if (r.statusCode() == 200 && r.body().length < 32 * 1024 * 1024) return r.body();
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static final java.util.regex.Pattern IMG_EXT = java.util.regex.Pattern.compile("(?i).*\\.(png|gif|jpe?g|bmp|webp)$");

    private static String firstLine(String t) {
        for (String l : t.split("\\R")) if (!l.isBlank() && !l.startsWith("#")) return l.trim();   // text/uri-list: una ruta por línea
        return t.trim();
    }

    /** Archivo de imagen local al que apunta el texto (ruta o file://), o null. */
    static File file(String text) {
        if (text == null || text.isBlank()) return null;
        text = firstLine(text);
        try {
            if (text.startsWith("file://")) text = new File(URI.create(text)).getPath();
            if (text.startsWith("~/")) text = System.getProperty("user.home") + text.substring(1);
            if (text.length() > 2 && text.startsWith("\"") && text.endsWith("\"")) text = text.substring(1, text.length() - 1);   // "Copiar como ruta" de Windows
            File f = new File(text);
            return f.isFile() && f.length() < 32L * 1024 * 1024 && IMG_EXT.matcher(f.getName()).matches() ? f : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** ¿El texto copiado es una imagen (archivo local o URL que acaba en .png/.gif/.jpg...)? */
    static boolean imageRef(String text) {
        if (file(text) != null) return true;
        String t = text == null ? "" : firstLine(text);
        return (t.startsWith("http://") || t.startsWith("https://")) && !t.contains(" ") && IMG_EXT.matcher(t.replaceAll("[?#].*$", "")).matches();
    }

    static String text() { return Minecraft.getInstance().keyboardHandler.getClipboard(); }

    private static boolean exists(String cmd) {
        for (String dir : System.getenv().getOrDefault("PATH", "").split(File.pathSeparator))
            if (new File(dir, cmd).canExecute()) return true;
        return false;
    }

    private static byte[] run(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = p.getInputStream()) { in.transferTo(out); }
        p.waitFor(10, java.util.concurrent.TimeUnit.SECONDS);
        return out.toByteArray();
    }
}
