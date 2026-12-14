package com.qolskills.client;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadataNode;
import org.w3c.dom.Node;

/** GIF animado a fotogramas completos (con su forma de borrar y su duración). Máx. 300 fotogramas. */
final class Gif {
    private Gif() {}

    static CanvasClient.Img read(byte[] bytes) {
        ImageReader r = null;
        try (var in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            r = ImageIO.getImageReadersByFormatName("gif").next();
            r.setInput(in, false);
            int n = Math.min(300, r.getNumImages(true));
            if (n <= 0) return null;
            int W = (bytes[6] & 255) | ((bytes[7] & 255) << 8), H = (bytes[8] & 255) | ((bytes[9] & 255) << 8);
            BufferedImage first = r.read(0);
            if (W <= 0 || H <= 0) { W = first.getWidth(); H = first.getHeight(); }
            BufferedImage canvas = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
            List<BufferedImage> frames = new ArrayList<>();
            List<Integer> delays = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                BufferedImage fr = i == 0 ? first : r.read(i);
                IIOMetadataNode root = (IIOMetadataNode) r.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                int x = 0, y = 0, delay = 10;
                String disposal = "none";
                for (Node c = root.getFirstChild(); c != null; c = c.getNextSibling()) {
                    if (!(c instanceof IIOMetadataNode m)) continue;
                    if (m.getNodeName().equals("ImageDescriptor")) {
                        x = Integer.parseInt(m.getAttribute("imageLeftPosition"));
                        y = Integer.parseInt(m.getAttribute("imageTopPosition"));
                    } else if (m.getNodeName().equals("GraphicControlExtension")) {
                        delay = Integer.parseInt(m.getAttribute("delayTime"));
                        disposal = m.getAttribute("disposalMethod");
                    }
                }
                BufferedImage before = disposal.equals("restoreToPrevious") ? copy(canvas) : null;
                Graphics2D g = canvas.createGraphics();
                g.drawImage(fr, x, y, null);
                g.dispose();
                frames.add(copy(canvas));
                delays.add(Math.max(20, (delay <= 1 ? 10 : delay) * 10));
                if (disposal.equals("restoreToBackgroundColor")) {
                    Graphics2D c = canvas.createGraphics();
                    c.setComposite(AlphaComposite.Clear);
                    c.fillRect(x, y, fr.getWidth(), fr.getHeight());
                    c.dispose();
                } else if (before != null) canvas = before;
            }
            int[] d = new int[delays.size()];
            for (int i = 0; i < d.length; i++) d[i] = delays.get(i);
            return new CanvasClient.Img(frames.toArray(new BufferedImage[0]), d);
        } catch (Exception e) {
            return null;
        } finally {
            if (r != null) r.dispose();
        }
    }

    private static BufferedImage copy(BufferedImage b) {
        BufferedImage c = new BufferedImage(b.getWidth(), b.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = c.createGraphics();
        g.drawImage(b, 0, 0, null);
        g.dispose();
        return c;
    }
}
