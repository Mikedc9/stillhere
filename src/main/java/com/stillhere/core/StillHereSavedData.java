package com.stillhere.core;

import com.stillhere.memory.MemoryBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * World-persisted 5-meter tension/decay state, phase tracker, event history, ARG state,
 * Field Journal discoveries, mid-teleport persistence, empathy/scars, monolith region caps, and MemoryBuffer.
 */
public class StillHereSavedData extends SavedData {
    private static final String DATA_NAME = "stillhere_state";

    public enum ClingBand {
        POLITE(0, 29),
        ANXIOUS(30, 64),
        DESPERATE(65, 89),
        CLINGING_PANIC(90, 100);

        public final int min;
        public final int max;

        ClingBand(int min, int max) {
            this.min = min;
            this.max = max;
        }

        public static ClingBand fromValue(double cling) {
            if (cling >= 90.0) return CLINGING_PANIC;
            if (cling >= 65.0) return DESPERATE;
            if (cling >= 30.0) return ANXIOUS;
            return POLITE;
        }
    }

    public enum ClosureMode {
        NONE,
        LEAVE_LIGHTS_ON,
        ARCHIVE_AND_STOP
    }

    // 5-Meter Engine (Inverted curve: Terror starts HIGH on Day 1!)
    private double terror = 64.0;
    private double ache = 8.0;
    private double guilt = 0.0;
    private double cling = 10.0;
    private double corruption = 4.0;

    // Story Phase (0..5)
    private int phase = 0;
    private ClosureMode closureMode = ClosureMode.NONE;
    private long activePlayTicks = 0;
    private long mercyWindowTicks = 20 * 45;
    private long lastEventTick = 0;
    private int whiteoutCount = 0;
    private boolean dayOneSnapshotTaken = false;
    private boolean archiveDropped = false;
    private boolean fieldJournalGiven = false;
    private boolean event53Fired = false;
    private boolean event54Fired = false;
    private boolean event87Fired = false;
    private boolean event100Fired = false;

    // Player stats tracked for guilt, empathy & ARG
    private int ignoredKnocks = 0;
    private int brokenStructures = 0;
    private int pauseCount = 0;
    private int quitAttempts = 0;
    private int argSignsRead = 0;
    private int argBooksRead = 0;
    private int empathyCount = 0;
    private boolean houseLoopExtinguished = false;
    private boolean corruptionPausedByWitness = false;
    private long corruptionPausedUntilTick = 0L;

    // Clean Mid-Teleport Persistence (all 13 dimensions!)
    private boolean hasWhiteoutReturn = false;
    private String activeTeleportKind = "";
    private String whiteoutReturnDim = "minecraft:overworld";
    private double whiteoutReturnX, whiteoutReturnY, whiteoutReturnZ;
    private float whiteoutReturnYaw, whiteoutReturnPitch;

    // Conditional Lethality & Post-Death Mercy state
    private long postDeathMercyUntilTick = 0L;
    private int lethalOverrideMode = 0; // 0=normal, 1=force, -1=off
    private int entityAttackCount = 0;
    private boolean event101Fired = false;
    private boolean event102Fired = false;
    private boolean event103Fired = false;

    // Event tracking
    private final Set<Integer> triggeredEvents = new HashSet<>();
    private final Map<Integer, Long> eventCooldowns = new HashMap<>();

    // v1.2.0 Field Journal discoveries & Event #88 monolith region cap
    private final Set<String> discoveredStructures = new LinkedHashSet<>();
    private final Set<String> visitedRealms = new LinkedHashSet<>();
    private final List<String> journalNotes = new ArrayList<>();
    private final List<BlockPos> monolithPositions = new ArrayList<>();

    // Per-UUID player profiles for full LAN & dedicated multiplayer safety
    private final Map<java.util.UUID, PlayerHorrorProfile> playerProfiles = new HashMap<>();

    // Memory Buffer (legacy fallback)
    private MemoryBuffer memoryBuffer = new MemoryBuffer();

