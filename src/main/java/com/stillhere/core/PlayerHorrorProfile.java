package com.stillhere.core;

import com.stillhere.memory.MemoryBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

import java.util.UUID;

/**
 * Per-player (UUID-scoped) state for full LAN & dedicated multiplayer safety:
 * Each player owns their own Anchor Base, MemoryBuffer, Day 1 snapshot, personal Cling/Guilt/Ache,
 * Post-Death Mercy timer, and saved teleport return coordinates so players never hijack each other's events.
 */
public class PlayerHorrorProfile {
    private final UUID playerId;
    private double ache = 8.0;
    private double guilt = 0.0;
    private double cling = 10.0;
    private long postDeathMercyUntilTick = 0L;
    private boolean fieldJournalGiven = false;
    private boolean dayOneSnapshotTaken = false;
    private int pauseCount = 0;
    private int quitAttempts = 0;
    private int entityAttackCount = 0;
    private int unseenEncounterCount = 0;
    private long seenCooldownUntilTick = 0L;

    // Per-player saved teleport return anchor (all 13 stillhere dimensions!)
    private boolean hasTeleportReturn = false;
    private String activeTeleportKind = "";
    private String returnDim = "minecraft:overworld";
    private double returnX, returnY, returnZ;
    private float returnYaw, returnPitch;

    private MemoryBuffer memoryBuffer = new MemoryBuffer();

    public PlayerHorrorProfile(UUID playerId) {
        this.playerId = playerId;
    }

    public UUID getPlayerId() { return playerId; }
    public double getAche() { return ache; }
    public double getGuilt() { return guilt; }
    public double getCling() { return cling; }
    public void setAche(double v) { this.ache = Mth.clamp(v, 0.0, 100.0); }
    public void setGuilt(double v) { this.guilt = Mth.clamp(v, 0.0, 100.0); }
    public void setCling(double v) { this.cling = Mth.clamp(v, 0.0, 100.0); }
    public void addAche(double d) { setAche(this.ache + d); }
    public void addGuilt(double d, String reason) {
        setGuilt(this.guilt + d);
        if (reason != null && !reason.isBlank()) memoryBuffer.recordGuiltAction(reason);
    }
    public void addCling(double d) { setCling(this.cling + d); }

    public long getPostDeathMercyUntilTick() { return postDeathMercyUntilTick; }
    public void setPostDeathMercyUntilTick(long t) { this.postDeathMercyUntilTick = Math.max(0L, t); }

    public boolean isFieldJournalGiven() { return fieldJournalGiven; }
    public void setFieldJournalGiven(boolean v) { this.fieldJournalGiven = v; }

    public boolean isDayOneSnapshotTaken() { return dayOneSnapshotTaken; }
    public void setDayOneSnapshotTaken(boolean v) { this.dayOneSnapshotTaken = v; }

    public int getPauseCount() { return pauseCount; }
    public void incrementPauseCount() { this.pauseCount++; }

    public int getQuitAttempts() { return quitAttempts; }
    public void incrementQuitAttempts() { this.quitAttempts++; }

    public int getEntityAttackCount() { return entityAttackCount; }
    public void incrementEntityAttackCount() { this.entityAttackCount++; }

    public int getUnseenEncounterCount() { return unseenEncounterCount; }
    public int incrementUnseenEncounterCount() { this.unseenEncounterCount++; return this.unseenEncounterCount; }
    public void resetUnseenEncounterCount() { this.unseenEncounterCount = 0; }

    public long getSeenCooldownUntilTick() { return seenCooldownUntilTick; }
    public void setSeenCooldownUntilTick(long tick) { this.seenCooldownUntilTick = Math.max(0L, tick); }

    public void setTeleportReturn(String dimId, double x, double y, double z, float yaw, float pitch) {
        this.hasTeleportReturn = true;
        this.returnDim = dimId;
        this.returnX = x;
        this.returnY = y;
        this.returnZ = z;
        this.returnYaw = yaw;
        this.returnPitch = pitch;
    }

