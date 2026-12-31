package com.stillhere.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Centralized non-overlapping viewport text layout engine (v1.4.0).
 * Replaces ad-hoc overlapping screen draws across ViewportMessageRenderer, FakeSubtitleInjector,
 * Event #87 text, guilt flashes, and Broken-Script warnings with strict safe zones,
 * Font.split wrapping (<= 75% screen width), clamped tremble jitter, deduplication,
 * priority preemption, and HUD collision avoidance (BossBar, Hotbar/Hearts, Chat, Subtitles).
 */
public final class ViewportTextLayoutManager {
    public enum Slot {
        TOP_BAND,
        UPPER_CENTER,
        CENTER_HERO,
        LOWER_CENTER,
        CORNER_GLITCH_LEFT,
        CORNER_GLITCH_RIGHT
    }

    public enum Priority {
        AMBIENT(0),
        NORMAL(1),
        HIGH(2),
        CRITICAL(3);

        public final int rank;
        Priority(int rank) { this.rank = rank; }
    }

    public record Rect(int x1, int y1, int x2, int y2) {
        public boolean intersects(Rect other) {
            return this.x1 < other.x2 && this.x2 > other.x1 && this.y1 < other.y2 && this.y2 > other.y1;
        }

        public Rect expand(int pad) {
            return new Rect(x1 - pad, y1 - pad, x2 + pad, y2 + pad);
        }
    }

    public record LayoutRequest(String id, Slot slot, Priority priority, int width, int height) {}
    public record PlacedBox(String id, Slot slot, int x, int y, int width, int height, Rect paddedBounds) {}

    private static final class ManagedMessage {
        final String key;
        final String text;
        int colorRgb;
        final Slot slot;
        Priority priority;
        int maxTicks;
        int remainingTicks;
        float tremble;
        final boolean bypassF1;
        boolean fadingOut = false;

        ManagedMessage(String text, int colorRgb, Slot slot, Priority priority, int ticks, float tremble, boolean bypassF1) {
            this.key = text.trim().toLowerCase(Locale.ROOT);
            this.text = text;
            this.colorRgb = colorRgb;
            this.slot = slot;
            this.priority = priority;
            this.maxTicks = Math.max(12, ticks);
            this.remainingTicks = this.maxTicks;
            this.tremble = tremble;
            this.bypassF1 = bypassF1;
        }
    }

    private static final List<ManagedMessage> ACTIVE = new ArrayList<>();
    private static final Deque<ManagedMessage> QUEUE = new ArrayDeque<>();
    private static final List<Rect> FRAME_OCCUPIED = new ArrayList<>();
    private static final Random RNG = new Random();
    private static final int SLOT_PAD = 4;
    private static final int MAX_QUEUE = 18;

    private ViewportTextLayoutManager() {}

    public static void clear() {
        ACTIVE.clear();
        QUEUE.clear();
        FRAME_OCCUPIED.clear();
    }

    public static void beginFrame(int guiW, int guiH) {
        FRAME_OCCUPIED.clear();
        // Reserve vanilla HUD regions so mod text NEVER overlaps BossBar, Hotbar/Hearts/Actionbar, Chat, or Subtitles
        // 1. BossBar top center strip
        FRAME_OCCUPIED.add(new Rect(Math.max(0, guiW / 2 - 96), 0, Math.min(guiW, guiW / 2 + 96), 26));
        // 2. Hotbar + Hearts + ActionBar bottom-center margin
        int hotbarTop = Math.max(guiH - 64, (int) (guiH * 0.74f));
        FRAME_OCCUPIED.add(new Rect(Math.max(0, guiW / 2 - 115), hotbarTop, Math.min(guiW, guiW / 2 + 115), guiH));
        // 3. Bottom-left chat box margin (only lower corner so upper-left corner glitch stays usable)
        int chatTop = Math.max(guiH - 88, (int) (guiH * 0.68f));
        FRAME_OCCUPIED.add(new Rect(0, chatTop, Math.min(guiW / 2 - 20, 145), guiH));
    }