    public PlayerHorrorProfile getProfile(java.util.UUID playerId) {
        return playerProfiles.computeIfAbsent(playerId, id -> {
            PlayerHorrorProfile prof = new PlayerHorrorProfile(id);
            setDirty();
            return prof;
        });
    }

    public PlayerHorrorProfile getProfile(net.minecraft.server.level.ServerPlayer player) {
        return getProfile(player.getUUID());
    }

    public java.util.Collection<PlayerHorrorProfile> getAllProfiles() {
        return playerProfiles.values();
    }

    public boolean isAnyPlayerBedOrAnchorNear(BlockPos pos, double radius) {
        for (PlayerHorrorProfile p : playerProfiles.values()) {
            BlockPos a = p.getMemoryBuffer().getAnchorBasePos();
            if (a != null && a.closerThan(pos, radius)) return true;
            BlockPos b = p.getMemoryBuffer().getBedPos();
            if (b != null && b.closerThan(pos, radius)) return true;
            BlockPos c = p.getMemoryBuffer().getFavoriteChestPos();
            if (c != null && c.closerThan(pos, radius)) return true;
        }
        BlockPos legacy = memoryBuffer.getAnchorBasePos();
        return legacy != null && legacy.closerThan(pos, radius);
    }

    public static StillHereSavedData get(MinecraftServer server) {
        ServerLevel overworld = server.getLevel(Level.OVERWORLD);
        if (overworld == null) {
            return new StillHereSavedData();
        }
        return overworld.getDataStorage().computeIfAbsent(
                new Factory<>(StillHereSavedData::new, StillHereSavedData::load),
                DATA_NAME
        );
    }

    public static StillHereSavedData get(ServerLevel level) {
        return get(level.getServer());
    }

    public int getCorruptionStage() {
        if (corruption >= 85.0) return 4;
        if (corruption >= 61.0) return 3;
        if (corruption >= 36.0) return 2;
        if (corruption >= 16.0) return 1;
        return 0;
    }

    public ClingBand getClingBand() {
        return ClingBand.fromValue(cling);
    }

    public void setCorruptionStage(int stage) {
        int clamped = Mth.clamp(stage, 0, 4);
        this.corruption = switch (clamped) {
            case 0 -> 5.0;
            case 1 -> 22.0;
            case 2 -> 45.0;
            case 3 -> 70.0;
            case 4 -> 92.0;
            default -> 5.0;
        };
        setDirty();
    }

    public boolean isCorruptionPaused(long currentTick) {
        return corruptionPausedByWitness || currentTick < corruptionPausedUntilTick || phase >= 5;
    }

    public void pauseCorruptionFor(long currentTick, long durationTicks) {
        this.corruptionPausedUntilTick = Math.max(this.corruptionPausedUntilTick, currentTick + durationTicks);
        setDirty();
    }

    public long getCorruptionPausedUntilTick() { return corruptionPausedUntilTick; }

    public double getTerror() { return terror; }
    public double getAche() { return ache; }
    public double getGuilt() { return guilt; }
    public double getCling() { return cling; }
    public double getCorruption() { return corruption; }

    public void setTerror(double v) { this.terror = Mth.clamp(v, 0.0, 100.0); setDirty(); }
    public void setAche(double v) { this.ache = Mth.clamp(v, 0.0, 100.0); setDirty(); }
    public void setGuilt(double v) { this.guilt = Mth.clamp(v, 0.0, 100.0); setDirty(); }
    public void setCling(double v) { this.cling = Mth.clamp(v, 0.0, 100.0); setDirty(); }
    public void setCorruption(double v) {
        if (corruptionPausedByWitness && v > this.corruption) return;
        this.corruption = Mth.clamp(v, 0.0, 100.0);
        setDirty();
    }

    public void addTerror(double delta) { setTerror(this.terror + delta); }
    public void addAche(double delta) { setAche(this.ache + delta); }
    public void addGuilt(double delta, String reason) {
        setGuilt(this.guilt + delta);
        if (reason != null && !reason.isBlank()) {
            memoryBuffer.recordGuiltAction(reason);
        }
        if (delta > 0 && !corruptionPausedByWitness && phase < 5) {
            setCorruption(this.corruption + delta * 0.22);
        }
    }
    public void addCling(double delta) { setCling(this.cling + delta); }
    public void addCorruption(double delta) { setCorruption(this.corruption + delta); }

