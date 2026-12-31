package com.stillhere.client;

import com.stillhere.core.StillHereNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Injects convincing vanilla-styled bottom-right accessibility sound subtitles,
 * deduplicated and registered directly with ViewportTextLayoutManager so subtitles
 * NEVER overlap viewport text or vanilla hotbar/subtitles across GUI Scales 1-4.
 */
public final class FakeSubtitleInjector {
    private static final class Entry {
        final String key;
        final String text;
        final double ox, oy, oz;
        int maxTicks;
        int remaining;

        Entry(String text, double ox, double oy, double oz, int ticks) {
            this.key = text.trim().toLowerCase(Locale.ROOT);
            this.text = text;
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            this.maxTicks = Math.max(20, ticks);
            this.remaining = this.maxTicks;
        }
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();

    public static void push(StillHereNetworking.FakeSubtitlePayload payload) {
        if (payload.text() == null || payload.text().isBlank()) return;
        String key = payload.text().trim().toLowerCase(Locale.ROOT);
        for (Entry e : ENTRIES) {
            if (e.key.equals(key)) {
                e.remaining = Math.max(e.remaining, Math.max(20, payload.durationTicks()));
                e.maxTicks = Math.max(e.maxTicks, e.remaining);
                return;
            }
        }
        ENTRIES.add(new Entry(payload.text(), payload.offsetX(), payload.offsetY(), payload.offsetZ(), payload.durationTicks()));
        while (ENTRIES.size() > 4) {
            ENTRIES.remove(0);
        }
    }

    public static void tick() {
        Iterator<Entry> it = ENTRIES.iterator();
        while (it.hasNext()) {
            Entry e = it.next();
            e.remaining--;
            if (e.remaining <= 0) it.remove();
        }
    }

    public static void clear() {
        ENTRIES.clear();
    }

    public static void render(GuiGraphics gg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || ENTRIES.isEmpty()) return;

        Font font = mc.font;
        int w = gg.guiWidth();
        int h = gg.guiHeight();
        // Offset cleanly above vanilla bottom-right accessibility subtitles when vanilla subtitles are enabled!
        boolean vanillaSubtitlesOn = mc.options.showSubtitles().get();
        int baseY = vanillaSubtitlesOn ? (h - 76) : (h - 42);
        int maxSubWidth = Math.max(90, (int) (w * 0.42f));

        for (int i = 0; i < ENTRIES.size(); i++) {
            Entry e = ENTRIES.get(i);
            float fade = e.remaining < 15 ? (float) e.remaining / 15.0f : 1.0f;
            int textAlpha = ((int) (Mth.clamp(fade, 0.1f, 1.0f) * 255)) << 24;
            int bgAlpha = ((int) (Mth.clamp(fade, 0.1f, 1.0f) * 195)) << 24;

            String prefix = e.ox < -0.2 ? "< " : "  ";
            String suffix = e.ox > 0.2 ? " >" : "  ";
            String full = font.plainSubstrByWidth(prefix + e.text + suffix, maxSubWidth);
            int tw = font.width(full);
            int x = w - tw - 10;
            int y = baseY - (i * 15);
            if (y < 48) continue;

            ViewportTextLayoutManager.Rect box = new ViewportTextLayoutManager.Rect(x - 3, y - 2, x + tw + 3, y + 10);
            ViewportTextLayoutManager.claimRect(box);
            gg.fill(x - 3, y - 2, x + tw + 3, y + 10, bgAlpha);
            gg.drawString(font, full, x, y, textAlpha | 0xFFFFFF, false);
        }
    }

    private FakeSubtitleInjector() {
    }
}