    /** Reserves a screen rectangle (e.g. Fake Achievement toast, Sky Wireframe banner, or Fake Subtitles). */
    public static boolean claimRect(Rect r) {
        Rect padded = r.expand(2);
        FRAME_OCCUPIED.add(padded);
        return true;
    }

    /** Reserves a rectangle only if it does not collide with any already-claimed rect. */
    public static boolean tryClaimRect(Rect r) {
        Rect padded = r.expand(2);
        for (Rect occ : FRAME_OCCUPIED) {
            if (padded.intersects(occ)) return false;
        }
        FRAME_OCCUPIED.add(padded);
        return true;
    }

    public static void push(String text, int colorRgb, int anchorOrdinal, int durationTicks, float tremble, boolean bypassF1) {
        if (text == null || text.isBlank()) return;
        String key = text.trim().toLowerCase(Locale.ROOT);
        Priority prio = classifyPriority(text, colorRgb, tremble);
        Slot slot = mapSlot(anchorOrdinal, prio);

        // 1. Deduplication: refresh active or queued identical message instead of double-stacking!
        for (ManagedMessage m : ACTIVE) {
            if (m.key.equals(key)) {
                m.remainingTicks = Math.max(m.remainingTicks, Math.max(12, durationTicks));
                m.maxTicks = Math.max(m.maxTicks, m.remainingTicks);
                m.tremble = Math.max(m.tremble, tremble);
                if (prio.rank > m.priority.rank) m.priority = prio;
                m.fadingOut = false;
                return;
            }
        }
        for (ManagedMessage m : QUEUE) {
            if (m.key.equals(key)) {
                m.remainingTicks = Math.max(m.remainingTicks, Math.max(12, durationTicks));
                m.maxTicks = Math.max(m.maxTicks, m.remainingTicks);
                m.tremble = Math.max(m.tremble, tremble);
                return;
            }
        }

        ManagedMessage incoming = new ManagedMessage(text, colorRgb, slot, prio, durationTicks, tremble, bypassF1);

        // 2. Single-message enforcement & smooth preemption for CENTER_HERO
        if (slot == Slot.CENTER_HERO) {
            ManagedMessage currentHero = findActiveInSlot(Slot.CENTER_HERO);
            if (currentHero != null) {
                if (incoming.priority.rank >= currentHero.priority.rank) {
                    // Preempt lower/equal priority hero cleanly with a quick fade-out rather than overlapping
                    currentHero.remainingTicks = Math.min(currentHero.remainingTicks, 4);
                    currentHero.fadingOut = true;
                    ACTIVE.remove(currentHero);
                    ACTIVE.add(incoming);
                } else {
                    enqueue(incoming);
                }
                return;
            }
            ACTIVE.add(incoming);
            return;
        }

        // 3. Cap simultaneous messages per non-hero slot (max 2 stacked cleanly; rest queued!)
        int countInSlot = countActiveInSlot(slot);
        if (countInSlot >= 2) {
            if (incoming.priority == Priority.CRITICAL) {
                // Evict lowest-priority message in that slot
                ACTIVE.stream()
                        .filter(m -> m.slot == slot)
                        .min(Comparator.comparingInt(m -> m.priority.rank))
                        .ifPresent(ACTIVE::remove);
                ACTIVE.add(incoming);
            } else {
                enqueue(incoming);
            }
        } else {
            ACTIVE.add(incoming);
        }
    }

    private static void enqueue(ManagedMessage m) {
        if (QUEUE.size() >= MAX_QUEUE) {
            QUEUE.pollFirst();
        }
        if (m.priority == Priority.CRITICAL) {
            QUEUE.addFirst(m);
        } else {
            QUEUE.addLast(m);
        }
    }

