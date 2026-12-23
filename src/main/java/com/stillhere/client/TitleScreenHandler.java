package com.stillhere.client;

import com.stillhere.core.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Custom Reactive Main Menu (Client-Side, Config-Toggleable via StillHereClientConfig.enableCustomTitleScreen):
 * - Original procedural faded nostalgic dusk/porch/morning backdrop (zero copyrighted third-party files).
 * - Quietly reacts to saved mood:
 *     * INITIAL: calm golden dusk + soft left_on_read piano
 *     * MID_HORROR (left during Phase 3-4): dimmer cool mist + "you left the door open."
 *     * ARCHIVED (completed Phase 5 Archive & Stop): serene crisp sunlit morning + peaceful warm chime
 */
public final class TitleScreenHandler {
    private static boolean playedMenuAudio = false;
    private static long openStartMs = System.currentTimeMillis();

    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof TitleScreen)) {
            return;
        }
        if (!StillHereClientConfig.isCustomTitleScreenEnabled()) return;
        openStartMs = System.currentTimeMillis();

        if (!playedMenuAudio) {
            playedMenuAudio = true;
            Minecraft mc = Minecraft.getInstance();
            StillHereClientConfig.TitleMood mood = StillHereClientConfig.getTitleMood();
            if (mood == StillHereClientConfig.TitleMood.INITIAL) {
                mc.getSoundManager().play(SimpleSoundInstance.forMusic(ModSounds.TRACK_01_LEFT_ON_READ.get()));
            } else if (mood == StillHereClientConfig.TitleMood.ARCHIVED) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.SFX_WARM_CHIME.get(), 1.0F, 0.55F));
            }
        }
    }

    public static void onRenderPre(ScreenEvent.Render.Pre event) {
        if (!(event.getScreen() instanceof TitleScreen screen)) return;
        if (!StillHereClientConfig.isCustomTitleScreenEnabled()) return;
        // Backdrop rendered in Render.Pre sits cleanly behind the vanilla TitleScreen widgets while keeping full button clickability
        renderBackdrop(event.getGuiGraphics(), screen.width, screen.height, StillHereClientConfig.getTitleMood());
    }

    public static void onRenderPost(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof TitleScreen screen)) return;
        if (!StillHereClientConfig.isCustomTitleScreenEnabled()) return;

        Minecraft mc = Minecraft.getInstance();
        GuiGraphics gg = event.getGuiGraphics();
        StillHereClientConfig.TitleMood mood = StillHereClientConfig.getTitleMood();

        // Subtle atmospheric mood wash at top/bottom edges + quiet localized subtitle
        int topTint = switch (mood) {
            case INITIAL -> 0x26E0B078;
            case MID_HORROR -> 0x3A161A24;
            case ARCHIVED -> 0x22FFF2CC;
        };
        gg.fillGradient(0, 0, screen.width, 46, topTint, 0x00000000);

        String subKey = switch (mood) {
            case INITIAL -> "stillhere.title.subtitle.initial";
            case MID_HORROR -> "stillhere.title.subtitle.mid_horror";
            case ARCHIVED -> "stillhere.title.subtitle.archived";
        };
        int subColor = switch (mood) {
            case INITIAL -> 0xDDF4E4C8;
            case MID_HORROR -> 0xCCC4CCD8;
            case ARCHIVED -> 0xEEFFF6DD;
        };
        Component badge = Component.translatable("stillhere.title.badge");
        Component sub = Component.translatable(subKey);
        gg.drawCenteredString(mc.font, badge, screen.width / 2, 8, 0xCCFFFFFF);
        gg.drawCenteredString(mc.font, sub, screen.width / 2, 20, subColor);
    }

    private static void renderBackdrop(GuiGraphics gg, int w, int h, StillHereClientConfig.TitleMood mood) {
        int skyTop, skyBot, hillColor, groundColor, doorGlow;
        switch (mood) {
            case MID_HORROR -> {
                skyTop = 0xFF161A24;
                skyBot = 0xFF454A56;
                hillColor = 0xFF232830;
                groundColor = 0xFF1A1E22;
                doorGlow = 0x448FA6B8;
            }
            case ARCHIVED -> {
                skyTop = 0xFF7BB4E2;
                skyBot = 0xFFF7E5BC;
                hillColor = 0xFF6B8E5B;
                groundColor = 0xFF567A48;
                doorGlow = 0x99FFF5D2;
            }
            default -> { // INITIAL golden dusk
                skyTop = 0xFF3A3548;
                skyBot = 0xFFD4A274;
                hillColor = 0xFF3E4639;
                groundColor = 0xFF2D352B;
                doorGlow = 0x88FFD99B;
            }
        }

        int horizon = (int) (h * 0.62f);
        gg.fillGradient(0, 0, w, horizon, skyTop, skyBot);
        gg.fill(0, horizon, w, h, groundColor);

        // Soft layered distant hills
        gg.fill(0, horizon - 14, (int) (w * 0.42f), horizon + 6, hillColor);
        gg.fill((int) (w * 0.56f), horizon - 18, w, horizon + 6, hillColor);

        // Lonely weathered wooden porch/doorway silhouette on the distant ridge
        int dx = (int) (w * 0.78f);
        int dy = horizon - 38;
        gg.fill(dx - 16, dy, dx + 16, horizon + 2, 0xFF261E18); // tiny cabin wall
        gg.fill(dx - 19, dy - 4, dx + 19, dy + 1, 0xFF1D1612); // unfinished roof line (open NW corner!)
        gg.fill(dx - 5, dy + 12, dx + 5, horizon + 2, doorGlow); // warm ajar doorway light

        // Gentle drifting atmospheric dust motes / mist
        double t = (System.currentTimeMillis() - openStartMs) * 0.001;
        for (int i = 0; i < 16; i++) {
            int mx = (int) (((i * 97 + t * (6 + (i % 4) * 2)) % (w + 20)) - 10);
            int my = (int) ((horizon - 45) + Math.sin(t * 0.6 + i) * 32);
            int alpha = mood == StillHereClientConfig.TitleMood.MID_HORROR ? 0x44C0C8D4 : 0x55FFF0C8;
            gg.fill(mx, my, mx + 2, my + 2, alpha);
        }
    }

    public static void resetAudioFlag() {
        playedMenuAudio = false;
    }

    private TitleScreenHandler() {
    }
}