    public int getPhase() { return phase; }
    public void setPhase(int phase) {
        this.phase = Mth.clamp(phase, 0, 5);
        if (this.phase == 5) {
            this.terror = 0.0;
            this.corruption = 0.0;
            this.corruptionPausedByWitness = true;
        }
        setDirty();
    }

    public ClosureMode getClosureMode() { return closureMode; }
    public void setClosureMode(ClosureMode mode) {
        this.closureMode = mode != null ? mode : ClosureMode.NONE;
        if (this.closureMode != ClosureMode.NONE) {
            this.phase = 5;
            this.terror = 0.0;
            this.corruption = 0.0;
            this.corruptionPausedByWitness = true;
        }
        setDirty();
    }

    public long getActivePlayTicks() { return activePlayTicks; }
    public void incrementActivePlayTicks(long delta) { this.activePlayTicks += delta; setDirty(); }

    public long getMercyWindowTicks() { return mercyWindowTicks; }
    public void setMercyWindowTicks(long ticks) { this.mercyWindowTicks = Math.max(0, ticks); setDirty(); }
    public void tickMercyWindow() { if (this.mercyWindowTicks > 0) this.mercyWindowTicks--; }

    public long getLastEventTick() { return lastEventTick; }
    public void setLastEventTick(long tick) { this.lastEventTick = tick; setDirty(); }

    public int getWhiteoutCount() { return whiteoutCount; }
    public void incrementWhiteoutCount() { this.whiteoutCount++; this.event87Fired = true; setDirty(); }

    public boolean isDayOneSnapshotTaken() { return dayOneSnapshotTaken; }
    public void setDayOneSnapshotTaken(boolean taken) { this.dayOneSnapshotTaken = taken; setDirty(); }

    public boolean isArchiveDropped() { return archiveDropped; }
    public void setArchiveDropped(boolean dropped) { this.archiveDropped = dropped; setDirty(); }

    public boolean isFieldJournalGiven() { return fieldJournalGiven; }
    public void setFieldJournalGiven(boolean given) { this.fieldJournalGiven = given; setDirty(); }

    public boolean isEvent53Fired() { return event53Fired; }
    public void setEvent53Fired(boolean v) { this.event53Fired = v; setDirty(); }

    public boolean isEvent54Fired() { return event54Fired; }
    public void setEvent54Fired(boolean v) { this.event54Fired = v; setDirty(); }

    public boolean isEvent87Fired() { return event87Fired; }
    public void setEvent87Fired(boolean v) { this.event87Fired = v; setDirty(); }

    public boolean isEvent100Fired() { return event100Fired; }
    public void setEvent100Fired(boolean v) { this.event100Fired = v; setDirty(); }

    public int getIgnoredKnocks() { return ignoredKnocks; }
    public void incrementIgnoredKnocks() { this.ignoredKnocks++; setDirty(); }

    public int getBrokenStructures() { return brokenStructures; }
    public void incrementBrokenStructures() { this.brokenStructures++; setDirty(); }

    public int getPauseCount() { return pauseCount; }
    public void incrementPauseCount() { this.pauseCount++; setDirty(); }

    public int getQuitAttempts() { return quitAttempts; }
    public void incrementQuitAttempts() { this.quitAttempts++; setDirty(); }

    public int getArgSignsRead() { return argSignsRead; }
    public void incrementArgSignsRead() { this.argSignsRead++; setDirty(); }

    public int getArgBooksRead() { return argBooksRead; }
    public void incrementArgBooksRead() { this.argBooksRead++; setDirty(); }

    public int getEmpathyCount() { return empathyCount; }
    public void incrementEmpathyCount() { this.empathyCount++; setDirty(); }

    public boolean isHouseLoopExtinguished() { return houseLoopExtinguished; }
    public void setHouseLoopExtinguished(boolean v) { this.houseLoopExtinguished = v; setDirty(); }