    public static void tick() {
        Iterator<ManagedMessage> it = ACTIVE.iterator();
        while (it.hasNext()) {
            ManagedMessage m = it.next();
            m.remainingTicks--;
            if (m.remainingTicks <= 0) {
                it.remove();
            }
        }

        // Promote queued messages as slots open up!
        if (!QUEUE.isEmpty()) {
            Iterator<ManagedMessage> qit = QUEUE.iterator();
            while (qit.hasNext()) {
                ManagedMessage next = qit.next();
                int cap = next.slot == Slot.CENTER_HERO ? 1 : 2;
                if (countActiveInSlot(next.slot) < cap) {
                    qit.remove();
                    ACTIVE.add(next);
                }
            }
        }
    }

    public static void renderMessages(GuiGraphics gg, Font font, int w, int h, boolean hudHidden) {
        if (ACTIVE.isEmpty()) return;

        // Sort highest priority first so critical warnings always win space on cramped GUI scales
        List<ManagedMessage> ordered = new ArrayList<>(ACTIVE);
        ordered.sort((a, b) -> Integer.compare(b.priority.rank, a.priority.rank));

        int centerMaxW = Math.max(96, (int) (w * 0.72f));
        int sideMaxW = Math.max(76, (int) (w * 0.34f));

        List<LayoutRequest> requests = new ArrayList<>();
        List<ManagedMessage> visibleMsgs = new ArrayList<>();
        List<List<FormattedCharSequence>> wrappedLines = new ArrayList<>();

        for (int i = 0; i < ordered.size(); i++) {
            ManagedMessage m = ordered.get(i);
            if (hudHidden && !m.bypassF1) continue;
            int maxW = (m.slot == Slot.CORNER_GLITCH_LEFT || m.slot == Slot.CORNER_GLITCH_RIGHT) ? sideMaxW : centerMaxW;
            List<FormattedCharSequence> lines = font.split(Component.literal(m.text), maxW);
            if (lines.isEmpty()) continue;

            int boxW = 0;
            for (FormattedCharSequence line : lines) {
                boxW = Math.max(boxW, font.width(line));
            }
            int lineStep = font.lineHeight + 2;
            int boxH = lines.size() * lineStep - 2;

            requests.add(new LayoutRequest("m_" + i, m.slot, m.priority, boxW, boxH));
            visibleMsgs.add(m);
            wrappedLines.add(lines);
        }

        List<PlacedBox> placed = solveLayout(w, h, requests, FRAME_OCCUPIED);
        for (int i = 0; i < placed.size(); i++) {
            PlacedBox box = placed.get(i);
            int idx = Integer.parseInt(box.id().substring(2));
            ManagedMessage m = visibleMsgs.get(idx);
            List<FormattedCharSequence> lines = wrappedLines.get(idx);

            float life = (float) m.remainingTicks / (float) m.maxTicks;
            float fade = life < 0.15f ? life / 0.15f : (life > 0.90f ? (1.0f - life) / 0.10f : 1.0f);
            float alphaF = Mth.clamp(fade * (hudHidden ? 0.45f : 0.97f), 0.06f, 1.0f);
            int alpha = ((int) (alphaF * 255.0f)) << 24;
            int color = alpha | (m.colorRgb & 0x00FFFFFF);

            // Clamp jitter strictly inside SLOT_PAD so tremble NEVER escapes its non-overlapping bounding box!
            int jx = 0, jy = 0;
            if (m.tremble > 0.01f) {
                float clamped = Math.min(m.tremble, SLOT_PAD - 1.0f);
                jx = Math.round((RNG.nextFloat() - 0.5f) * 2.0f * clamped);
                jy = Math.round((RNG.nextFloat() - 0.5f) * 2.0f * clamped);
            }

            // Subtle dark translucent backing on high-contrast warnings so text stays legible against bright fog/snow
            if (m.priority.rank >= Priority.HIGH.rank && !hudHidden) {
                int bgAlpha = ((int) (alphaF * 96.0f)) << 24;
                gg.fill(box.x() - 3 + jx, box.y() - 2 + jy, box.x() + box.width() + 3 + jx, box.y() + box.height() + 2 + jy, bgAlpha);
            }

            int lineStep = font.lineHeight + 2;
            boolean centerAligned = m.slot == Slot.TOP_BAND || m.slot == Slot.UPPER_CENTER
                    || m.slot == Slot.CENTER_HERO || m.slot == Slot.LOWER_CENTER;
            for (int li = 0; li < lines.size(); li++) {
                FormattedCharSequence seq = lines.get(li);
                int lw = font.width(seq);
                int lx = centerAligned ? (box.x() + (box.width() - lw) / 2) : box.x();
                gg.drawString(font, seq, lx + jx, box.y() + li * lineStep + jy, color, true);
            }
        }
    }

