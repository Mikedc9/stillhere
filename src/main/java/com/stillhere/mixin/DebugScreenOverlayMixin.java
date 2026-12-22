package com.stillhere.mixin;

import com.stillhere.StillHereMod;
import com.stillhere.client.ClientHorrorState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;

/**
 * Scrambles F3 coordinates & biome during Event #87 (Whiteout) and reverses the F3 Day counter (Event #24).
 */
@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin {
    @ModifyVariable(method = "renderLines", at = @At("HEAD"), argsOnly = true)
    private List<String> stillhere$modifyDebugLines(List<String> lines, GuiGraphics guiGraphics, List<String> ignored, boolean leftSide) {
        if (!leftSide || lines == null || lines.isEmpty()) return lines;
        Minecraft mc = Minecraft.getInstance();
        boolean inWhiteout = mc.level != null && mc.level.dimension().location().getNamespace().equals(StillHereMod.MOD_ID);
        if (!inWhiteout && !ClientHorrorState.reverseDayCounter) return lines;

        List<String> out = new ArrayList<>(lines.size());
        long tick = mc.level != null ? mc.level.getGameTime() : 0L;
        for (String line : lines) {
            if (inWhiteout && (line.startsWith("XYZ:") || line.startsWith("Block:") || line.startsWith("Chunk:"))) {
                out.add("XYZ: ??? / 64.000 / ???   [UNMAPPED_CHUNK]");
            } else if (inWhiteout && line.startsWith("Biome:")) {
                out.add("Biome: stillhere:whiteout (0 players online)");
            } else if (ClientHorrorState.reverseDayCounter && line.contains("Day ")) {
                long fakeDay = Math.max(0, 999 - (tick / 200L));
                out.add("Local Difficulty: 0.00 // 0.00 (Day -" + fakeDay + ")");
            } else {
                out.add(line);
            }
        }
        return out;
    }
}
