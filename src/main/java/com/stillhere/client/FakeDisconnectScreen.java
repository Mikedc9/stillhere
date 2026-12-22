package com.stillhere.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Event #59 Theatrical Fake Disconnect Crash screen.
 * Always includes a clean real-exit button alongside "Return to Room".
 */
public class FakeDisconnectScreen extends Screen {
    private final String reason;

    public FakeDisconnectScreen(String reason) {
        super(Component.literal("Connection Lost"));
        this.reason = reason;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;

        this.addRenderableWidget(Button.builder(Component.literal("Back to World"), btn -> {
            if (this.minecraft != null) this.minecraft.setScreen(null);
        }).bounds(cx - 100, cy + 16, 200, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Disconnect Cleanly"), btn -> {
            ClientHorrorState.quitInterceptedOnce = true;
            FakeQuitScreen.disconnectCleanly(this.minecraft);
        }).bounds(cx - 100, cy + 42, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        gg.fill(0, 0, this.width, this.height, 0xFF141216);
        super.render(gg, mouseX, mouseY, partialTick);
        gg.drawCenteredString(this.font, "Connection Lost", this.width / 2, this.height / 2 - 36, 0xFFAAAAAA);
        gg.drawCenteredString(this.font, this.reason, this.width / 2, this.height / 2 - 14, 0xFFFFFFFF);
    }
}