    public boolean hasTeleportReturn() { return hasTeleportReturn; }
    public String getActiveTeleportKind() { return activeTeleportKind; }
    public void setActiveTeleportKind(String k) { this.activeTeleportKind = k != null ? k : ""; }
    public String getReturnDim() { return returnDim; }
    public double getReturnX() { return returnX; }
    public double getReturnY() { return returnY; }
    public double getReturnZ() { return returnZ; }
    public float getReturnYaw() { return returnYaw; }
    public float getReturnPitch() { return returnPitch; }
    public void clearTeleportReturn() {
        this.hasTeleportReturn = false;
        this.activeTeleportKind = "";
    }

    public MemoryBuffer getMemoryBuffer() { return memoryBuffer; }

    public BlockPos getAnchorOr(BlockPos fallback) {
        BlockPos p = memoryBuffer.getAnchorBasePos();
        return p != null ? p : fallback;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("uuid", playerId);
        tag.putDouble("ache", ache);
        tag.putDouble("guilt", guilt);
        tag.putDouble("cling", cling);
        tag.putLong("postDeathMercyUntilTick", postDeathMercyUntilTick);
        tag.putBoolean("fieldJournalGiven", fieldJournalGiven);
        tag.putBoolean("dayOneSnapshotTaken", dayOneSnapshotTaken);
        tag.putInt("pauseCount", pauseCount);
        tag.putInt("quitAttempts", quitAttempts);
        tag.putInt("entityAttackCount", entityAttackCount);
        tag.putInt("unseenEncounterCount", unseenEncounterCount);
        tag.putLong("seenCooldownUntilTick", seenCooldownUntilTick);
        tag.putBoolean("hasTeleportReturn", hasTeleportReturn);
        tag.putString("activeTeleportKind", activeTeleportKind);
        tag.putString("returnDim", returnDim);
        tag.putDouble("returnX", returnX);
        tag.putDouble("returnY", returnY);
        tag.putDouble("returnZ", returnZ);
        tag.putFloat("returnYaw", returnYaw);
        tag.putFloat("returnPitch", returnPitch);
        tag.put("memoryBuffer", memoryBuffer.save());
        return tag;
    }

    public static PlayerHorrorProfile load(CompoundTag tag) {
        UUID id = tag.hasUUID("uuid") ? tag.getUUID("uuid") : UUID.randomUUID();
        PlayerHorrorProfile p = new PlayerHorrorProfile(id);
        p.ache = tag.getDouble("ache");
        p.guilt = tag.getDouble("guilt");
        p.cling = tag.getDouble("cling");
        p.postDeathMercyUntilTick = tag.getLong("postDeathMercyUntilTick");
        p.fieldJournalGiven = tag.getBoolean("fieldJournalGiven");
        p.dayOneSnapshotTaken = tag.getBoolean("dayOneSnapshotTaken");
        p.pauseCount = tag.getInt("pauseCount");
        p.quitAttempts = tag.getInt("quitAttempts");
        p.entityAttackCount = tag.getInt("entityAttackCount");
        p.unseenEncounterCount = tag.getInt("unseenEncounterCount");
        p.seenCooldownUntilTick = tag.getLong("seenCooldownUntilTick");
        p.hasTeleportReturn = tag.getBoolean("hasTeleportReturn");
        if (tag.contains("activeTeleportKind")) p.activeTeleportKind = tag.getString("activeTeleportKind");
        if (tag.contains("returnDim")) p.returnDim = tag.getString("returnDim");
        p.returnX = tag.getDouble("returnX");
        p.returnY = tag.getDouble("returnY");
        p.returnZ = tag.getDouble("returnZ");
        p.returnYaw = tag.getFloat("returnYaw");
        p.returnPitch = tag.getFloat("returnPitch");
        if (tag.contains("memoryBuffer")) p.memoryBuffer = MemoryBuffer.load(tag.getCompound("memoryBuffer"));
        return p;
    }
}
