package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.DFcraft;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Video and audio resources shipped with DFcraft; no external media tools are needed. */
final class BundledVideos {
    static final int FRAME_WIDTH = 640;
    static final int FRAME_HEIGHT = 360;
    private static final ThreadLocal<int[]> ROW_BUFFER = ThreadLocal.withInitial(() -> new int[FRAME_WIDTH]);

    record Clip(String id, int frameCount, int fps, long durationMs) { }

    private static final String RESOURCE_PREFIX = "/assets/dfcraft/videos/";
    private static final List<Clip> CLIPS = List.of(
        new Clip("tiktok_video_7564137395197627659", 434, 15, 28_960L),
        new Clip("tiktok_video_7556591345406627105", 302, 15, 20_130L)
    );

    private BundledVideos() { }

    static List<Clip> all() {
        return CLIPS;
    }

    static ZipInputStream openFrames(Clip clip) throws IOException {
        String resourcePath = RESOURCE_PREFIX + clip.id() + ".zip";
        InputStream input = BundledVideos.class.getResourceAsStream(resourcePath);
        if (input == null) {
            ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "videos/" + clip.id() + ".zip");
            var res = Minecraft.getInstance().getResourceManager().getResource(loc);
            if (res.isPresent()) input = res.get().open();
        }
        if (input == null) throw new IOException("Missing bundled video resource: " + resourcePath);
        return new ZipInputStream(input);
    }

    /** Reads and converts one JPEG frame from the resource archive into a reusable RGBA buffer. */
    static boolean readNextFrame(ZipInputStream archive, byte[] rgba) throws IOException {
        if (rgba.length != FRAME_WIDTH * FRAME_HEIGHT * 4)
            throw new IllegalArgumentException("Unexpected video frame buffer size");
        ZipEntry entry;
        while ((entry = archive.getNextEntry()) != null) {
            try {
                if (entry.isDirectory() || !entry.getName().endsWith(".jpg")) continue;
                byte[] encoded = archive.readAllBytes();
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(encoded));
                if (image == null)
                    throw new IOException("Invalid frame in bundled video: " + entry.getName());
                if (image.getWidth() != FRAME_WIDTH || image.getHeight() != FRAME_HEIGHT) {
                    BufferedImage scaled = new BufferedImage(FRAME_WIDTH, FRAME_HEIGHT, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = scaled.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.drawImage(image, 0, 0, FRAME_WIDTH, FRAME_HEIGHT, null);
                    g.dispose();
                    image = scaled;
                }

                int[] row = ROW_BUFFER.get();
                int offset = 0;
                for (int y = 0; y < FRAME_HEIGHT; y++) {
                    image.getRGB(0, y, FRAME_WIDTH, 1, row, 0, FRAME_WIDTH);
                    for (int pixel : row) {
                        rgba[offset++] = (byte) (pixel >> 16);
                        rgba[offset++] = (byte) (pixel >> 8);
                        rgba[offset++] = (byte) pixel;
                        rgba[offset++] = (byte) (pixel >> 24);
                    }
                }
                return true;
            } finally {
                archive.closeEntry();
            }
        }
        return false;
    }

    static ResourceLocation audioEvent(Clip clip) {
        return ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "video_" + clip.id());
    }

    static ResourceLocation audioResource(Clip clip) {
        return ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "sounds/video/" + clip.id() + ".ogg");
    }
}
