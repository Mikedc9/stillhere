package com.stillhere.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.Arrays;
import java.util.List;

/**
 * Clean diegetic parchment-notebook screen for the Field Journal / Archive Log Item.
 */
public class FieldJournalScreen extends Screen {
    private final List<String> pages;
    private int pageIndex = 0;

    public FieldJournalScreen(String encodedPages) {
        super(Component.literal("Field Journal"));
        if (encodedPages == null || encodedPages.isBlank()) {
            this.pages = List.of("FIELD JOURNAL\n\nThe pages are still dry and empty.");
        } else {
            this.pages = Arrays.asList(encodedPages.split("\u001E"));
        }
    }

    @Override
    protected void init() {
        int panelW = 240;
        int panelH = 200;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        addRenderableWidget(Button.builder(Component.literal("< Prev"), b -> {
            if (pageIndex > 0) pageIndex--;
        }).bounds(left + 12, top + panelH - 28, 60, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose())
                .bounds(left + panelW / 2 - 30, top + panelH - 28, 60, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Next >"), b -> {
            if (pageIndex < pages.size() - 1) pageIndex++;
        }).bounds(left + panelW - 72, top + panelH - 28, 60, 20).build());
    }

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gg, mouseX, mouseY, partialTick);

        int panelW = 240;
        int panelH = 200;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        // Weathered paper card backdrop
        gg.fill(left - 3, top - 3, left + panelW + 3, top + panelH + 3, 0xFF2B2520);
        gg.fill(left, top, left + panelW, top + panelH, 0xFFE9E0CC);
        gg.renderOutline(left, top, panelW, panelH, 0xFF6B5D4D);

        String text = pages.get(Math.max(0, Math.min(pageIndex, pages.size() - 1)));
        String[] paragraphs = text.split("\n");
        int y = top + 14;
        boolean firstLine = true;
        for (String para : paragraphs) {
            if (para.isEmpty()) {
                y += 6;
                continue;
            }
            int color = firstLine ? 0xFF2B211A : 0xFF3E342B;
            List<FormattedCharSequence> wrapped = this.font.split(Component.literal(para), panelW - 24);
            for (FormattedCharSequence line : wrapped) {
                if (y > top + panelH - 42) break;
                gg.drawString(this.font, line, left + 12, y, color, false);
                y += 10;
            }
            firstLine = false;
        }

        String footer = "Page " + (pageIndex + 1) + " / " + pages.size();
        gg.drawCenteredString(this.font, footer, left + panelW / 2, top + panelH - 40, 0xFF746656);

        super.render(gg, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