    public boolean isCorruptionPausedByWitness() { return corruptionPausedByWitness; }
    public void setCorruptionPausedByWitness(boolean v) { this.corruptionPausedByWitness = v; setDirty(); }

    public void setWhiteoutReturn(String dimId, double x, double y, double z, float yaw, float pitch) {
        this.hasWhiteoutReturn = true;
        this.whiteoutReturnDim = dimId;
        this.whiteoutReturnX = x;
        this.whiteoutReturnY = y;
        this.whiteoutReturnZ = z;
        this.whiteoutReturnYaw = yaw;
        this.whiteoutReturnPitch = pitch;
        setDirty();
    }

    public String getActiveTeleportKind() { return activeTeleportKind; }
    public void setActiveTeleportKind(String kind) {
        this.activeTeleportKind = kind != null ? kind : "";
        setDirty();
    }

    public boolean hasWhiteoutReturn() { return hasWhiteoutReturn; }
    public String getWhiteoutReturnDim() { return whiteoutReturnDim; }
    public double getWhiteoutReturnX() { return whiteoutReturnX; }
    public double getWhiteoutReturnY() { return whiteoutReturnY; }
    public double getWhiteoutReturnZ() { return whiteoutReturnZ; }
    public float getWhiteoutReturnYaw() { return whiteoutReturnYaw; }
    public float getWhiteoutReturnPitch() { return whiteoutReturnPitch; }
    public void clearWhiteoutReturn() {
        this.hasWhiteoutReturn = false;
        this.activeTeleportKind = "";
        setDirty();
    }

    public long getPostDeathMercyUntilTick() { return postDeathMercyUntilTick; }
    public void setPostDeathMercyUntilTick(long tick) { this.postDeathMercyUntilTick = Math.max(0L, tick); setDirty(); }
    public int getLethalOverrideMode() { return lethalOverrideMode; }
    public void setLethalOverrideMode(int mode) { this.lethalOverrideMode = Mth.clamp(mode, -1, 1); setDirty(); }
    public int getEntityAttackCount() { return entityAttackCount; }
    public void incrementEntityAttackCount() { this.entityAttackCount++; setDirty(); }
    public boolean isEvent101Fired() { return event101Fired; }
    public void setEvent101Fired(boolean v) { this.event101Fired = v; setDirty(); }
    public boolean isEvent102Fired() { return event102Fired; }
    public void setEvent102Fired(boolean v) { this.event102Fired = v; setDirty(); }
    public boolean isEvent103Fired() { return event103Fired; }
    public void setEvent103Fired(boolean v) { this.event103Fired = v; setDirty(); }

    public void markEventTriggered(int eventId, long currentTick, long cooldownTicks) {
        triggeredEvents.add(eventId);
        eventCooldowns.put(eventId, currentTick + cooldownTicks);
        lastEventTick = currentTick;
        setDirty();
    }

    public boolean hasTriggeredEvent(int eventId) { return triggeredEvents.contains(eventId); }
    public boolean isEventOnCooldown(int eventId, long currentTick) {
        return eventCooldowns.getOrDefault(eventId, 0L) > currentTick;
    }
    public int getTriggeredEventCount() { return triggeredEvents.size(); }

    // --- Field Journal Discovery & Monolith Region Cap ---
    public boolean discoverStructure(String structureId) {
        if (structureId == null || structureId.isBlank()) return false;
        boolean added = discoveredStructures.add(structureId);
        if (added) setDirty();
        return added;
    }

    public Set<String> getDiscoveredStructures() {
        return Set.copyOf(discoveredStructures);
    }

    public boolean visitRealm(String realmId) {
        if (realmId == null || realmId.isBlank()) return false;
        boolean added = visitedRealms.add(realmId);
        if (added) setDirty();
        return added;
    }

    public Set<String> getVisitedRealms() {
        return Set.copyOf(visitedRealms);
    }

    public void addJournalNote(String note) {
        if (note == null || note.isBlank()) return;
        if (journalNotes.contains(note)) return;
        journalNotes.add(note);
        while (journalNotes.size() > 24) journalNotes.remove(0);
        setDirty();
    }

