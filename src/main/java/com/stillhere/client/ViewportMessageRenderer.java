package com.stillhere.client;

import com.stillhere.core.StillHereNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

import java.util.Random;

/**
 * Renders screen-space horror overlays, Event #23 fake achievement toast, Event #72 Last Time Counter,
 * Event #90 Sky Wireframe tear, Stage 4 Skybox Pupil, and delegates ALL direct viewport text
 * to ViewportTextLayoutManager so messages NEVER overlap each other or vanilla HUD elements.
 */
public final class ViewportMessageRenderer {
    private static final Random RNG = new Random();

    public static void push(StillHereNetworking.ViewportMessagePayload payload) {
        ViewportTextLayoutManager.push(
                payload.text(),
                payload.colorRgb(),
                payload.anchorOrdinal(),
                payload.durationTicks(),
                payload.tremble(),
                payload.bypassF1()
        );
    }

    public static void tick() {
        ViewportTextLayoutManager.tick();
    }

    public static void clear() {
        ViewportTextLayoutManager.clear();
    }

    public static void render(GuiGraphics gg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Font font = mc.font;
        int w = gg.guiWidth();
        int h = gg.guiHeight();
        boolean hudHidden = mc.options.hideGui;

        // Initialize non-overlapping frame slot layout & reserve vanilla HUD zones
        ViewportTextLayoutManager.beginFrame(w, h);

        // 0. Safe Vanilla Screen-Space Fallback Overlays when Veil is unavailable or Iris/Oculus is active
        if (VeilShaderController.isUsingFallbackOverlay()) {
            renderFallbackScreenOverlay(gg, w, h);
        }

        // 1. Event #90 Sky Wireframe tear overlay when looking upward
        if (ClientHorrorState.skyTearTicks > 0 && mc.player.getXRot() < -15.0f) {
            int scroll = (int) ((mc.level != null ? mc.level.getGameTime() : 0L) * 3 % 220);
            String banner = "MISSING // STAY // MISSING // 0 PLAYERS ONLINE // STAY // MISSING";
            gg.fill(0, 8, w, 28, 0x88000000);
            gg.drawString(font, banner, (w / 2 - 180) + (scroll - 110), 14, 0xDDEEEEEE, false);
            ViewportTextLayoutManager.claimRect(new ViewportTextLayoutManager.Rect(0, 8, w, 30));
        }

        // 2. Stage 4 / THE_HOST faint square skybox pupil when looking straight up
        if (ClientHorrorState.skyPupilActive && mc.player.getXRot() < -55.0f && ClientHorrorState.phase < 5) {
            int cx = w / 2;
            int cy = h / 4;
            int outer = 34;
            int pupil = 10;
            int px = (int) Mth.clamp(mc.player.getYRot() % 14 - 7, -8, 8);
            gg.fill(cx - outer, cy - outer, cx + outer, cy + outer, 0x33EAEFF5);
            gg.fill(cx - pupil + px, cy - pupil, cx + pupil + px, cy + pupil, 0x5512151C);
        }

        // 3. Event #72 Last Time Counter neatly positioned below crosshair & reserved in layout manager
        if (!hudHidden && ClientHorrorState.lastTimeCounterTicks > 0) {
            String counter = "last logged in: a long time ago";
            int cw = font.width(counter);
            int cx = (w - cw) / 2;
            int cy = h / 2 + 14;
            ViewportTextLayoutManager.Rect r = new ViewportTextLayoutManager.Rect(cx, cy, cx + cw, cy + font.lineHeight);
            if (ViewportTextLayoutManager.tryClaimRect(r)) {
                gg.drawString(font, counter, cx, cy, 0xAABAC2CC, true);
            }
        }

        // 4. Event #23 Fake Achievement Gaslight toast (top-right, claimed before viewport messages)
        if (!hudHidden && ClientHorrorState.fakeAchievementTicks > 0 && ClientHorrorState.fakeAchievementTitle != null) {
            int tw = Math.min(162, w - 16);
            int tx = w - tw - 8;
            int ty = 8;
            gg.fill(tx, ty, tx + tw, ty + 34, 0xDD1A1C22);
            gg.renderOutline(tx, ty, tw, 34, 0xFF6B7380);
            gg.drawString(font, font.plainSubstrByWidth(ClientHorrorState.fakeAchievementTitle, tw - 14), tx + 7, ty + 6, 0xFFFFE49E, false);
            if (ClientHorrorState.fakeAchievementSub != null) {
                gg.drawString(font, font.plainSubstrByWidth(ClientHorrorState.fakeAchievementSub, tw - 14), tx + 7, ty + 19, 0xFFD0D5DC, false);
            }
            ViewportTextLayoutManager.claimRect(new ViewportTextLayoutManager.Rect(tx, ty, tx + tw, ty + 36));
        }

        // 5. Render Fake Subtitles FIRST and claim their exact bottom-right bounding boxes so viewport text never touches them
        FakeSubtitleInjector.render(gg);

        // 6. Render ALL queued & active direct viewport messages through strict non-overlapping slot manager
        ViewportTextLayoutManager.renderMessages(gg, font, w, h, hudHidden);
    }

    private static void renderFallbackScreenOverlay(GuiGraphics gg, int w, int h) {
        float vig = VeilShaderController.getFallbackVignette();
        if (vig > 0.05f) {
            int band = Math.max(16, (int) (h * 0.14f));
            int a = ((int) (Mth.clamp(vig * 0.42f, 0.0f, 0.48f) * 255.0f)) << 24;
            gg.fillGradient(0, 0, w, band, a, 0x00000000);
            gg.fillGradient(0, h - band, w, h, 0x00000000, a);
        }
        float whiteout = VeilShaderController.getFallbackWhiteout();
        if (whiteout > 0.05f) {
            // v1.4.0: >= 50% reduced fallback whiteout haze matching halved Veil shader fog
            int a = ((int) (Mth.clamp(whiteout * 0.24f, 0.0f, 0.26f) * 255.0f)) << 24;
            gg.fill(0, 0, w, h, a | 0xF2F4F2);
        }
        float warmth = VeilShaderController.getFallbackWarmth();
        if (warmth > 0.05f) {
            int a = ((int) (Mth.clamp(warmth * 0.16f, 0.0f, 0.22f) * 255.0f)) << 24;
            gg.fill(0, 0, w, h, a | 0xFFE2B0);
        }
        float glitch = VeilShaderController.getFallbackGlitch();
        if (glitch > 0.08f) {
            int bands = Math.min(8, 2 + (int) (glitch * 6));
            for (int i = 0; i < bands; i++) {
                int y = RNG.nextInt(Math.max(1, h - 6));
                int bh = 2 + RNG.nextInt(6);
                gg.fill(0, y, w, y + bh, (i % 2 == 0) ? 0x55FF33FF : 0x66000000);
            }
        }
        float strobe = VeilShaderController.getFallbackStrobe();
        if (strobe > 0.1f) {
            boolean guard = com.stillhere.core.StillHereConfig.isFlashGuard();
            int a = ((int) (Mth.clamp(strobe * (guard ? 0.55f : 0.42f), 0.0f, 0.68f) * 255.0f)) << 24;
            gg.fill(0, 0, w, h, a | (guard ? 0x08080C : 0xEAEAEA));
        }
    }

    private ViewportMessageRenderer() {
    }
}
