package com.stillhere.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Event #79 Fake Respawn Screen ("You Died? Score: 0 (You Didn't Leave)").
 * Non-lethal psychological screen — clicking "Wake Up" immediately returns to the live world.
 */
public class FakeRespawnScreen extends Screen {
    public FakeRespawnScreen() {
        super(Component.literal("You Died?"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;

        this.addRenderableWidget(Button.builder(Component.literal("Wake Up"), btn -> {
            if (this.minecraft != null) this.minecraft.setScreen(null);
        }).bounds(cx - 100, cy + 14, 200, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Title Screen (Save & Exit)"), btn -> {
            ClientHorrorState.quitInterceptedOnce = true;
            FakeQuitScreen.disconnectCleanly(this.minecraft);
        }).bounds(cx - 100, cy + 40, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        gg.fillGradient(0, 0, this.width, this.height, 0x88501010, 0xCC280606);
        super.render(gg, mouseX, mouseY, partialTick);
        gg.drawCenteredString(this.font, "You Died?", this.width / 2, this.height / 2 - 42, 0xFFFFFFFF);
        gg.drawCenteredString(this.font, "Score: 0 (You Didn't Leave)", this.width / 2, this.height / 2 - 18, 0xFFE8D8A0);
    }
}