    public List<String> getJournalNotes() {
        return List.copyOf(journalNotes);
    }

    public void resetJournal() {
        discoveredStructures.clear();
        visitedRealms.clear();
        journalNotes.clear();
        setDirty();
    }

    /** Event #88 hard region cap: max 1 monolith per 128 blocks, max 8 stored globally. */
    public boolean canPlaceMonolithAt(BlockPos pos) {
        if (monolithPositions.size() >= 8) return false;
        for (BlockPos existing : monolithPositions) {
            if (existing.closerThan(pos, 128.0)) return false;
        }
        return true;
    }

    public void recordMonolithAt(BlockPos pos) {
        if (pos == null) return;
        monolithPositions.add(pos.immutable());
        setDirty();
    }

    public MemoryBuffer getMemoryBuffer() { return memoryBuffer; }

    public void resetAll() {
        this.terror = 64.0;
        this.ache = 8.0;
        this.guilt = 0.0;
        this.cling = 10.0;
        this.corruption = 4.0;
        this.phase = 0;
        this.closureMode = ClosureMode.NONE;
        this.activePlayTicks = 0;
        this.mercyWindowTicks = 20 * 45;
        this.lastEventTick = 0;
        this.whiteoutCount = 0;
        this.dayOneSnapshotTaken = false;
        this.archiveDropped = false;
        this.fieldJournalGiven = false;
        this.event53Fired = false;
        this.event54Fired = false;
        this.event87Fired = false;
        this.event100Fired = false;
        this.ignoredKnocks = 0;
        this.brokenStructures = 0;
        this.pauseCount = 0;
        this.quitAttempts = 0;
        this.argSignsRead = 0;
        this.argBooksRead = 0;
        this.empathyCount = 0;
        this.houseLoopExtinguished = false;
        this.corruptionPausedByWitness = false;
        this.corruptionPausedUntilTick = 0L;
        this.hasWhiteoutReturn = false;
        this.activeTeleportKind = "";
        this.postDeathMercyUntilTick = 0L;
        this.lethalOverrideMode = 0;
        this.entityAttackCount = 0;
        this.event101Fired = false;
        this.event102Fired = false;
        this.event103Fired = false;
        this.triggeredEvents.clear();
        this.eventCooldowns.clear();
        this.discoveredStructures.clear();
        this.visitedRealms.clear();
        this.journalNotes.clear();
        this.monolithPositions.clear();
        this.playerProfiles.clear();
        this.memoryBuffer = new MemoryBuffer();
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putDouble("terror", terror);
        tag.putDouble("ache", ache);
        tag.putDouble("guilt", guilt);
        tag.putDouble("cling", cling);
        tag.putDouble("corruption", corruption);
        tag.putInt("phase", phase);
        tag.putString("closureMode", closureMode.name());
        tag.putLong("activePlayTicks", activePlayTicks);
        tag.putLong("mercyWindowTicks", mercyWindowTicks);
        tag.putLong("lastEventTick", lastEventTick);
        tag.putInt("whiteoutCount", whiteoutCount);
        tag.putBoolean("dayOneSnapshotTaken", dayOneSnapshotTaken);
        tag.putBoolean("archiveDropped", archiveDropped);
        tag.putBoolean("fieldJournalGiven", fieldJournalGiven);
        tag.putBoolean("event53Fired", event53Fired);
        tag.putBoolean("event54Fired", event54Fired);
        tag.putBoolean("event87Fired", event87Fired);
        tag.putBoolean("event100Fired", event100Fired);
        tag.putInt("ignoredKnocks", ignoredKnocks);
        tag.putInt("brokenStructures", brokenStructures);
        tag.putInt("pauseCount", pauseCount);
        tag.putInt("quitAttempts", quitAttempts);
        tag.putInt("argSignsRead", argSignsRead);
        tag.putInt("argBooksRead", argBooksRead);
        tag.putInt("empathyCount", empathyCount);
        tag.putBoolean("houseLoopExtinguished", houseLoopExtinguished);
        tag.putBoolean("corruptionPausedByWitness", corruptionPausedByWitness);
        tag.putLong("corruptionPausedUntilTick", corruptionPausedUntilTick);

        tag.putBoolean("hasWhiteoutReturn", hasWhiteoutReturn);
        tag.putString("activeTeleportKind", activeTeleportKind);
        tag.putString("whiteoutReturnDim", whiteoutReturnDim);
        tag.putDouble("whiteoutReturnX", whiteoutReturnX);
        tag.putDouble("whiteoutReturnY", whiteoutReturnY);
        tag.putDouble("whiteoutReturnZ", whiteoutReturnZ);
        tag.putFloat("whiteoutReturnYaw", whiteoutReturnYaw);
        tag.putFloat("whiteoutReturnPitch", whiteoutReturnPitch);
        tag.putLong("postDeathMercyUntilTick", postDeathMercyUntilTick);
        tag.putInt("lethalOverrideMode", lethalOverrideMode);
        tag.putInt("entityAttackCount", entityAttackCount);
        tag.putBoolean("event101Fired", event101Fired);
        tag.putBoolean("event102Fired", event102Fired);
        tag.putBoolean("event103Fired", event103Fired);

        tag.put("triggeredEvents", new IntArrayTag(triggeredEvents.stream().mapToInt(Integer::intValue).toArray()));
        CompoundTag cds = new CompoundTag();
        for (Map.Entry<Integer, Long> e : eventCooldowns.entrySet()) {
            cds.putLong(String.valueOf(e.getKey()), e.getValue());
        }
        tag.put("eventCooldowns", cds);

        ListTag structs = new ListTag();
        for (String s : discoveredStructures) structs.add(StringTag.valueOf(s));
        tag.put("discoveredStructures", structs);

        ListTag realms = new ListTag();
        for (String r : visitedRealms) realms.add(StringTag.valueOf(r));
        tag.put("visitedRealms", realms);

        ListTag notes = new ListTag();
        for (String n : journalNotes) notes.add(StringTag.valueOf(n));
        tag.put("journalNotes", notes);

        ListTag monos = new ListTag();
        for (BlockPos p : monolithPositions) {
            CompoundTag pt = new CompoundTag();
            pt.putInt("x", p.getX());
            pt.putInt("y", p.getY());
            pt.putInt("z", p.getZ());
            monos.add(pt);
        }
        tag.put("monolithPositions", monos);

        ListTag profs = new ListTag();
        for (PlayerHorrorProfile prof : playerProfiles.values()) {
            profs.add(prof.save());
        }
        tag.put("playerProfiles", profs);

        tag.put("memoryBuffer", memoryBuffer.save());
        return tag;
    }

