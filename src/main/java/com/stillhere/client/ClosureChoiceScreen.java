package com.stillhere.client;

import com.stillhere.core.StillHereNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Phase 5: Closure choice screen.
 * Player chooses between:
 *  1. "Leave the Lights On" — calm golden-hour survival with Corruption frozen & zero aggressive Snaps.
 *  2. "Archive & Stop" — peaceful read-only Museum Mode + archived Title Screen state.
 */
public class ClosureChoiceScreen extends Screen {
    public ClosureChoiceScreen() {
        super(Component.translatable("stillhere.closure.title"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;

        this.addRenderableWidget(Button.builder(Component.translatable("stillhere.closure.choice.lights_on"), btn -> {
            StillHereNetworking.sendReportToServer("CLOSURE_CHOSEN", "LEAVE_LIGHTS_ON", 1);
            if (this.minecraft != null) this.minecraft.setScreen(null);
        }).bounds(cx - 135, cy + 12, 270, 20).build());

        this.addRenderableWidget(Button.builder(Component.translatable("stillhere.closure.choice.archive_stop"), btn -> {
            StillHereClientConfig.setTitleMood(StillHereClientConfig.TitleMood.ARCHIVED);
            StillHereNetworking.sendReportToServer("CLOSURE_CHOSEN", "ARCHIVE_AND_STOP", 2);
            if (this.minecraft != null) this.minecraft.setScreen(null);
        }).bounds(cx - 135, cy + 40, 270, 20).build());
    }

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        gg.fillGradient(0, 0, this.width, this.height, 0xDD1F2636, 0xEE4A4048);
        super.render(gg, mouseX, mouseY, partialTick);
        gg.drawCenteredString(this.font, Component.translatable("stillhere.closure.prompt.1"), this.width / 2, this.height / 2 - 54, 0xFFFFEBD2);
        gg.drawCenteredString(this.font, Component.translatable("stillhere.closure.prompt.2"), this.width / 2, this.height / 2 - 34, 0xFFE2D4C0);
        gg.drawCenteredString(this.font, Component.translatable("stillhere.closure.prompt.3"), this.width / 2, this.height / 2 - 14, 0xFFC5C0B8);
    }
}
