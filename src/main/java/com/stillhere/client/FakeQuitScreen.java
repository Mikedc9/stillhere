package com.stillhere.client;

import com.stillhere.core.StillHereNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/**
 * Event #55 / #30 Theatrical Fake Quit Screen ("Saving world... Wait. Listen.").
 * Enforces the NON-NEGOTIABLE One-Trick Quit Bypass:
 * Clicking "Quit Anyway" (or pressing Quit a second time) ALWAYS saves and exits cleanly immediately.
 */
public class FakeQuitScreen extends Screen {
    private final String headline;
    private final String subline;

    public FakeQuitScreen(String headline, String subline) {
        super(Component.literal("stillhere"));
        this.headline = headline;
        this.subline = subline;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;

        this.addRenderableWidget(Button.builder(Component.translatable("stillhere.quit.stay"), btn -> {
            if (this.minecraft != null) {
                this.minecraft.setScreen(null);
            }
        }).bounds(cx - 102, cy + 16, 204, 20).build());

        this.addRenderableWidget(Button.builder(Component.translatable("stillhere.quit.leave_now"), btn -> {
            ClientHorrorState.quitInterceptedOnce = true;
            disconnectCleanly(this.minecraft);
        }).bounds(cx - 102, cy + 44, 204, 20).build());
    }

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        gg.fill(0, 0, this.width, this.height, 0xEE0C0D11);
        super.render(gg, mouseX, mouseY, partialTick);
        gg.drawCenteredString(this.font, this.headline, this.width / 2, this.height / 2 - 34, 0xFFF2F2F6);
        gg.drawCenteredString(this.font, this.subline, this.width / 2, this.height / 2 - 14, 0xFFAAB0BC);
    }

    public static void disconnectCleanly(Minecraft mc) {
        if (mc == null) return;
        ClientHorrorState.resetOnDisconnect();
        VeilShaderController.disableSafely();
        boolean singleplayer = mc.isLocalServer();
        if (mc.level != null) {
            mc.level.disconnect();
        }
        if (singleplayer) {
            mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
        } else {
            mc.disconnect();
        }
        mc.setScreen(new TitleScreen());
    }
}