    public static StillHereSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        StillHereSavedData data = new StillHereSavedData();
        data.terror = tag.contains("terror") ? tag.getDouble("terror") : 64.0;
        data.ache = tag.getDouble("ache");
        data.guilt = tag.getDouble("guilt");
        data.cling = tag.getDouble("cling");
        data.corruption = tag.getDouble("corruption");
        data.phase = tag.getInt("phase");
        if (tag.contains("closureMode")) {
            try {
                data.closureMode = ClosureMode.valueOf(tag.getString("closureMode"));
            } catch (IllegalArgumentException ignored) {
                data.closureMode = ClosureMode.NONE;
            }
        }
        data.activePlayTicks = tag.getLong("activePlayTicks");
        data.mercyWindowTicks = tag.getLong("mercyWindowTicks");
        data.lastEventTick = tag.getLong("lastEventTick");
        data.whiteoutCount = tag.getInt("whiteoutCount");
        data.dayOneSnapshotTaken = tag.getBoolean("dayOneSnapshotTaken");
        data.archiveDropped = tag.getBoolean("archiveDropped");
        data.fieldJournalGiven = tag.getBoolean("fieldJournalGiven");
        data.event53Fired = tag.getBoolean("event53Fired");
        data.event54Fired = tag.getBoolean("event54Fired");
        data.event87Fired = tag.getBoolean("event87Fired");
        data.event100Fired = tag.getBoolean("event100Fired");
        data.ignoredKnocks = tag.getInt("ignoredKnocks");
        data.brokenStructures = tag.getInt("brokenStructures");
        data.pauseCount = tag.getInt("pauseCount");
        data.quitAttempts = tag.getInt("quitAttempts");
        data.argSignsRead = tag.getInt("argSignsRead");
        data.argBooksRead = tag.getInt("argBooksRead");
        data.empathyCount = tag.getInt("empathyCount");
        data.houseLoopExtinguished = tag.getBoolean("houseLoopExtinguished");
        data.corruptionPausedByWitness = tag.getBoolean("corruptionPausedByWitness");
        data.corruptionPausedUntilTick = tag.getLong("corruptionPausedUntilTick");

