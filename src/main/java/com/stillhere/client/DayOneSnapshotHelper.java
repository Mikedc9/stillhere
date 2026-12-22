package com.stillhere.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.stillhere.StillHereMod;
import com.stillhere.core.StillHereConfig;
import com.stillhere.memory.ArchiveSandbox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

import java.io.IOException;

/**
 * Captures 1 harmless desaturated screenshot early in Hour 1, composites a faint OUTLINE silhouette
 * beside the right edge, and writes it strictly inside <game_dir>/stillhere_archive/snapshot_day01.png.
 */
public final class DayOneSnapshotHelper {
    public static void captureSafely() {
        if (!StillHereConfig.isArchiveOutputEnabled()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getMainRenderTarget() == null) return;
        try (NativeImage img = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            int w = img.getWidth();
            int h = img.getHeight();
            // Desaturate gently
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int abgr = img.getPixelRGBA(x, y);
                    int a = (abgr >>> 24) & 0xFF;
                    int b = (abgr >>> 16) & 0xFF;
                    int g = (abgr >>> 8) & 0xFF;
                    int r = abgr & 0xFF;
                    int luma = (int) (r * 0.299 + g * 0.587 + b * 0.114);
                    int nr = (r + luma * 3) / 4;
                    int ng = (g + luma * 3) / 4;
                    int nb = (b + luma * 3) / 4;
                    img.setPixelRGBA(x, y, (a << 24) | (nb << 16) | (ng << 8) | nr);
                }
            }
            // Composite a faint fog-grey OUTLINE silhouette near right edge (x ~ 82% of width)
            int sx = (int) (w * 0.82f);
            int sy = (int) (h * 0.42f);
            int headW = Math.max(8, w / 55);
            int headH = (int) (headW * 1.15f);
            int bodyH = headH * 3;
            blendRect(img, sx - headW / 2, sy, headW, headH, 138, 144, 150, 0.36f);
            blendRect(img, sx - (int) (headW * 0.65f), sy + headH, (int) (headW * 1.3f), bodyH, 132, 138, 145, 0.32f);

            byte[] pngBytes = img.asByteArray();
            ArchiveSandbox.writeBytes("snapshot_day01.png", pngBytes);
        } catch (IOException | RuntimeException e) {
            StillHereMod.LOGGER.debug("Day 1 snapshot skipped: {}", e.getMessage());
        }
    }

    private static void blendRect(NativeImage img, int rx, int ry, int rw, int rh, int tr, int tg, int tb, float alpha) {
        int w = img.getWidth();
        int h = img.getHeight();
        for (int y = Math.max(0, ry); y < Math.min(h, ry + rh); y++) {
            for (int x = Math.max(0, rx); x < Math.min(w, rx + rw); x++) {
                int abgr = img.getPixelRGBA(x, y);
                int a = (abgr >>> 24) & 0xFF;
                int b = (abgr >>> 16) & 0xFF;
                int g = (abgr >>> 8) & 0xFF;
                int r = abgr & 0xFF;
                int nr = (int) (r * (1 - alpha) + tr * alpha);
                int ng = (int) (g * (1 - alpha) + tg * alpha);
                int nb = (int) (b * (1 - alpha) + tb * alpha);
                img.setPixelRGBA(x, y, (a << 24) | (nb << 16) | (ng << 8) | nr);
            }
        }
    }

    private DayOneSnapshotHelper() {
    }
}
