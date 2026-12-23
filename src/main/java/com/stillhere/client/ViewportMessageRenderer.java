package com.stillhere.client;

import com.stillhere.core.StillHereNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Renders trembling monochrome/white/red text DIRECTLY onto the viewport (NOT in chat).
 * Bleeds faintly even when F1 hides HUD, plus draws Event #23 fake achievement toast,
 * Event #72 Last Time Counter, Event #90 Sky Wireframe tear, and Stage 4 Skybox Pupil.
 */
public final class ViewportMessageRenderer {
    private static final class ActiveMessage {
        final String text;
        final int colorRgb;
        final int anchor; // 0=CENTER, 1=TOP_LEFT, 2=TOP_RIGHT, 3=BOTTOM_LEFT, 4=BOTTOM_RIGHT, 5=SCATTER
        final int maxTicks;
        int remainingTicks;
        final float tremble;
        final boolean bypassF1;
        final float scatterX;
        final float scatterY;

        ActiveMessage(String text, int colorRgb, int anchor, int ticks, float tremble, boolean bypassF1, Random rng) {
            this.text = text;
            this.colorRgb = colorRgb;
            this.anchor = anchor;
            this.maxTicks = Math.max(10, ticks);
            this.remainingTicks = this.maxTicks;
            this.tremble = tremble;
            this.bypassF1 = bypassF1;
            this.scatterX = 0.15f + rng.nextFloat() * 0.70f;
            this.scatterY = 0.15f + rng.nextFloat() * 0.65f;
        }
    }

    private static final List<ActiveMessage> MESSAGES = new ArrayList<>();
    private static final Random RNG = new Random();

    public static void push(StillHereNetworking.ViewportMessagePayload payload) {
        MESSAGES.add(new ActiveMessage(
                payload.text(),
                payload.colorRgb(),
                payload.anchorOrdinal(),
                payload.durationTicks(),
                payload.tremble(),
                payload.bypassF1(),
                RNG
        ));
    }

    public static void tick() {
        Iterator<ActiveMessage> it = MESSAGES.iterator();
        while (it.hasNext()) {
            ActiveMessage m = it.next();
            m.remainingTicks--;
            if (m.remainingTicks <= 0) {
                it.remove();
            }
        }
    }

    public static void clear() {
        MESSAGES.clear();
    }

    public static void render(GuiGraphics gg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Font font = mc.font;
        int w = gg.guiWidth();
        int h = gg.guiHeight();
        boolean hudHidden = mc.options.hideGui;

        // 0. Safe Vanilla Screen-Space Fallback Overlays when Veil is unavailable or Iris/Oculus is active
        if (VeilShaderController.isUsingFallbackOverlay()) {
            renderFallbackScreenOverlay(gg, w, h);
        }

        // 1. Event #90 Sky Wireframe tear overlay when looking upward
        if (ClientHorrorState.skyTearTicks > 0 && mc.player.getXRot() < -15.0f) {
            int scroll = (int) ((mc.level != null ? mc.level.getGameTime() : 0L) * 3 % 220);
            String banner = "MISSING // STAY // MISSING // 0 PLAYERS ONLINE // STAY // MISSING";
            gg.fill(0, 12, w, 34, 0x88000000);
            gg.drawString(font, banner, (w / 2 - 180) + (scroll - 110), 19, 0xDDEEEEEE, false);
        }

        // 2. Stage 4 / THE_HOST faint square skybox pupil when looking straight up (above Y=80 or Stage 4)
        if (ClientHorrorState.skyPupilActive && mc.player.getXRot() < -55.0f && ClientHorrorState.phase < 5) {
            int cx = w / 2;
            int cy = h / 4;
            int outer = 34;
            int pupil = 10;
            int px = (int) Mth.clamp(mc.player.getYRot() % 14 - 7, -8, 8);
            gg.fill(cx - outer, cy - outer, cx + outer, cy + outer, 0x33EAEFF5);
            gg.fill(cx - pupil + px, cy - pupil, cx + pupil + px, cy + pupil, 0x5512151C);
        }

        // 3. Event #72 Last Time Counter below crosshair
        if (!hudHidden && ClientHorrorState.lastTimeCounterTicks > 0) {
            String counter = "last logged in: a long time ago";
            int cw = font.width(counter);
            gg.drawString(font, counter, (w - cw) / 2, h / 2 + 16, 0xAABAC2CC, true);
        }

        // 4. Event #23 Fake Achievement Gaslight toast
        if (!hudHidden && ClientHorrorState.fakeAchievementTicks > 0 && ClientHorrorState.fakeAchievementTitle != null) {
            int tx = w - 170;
            int ty = 8;
            gg.fill(tx, ty, tx + 162, ty + 34, 0xDD1A1C22);
            gg.renderOutline(tx, ty, 162, 34, 0xFF6B7380);
            gg.drawString(font, ClientHorrorState.fakeAchievementTitle, tx + 8, ty + 6, 0xFFFFE49E, false);
            if (ClientHorrorState.fakeAchievementSub != null) {
                gg.drawString(font, ClientHorrorState.fakeAchievementSub, tx + 8, ty + 19, 0xFFD0D5DC, false);
            }
        }

        // 5. Direct Viewport Messages (bleed faintly even when F1 hides HUD!)
        for (ActiveMessage m : MESSAGES) {
            if (hudHidden && !m.bypassF1) continue;
            float life = (float) m.remainingTicks / (float) m.maxTicks;
            float fade = life < 0.15f ? life / 0.15f : (life > 0.9f ? (1.0f - life) / 0.1f : 1.0f);
            float alphaF = Mth.clamp(fade * (hudHidden ? 0.42f : 0.96f), 0.05f, 1.0f);
            int alpha = ((int) (alphaF * 255.0f)) << 24;
            int color = alpha | (m.colorRgb & 0x00FFFFFF);

            int tw = font.width(m.text);
            int x;
            int y;
            switch (m.anchor) {
                case 1 -> { x = 16; y = 18; }
                case 2 -> { x = w - tw - 16; y = 18; }
                case 3 -> { x = 16; y = h - 36; }
                case 4 -> { x = w - tw - 16; y = h - 36; }
                case 5 -> { x = (int) (w * m.scatterX) - tw / 2; y = (int) (h * m.scatterY); }
                default -> { x = (w - tw) / 2; y = h / 2 - 18; }
            }

            if (m.tremble > 0.01f) {
                x += (int) ((RNG.nextFloat() - 0.5f) * 2.0f * m.tremble);
                y += (int) ((RNG.nextFloat() - 0.5f) * 2.0f * m.tremble);
            }

            gg.drawString(font, m.text, x, y, color, true);
        }
    }

    private static void renderFallbackScreenOverlay(GuiGraphics gg, int w, int h) {
        float vig = VeilShaderController.getFallbackVignette();
        if (vig > 0.05f) {
            int band = Math.max(18, (int) (h * 0.16f));
            int a = ((int) (Mth.clamp(vig * 0.55f, 0.0f, 0.65f) * 255.0f)) << 24;
            gg.fillGradient(0, 0, w, band, a, 0x00000000);
            gg.fillGradient(0, h - band, w, h, 0x00000000, a);
        }
        float whiteout = VeilShaderController.getFallbackWhiteout();
        if (whiteout > 0.05f) {
            int a = ((int) (Mth.clamp(whiteout * 0.36f, 0.0f, 0.48f) * 255.0f)) << 24;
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
