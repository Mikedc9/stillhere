package com.stillhere.client;

import com.stillhere.core.StillHereNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Phase 5: Closure choice screen.
 * Player chooses between "Leave the Lights On" (calm haunted survival) or "Archive & Stop" (peaceful golden meadow ending).
 */
public class ClosureChoiceScreen extends Screen {
    public ClosureChoiceScreen() {
        super(Component.literal("stillhere — Morning"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;

        this.addRenderableWidget(Button.builder(Component.literal("Leave the Lights On (Keep Playing Calmly)"), btn -> {
            StillHereNetworking.sendReportToServer("CLOSURE_CHOSEN", "LEAVE_LIGHTS_ON", 1);
            if (this.minecraft != null) this.minecraft.setScreen(null);
        }).bounds(cx - 125, cy + 12, 250, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Archive & Stop (Peaceful Meadow Ending)"), btn -> {
            StillHereNetworking.sendReportToServer("CLOSURE_CHOSEN", "ARCHIVE_AND_STOP", 2);
            if (this.minecraft != null) this.minecraft.setScreen(null);
        }).bounds(cx - 125, cy + 40, 250, 20).build());
    }

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        gg.fillGradient(0, 0, this.width, this.height, 0xDD1F2636, 0xEE3C3542);
        super.render(gg, mouseX, mouseY, partialTick);
        gg.drawCenteredString(this.font, "the wrapper is finally quiet.", this.width / 2, this.height / 2 - 54, 0xFFFFEBD2);
        gg.drawCenteredString(this.font, "Nothing evil ever lived here — only a world afraid of the dark.", this.width / 2, this.height / 2 - 34, 0xFFE2D4C0);
        gg.drawCenteredString(this.font, "What would you like to do with it now?", this.width / 2, this.height / 2 - 14, 0xFFC5C0B8);
    }
}
