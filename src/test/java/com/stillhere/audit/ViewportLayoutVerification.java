package com.stillhere.audit;

import com.stillhere.client.ViewportTextLayoutManager;
import com.stillhere.client.ViewportTextLayoutManager.LayoutRequest;
import com.stillhere.client.ViewportTextLayoutManager.PlacedBox;
import com.stillhere.client.ViewportTextLayoutManager.Priority;
import com.stillhere.client.ViewportTextLayoutManager.Rect;
import com.stillhere.client.ViewportTextLayoutManager.Slot;

import java.util.ArrayList;
import java.util.List;

/**
 * Verifies ViewportTextLayoutManager guarantees ZERO bounding-box overlap across GUI Scales 1-4
 * under heavy simultaneous multi-slot stress (critical warning + whispers + toasts + subtitles + hotbar + chat).
 */
public class ViewportLayoutVerification {
    public static void main(String[] args) {
        // Typical Minecraft guiWidth x guiHeight across GUI Scales 4, 3, 2, 1 (1920x1080 & 1280x720)
        int[][] viewports = {
                {320, 240}, // Small window / Scale 4
                {427, 240}, // 1280x720 @ Scale 3
                {480, 270}, // 1920x1080 @ Scale 4
                {640, 360}, // 1920x1080 @ Scale 3
                {960, 540}, // 1920x1080 @ Scale 2
                {1920, 1080} // 1920x1080 @ Scale 1
        };

        for (int[] vp : viewports) {
            int w = vp[0], h = vp[1];
            List<Rect> reserved = new ArrayList<>();
            // BossBar
            reserved.add(new Rect(Math.max(0, w / 2 - 96), 0, Math.min(w, w / 2 + 96), 26));
            // Hotbar/Hearts/Actionbar
            int hotbarTop = Math.max(h - 64, (int) (h * 0.74f));
            reserved.add(new Rect(Math.max(0, w / 2 - 115), hotbarTop, Math.min(w, w / 2 + 115), h));
            // Chat
            int chatTop = Math.max(h - 88, (int) (h * 0.68f));
            reserved.add(new Rect(0, chatTop, Math.min(w / 2 - 20, 145), h));
            // Fake Achievement Toast (top-right)
            int tw = Math.min(162, w - 16);
            reserved.add(new Rect(w - tw - 8, 8, w - 8, 44));
            // Fake Subtitles (bottom-right)
            reserved.add(new Rect(w - 150, h - 100, w - 6, h - 38));

            List<LayoutRequest> reqs = List.of(
                    new LayoutRequest("hero", Slot.CENTER_HERO, Priority.CRITICAL, Math.min(200, (int) (w * 0.68f)), 20),
                    new LayoutRequest("upper", Slot.UPPER_CENTER, Priority.HIGH, Math.min(180, (int) (w * 0.65f)), 11),
                    new LayoutRequest("lower", Slot.LOWER_CENTER, Priority.NORMAL, Math.min(180, (int) (w * 0.65f)), 11),
                    new LayoutRequest("top", Slot.TOP_BAND, Priority.NORMAL, Math.min(160, (int) (w * 0.60f)), 11),
                    new LayoutRequest("left1", Slot.CORNER_GLITCH_LEFT, Priority.AMBIENT, Math.min(100, (int) (w * 0.30f)), 11),
                    new LayoutRequest("left2", Slot.CORNER_GLITCH_LEFT, Priority.AMBIENT, Math.min(100, (int) (w * 0.30f)), 11),
                    new LayoutRequest("right1", Slot.CORNER_GLITCH_RIGHT, Priority.AMBIENT, Math.min(100, (int) (w * 0.30f)), 11)
            );

            List<PlacedBox> placed = ViewportTextLayoutManager.solveLayout(w, h, reqs, reserved);
            if (placed.isEmpty()) {
                throw new AssertionError("No boxes placed for viewport " + w + "x" + h);
            }

            // Assert ZERO pairwise intersections AND ZERO HUD intersections!
            for (int i = 0; i < placed.size(); i++) {
                Rect a = placed.get(i).paddedBounds();
                if (a.x1() < 0 || a.y1() < 0 || a.x2() > w || a.y2() > h) {
                    throw new AssertionError("Out of bounds box " + placed.get(i) + " in " + w + "x" + h);
                }
                for (Rect r : reserved) {
                    if (a.intersects(r)) {
                        throw new AssertionError("HUD collision in " + w + "x" + h + ": " + placed.get(i) + " vs " + r);
                    }
                }
                for (int j = i + 1; j < placed.size(); j++) {
                    Rect b = placed.get(j).paddedBounds();
                    if (a.intersects(b)) {
                        throw new AssertionError("Overlap in " + w + "x" + h + ": " + placed.get(i) + " vs " + placed.get(j));
                    }
                }
            }
            System.out.printf("Viewport %dx%d: placed %d/%d boxes with 0 overlaps & 0 HUD collisions!%n",
                    w, h, placed.size(), reqs.size());
        }
        System.out.println("ALL VIEWPORT LAYOUT CHECKS PASSED!");
    }
}
