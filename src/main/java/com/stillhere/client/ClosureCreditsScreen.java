package com.stillhere.client;

import com.stillhere.core.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;

/**
 * Playable Phase 5 Closure Credits & Quiet Reflection Screen:
 * Plays clean un-detuned `turn_off_the_lights` piano, fades gently through 6 minimalist stanzas
 * with zero cheap jumpscares, then transitions smoothly into ClosureChoiceScreen.
 */
public class ClosureCreditsScreen extends Screen {
    private static final String[] STANZA_KEYS = {
            "stillhere.closure.credits.1",
            "stillhere.closure.credits.2",
            "stillhere.closure.credits.3",
            "stillhere.closure.credits.4",
            "stillhere.closure.credits.5",
            "stillhere.closure.credits.6"
    };

    private long startMs;

    public ClosureCreditsScreen() {
        super(Component.translatable("stillhere.closure.title"));
    }

    @Override
    protected void init() {
        this.startMs = System.currentTimeMillis();
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().stop(null, SoundSource.MUSIC);
        mc.getSoundManager().play(SimpleSoundInstance.forMusic(ModSounds.TRACK_12_TURN_OFF_THE_LIGHTS.get()));

        this.addRenderableWidget(Button.builder(Component.translatable("stillhere.closure.credits.continue"), btn -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(new ClosureChoiceScreen());
            }
        }).bounds(this.width / 2 - 70, this.height - 34, 140, 20).build());
    }

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        double elapsedSec = (System.currentTimeMillis() - startMs) * 0.001;
        // Warm dawn sky transition
        gg.fillGradient(0, 0, this.width, this.height, 0xF0242E42, 0xF56E5C54);

        // Gentle morning light horizon glow
        int hGlow = (int) (this.height * 0.72f);
        gg.fillGradient(0, hGlow, this.width, this.height, 0x00F5DEC0, 0x44FFEAC8);

        int y = Math.max(36, this.height / 2 - 78);
        gg.drawCenteredString(this.font, Component.translatable("stillhere.closure.credits.header"), this.width / 2, y - 22, 0xFFFFF0D4);

        for (int i = 0; i < STANZA_KEYS.length; i++) {
            double appearAt = i * 2.2;
            if (elapsedSec < appearAt) continue;
            float fade = (float) Math.min(1.0, (elapsedSec - appearAt) / 1.4);
            int alpha = Math.max(8, (int) (fade * 245)) << 24;
            int color = alpha | (i == STANZA_KEYS.length - 1 ? 0xFFF3D4 : 0xE2D8C8);
            gg.drawCenteredString(this.font, Component.translatable(STANZA_KEYS[i]), this.width / 2, y + i * 20, color);
        }

        // Auto-advance smoothly after full reading (~17s)
        if (elapsedSec > 17.5 && this.minecraft != null) {
            this.minecraft.setScreen(new ClosureChoiceScreen());
            return;
        }

        super.render(gg, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false; // Let player click Continue -> choose ending cleanly
    }
}