    /**
     * Pure deterministic layout solver (tested directly across GUI Scales 1-4!).
     * Guarantees ZERO pairwise intersection among placed boxes AND ZERO intersection with reserved HUD rects.
     */
    public static List<PlacedBox> solveLayout(int w, int h, List<LayoutRequest> requests, List<Rect> reserved) {
        List<Rect> occupied = new ArrayList<>(reserved);
        List<PlacedBox> result = new ArrayList<>();

        for (LayoutRequest req : requests) {
            Slot[] fallbackOrder = fallbackSlots(req.slot());
            PlacedBox placed = null;
            for (Slot candidateSlot : fallbackOrder) {
                placed = tryPlaceInSlot(w, h, req, candidateSlot, occupied);
                if (placed != null) break;
            }
            if (placed != null) {
                occupied.add(placed.paddedBounds());
                result.add(placed);
            }
        }
        return result;
    }

    private static PlacedBox tryPlaceInSlot(int w, int h, LayoutRequest req, Slot slot, List<Rect> occupied) {
        int bw = Math.min(req.width(), Math.max(40, w - 16));
        int bh = req.height();

        int minY, maxY, baseX;
        boolean scanUp = false;

        switch (slot) {
            case TOP_BAND -> {
                baseX = (w - bw) / 2;
                minY = 30;
                maxY = Math.max(minY + bh, (int) (h * 0.24f));
            }
            case UPPER_CENTER -> {
                baseX = (w - bw) / 2;
                minY = Math.max(32, (int) (h * 0.22f));
                maxY = Math.max(minY + bh, (int) (h * 0.42f));
            }
            case CENTER_HERO -> {
                baseX = (w - bw) / 2;
                minY = Math.max(36, h / 2 - bh - 12);
                maxY = Math.min(h - 70, h / 2 + 24);
            }
            case LOWER_CENTER -> {
                baseX = (w - bw) / 2;
                minY = Math.max(h / 2 + 20, (int) (h * 0.56f));
                maxY = Math.max(minY + bh, h - 68);
                scanUp = true;
            }
            case CORNER_GLITCH_LEFT -> {
                baseX = 12;
                minY = 36;
                maxY = Math.max(minY + bh, h - 94);
            }
            case CORNER_GLITCH_RIGHT -> {
                baseX = Math.max(12, w - bw - 12);
                minY = 46; // Cleared below top-right achievement toast!
                maxY = Math.max(minY + bh, h - 126); // Cleared strictly above bottom-right subtitles!
            }
            default -> {
                baseX = (w - bw) / 2;
                minY = 36;
                maxY = h - 72;
            }
        }

        baseX = Math.max(8, Math.min(baseX, Math.max(8, w - bw - 8)));
        int step = 6;
        if (!scanUp) {
            for (int y = minY; y + bh <= maxY; y += step) {
                Rect candidate = new Rect(baseX, y, baseX + bw, y + bh).expand(SLOT_PAD);
                if (isFree(candidate, occupied, w, h)) {
                    return new PlacedBox(req.id(), slot, baseX, y, bw, bh, candidate);
                }
            }
        } else {
            for (int y = maxY - bh; y >= minY; y -= step) {
                Rect candidate = new Rect(baseX, y, baseX + bw, y + bh).expand(SLOT_PAD);
                if (isFree(candidate, occupied, w, h)) {
                    return new PlacedBox(req.id(), slot, baseX, y, bw, bh, candidate);
                }
            }
        }
        return null;
    }