        data.hasWhiteoutReturn = tag.getBoolean("hasWhiteoutReturn");
        if (tag.contains("activeTeleportKind")) data.activeTeleportKind = tag.getString("activeTeleportKind");
        if (tag.contains("whiteoutReturnDim")) data.whiteoutReturnDim = tag.getString("whiteoutReturnDim");
        data.whiteoutReturnX = tag.getDouble("whiteoutReturnX");
        data.whiteoutReturnY = tag.getDouble("whiteoutReturnY");
        data.whiteoutReturnZ = tag.getDouble("whiteoutReturnZ");
        data.whiteoutReturnYaw = tag.getFloat("whiteoutReturnYaw");
        data.whiteoutReturnPitch = tag.getFloat("whiteoutReturnPitch");
        data.postDeathMercyUntilTick = tag.getLong("postDeathMercyUntilTick");
        data.lethalOverrideMode = tag.getInt("lethalOverrideMode");
        data.entityAttackCount = tag.getInt("entityAttackCount");
        data.event101Fired = tag.getBoolean("event101Fired");
        data.event102Fired = tag.getBoolean("event102Fired");
        data.event103Fired = tag.getBoolean("event103Fired");

        if (tag.contains("triggeredEvents", Tag.TAG_INT_ARRAY)) {
            for (int id : tag.getIntArray("triggeredEvents")) {
                data.triggeredEvents.add(id);
            }
        }
        CompoundTag cds = tag.getCompound("eventCooldowns");
        for (String key : cds.getAllKeys()) {
            try {
                data.eventCooldowns.put(Integer.parseInt(key), cds.getLong(key));
            } catch (NumberFormatException ignored) {
            }
        }
        ListTag structs = tag.getList("discoveredStructures", Tag.TAG_STRING);
        for (int i = 0; i < structs.size(); i++) data.discoveredStructures.add(structs.getString(i));

        ListTag realms = tag.getList("visitedRealms", Tag.TAG_STRING);
        for (int i = 0; i < realms.size(); i++) data.visitedRealms.add(realms.getString(i));

        ListTag notes = tag.getList("journalNotes", Tag.TAG_STRING);
        for (int i = 0; i < notes.size(); i++) data.journalNotes.add(notes.getString(i));

        ListTag monos = tag.getList("monolithPositions", Tag.TAG_COMPOUND);
        for (int i = 0; i < monos.size(); i++) {
            CompoundTag pt = monos.getCompound(i);
            data.monolithPositions.add(new BlockPos(pt.getInt("x"), pt.getInt("y"), pt.getInt("z")));
        }

        if (tag.contains("playerProfiles", Tag.TAG_LIST)) {
            ListTag profs = tag.getList("playerProfiles", Tag.TAG_COMPOUND);
            for (int i = 0; i < profs.size(); i++) {
                PlayerHorrorProfile prof = PlayerHorrorProfile.load(profs.getCompound(i));
                data.playerProfiles.put(prof.getPlayerId(), prof);
            }
        }

        if (tag.contains("memoryBuffer", Tag.TAG_COMPOUND)) {
            data.memoryBuffer = MemoryBuffer.load(tag.getCompound("memoryBuffer"));
        }
        return data;
    }

    public BlockPos getAnchorOr(BlockPos fallback) {
        BlockPos p = memoryBuffer.getAnchorBasePos();
        return p != null ? p : fallback;
    }
}