    private static boolean isFree(Rect r, List<Rect> occupied, int w, int h) {
        if (r.x1() < 0 || r.y1() < 0 || r.x2() > w || r.y2() > h) return false;
        for (Rect o : occupied) {
            if (r.intersects(o)) return false;
        }
        return true;
    }

    private static Slot[] fallbackSlots(Slot primary) {
        return switch (primary) {
            case CENTER_HERO -> new Slot[]{Slot.CENTER_HERO, Slot.UPPER_CENTER, Slot.LOWER_CENTER, Slot.TOP_BAND};
            case TOP_BAND -> new Slot[]{Slot.TOP_BAND, Slot.UPPER_CENTER, Slot.CORNER_GLITCH_LEFT};
            case UPPER_CENTER -> new Slot[]{Slot.UPPER_CENTER, Slot.TOP_BAND, Slot.CORNER_GLITCH_LEFT, Slot.CORNER_GLITCH_RIGHT};
            case LOWER_CENTER -> new Slot[]{Slot.LOWER_CENTER, Slot.UPPER_CENTER, Slot.TOP_BAND};
            case CORNER_GLITCH_LEFT -> new Slot[]{Slot.CORNER_GLITCH_LEFT, Slot.CORNER_GLITCH_RIGHT, Slot.TOP_BAND};
            case CORNER_GLITCH_RIGHT -> new Slot[]{Slot.CORNER_GLITCH_RIGHT, Slot.CORNER_GLITCH_LEFT, Slot.TOP_BAND};
        };
    }

    private static Priority classifyPriority(String text, int colorRgb, float tremble) {
        String up = text.toUpperCase(Locale.ROOT);
        int r = (colorRgb >> 16) & 0xFF;
        int g = (colorRgb >> 8) & 0xFF;
        boolean crimson = r >= 220 && g <= 96;
        if ((crimson && tremble >= 2.5f) || tremble >= 4.5f
                || up.contains("FREEZE") || up.contains("DON'T RUN") || up.contains("DON'T BLINK")
                || up.contains("TURN AROUND") || up.contains("RIGHT BEHIND") || up.contains("STOP MOVING")
                || up.contains("YOU NEVER CARED") || up.contains("YOU BROKE IT")) {
            return Priority.CRITICAL;
        }
        if (tremble >= 1.5f || (text.length() <= 38 && text.equals(up) && text.chars().anyMatch(Character::isLetter))) {
            return Priority.HIGH;
        }
        return Priority.NORMAL;
    }

    private static Slot mapSlot(int anchorOrdinal, Priority prio) {
        return switch (anchorOrdinal) {
            case 1 -> Slot.CORNER_GLITCH_LEFT;
            case 2 -> Slot.TOP_BAND;
            case 3 -> Slot.LOWER_CENTER;
            case 4 -> Slot.CORNER_GLITCH_RIGHT;
            case 5 -> prio.rank >= Priority.HIGH.rank ? Slot.UPPER_CENTER : Slot.CORNER_GLITCH_LEFT;
            default -> Slot.CENTER_HERO;
        };
    }

    private static ManagedMessage findActiveInSlot(Slot slot) {
        for (ManagedMessage m : ACTIVE) {
            if (m.slot == slot) return m;
        }
        return null;
    }

    private static int countActiveInSlot(Slot slot) {
        int c = 0;
        for (ManagedMessage m : ACTIVE) {
            if (m.slot == slot) c++;
        }
        return c;
    }
}
