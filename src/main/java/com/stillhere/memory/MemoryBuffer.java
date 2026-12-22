package com.stillhere.memory;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Silently profiles player habits, landmarks, Day 1 artifacts, and a 40-second rolling movement buffer
 * used by REMEMBER playback, Audio Time-Slip (#85), Careless Replay (#96), and The Blame Room (#97).
 */
public class MemoryBuffer {
    public static final int MAX_SNAPSHOTS = 160; // 40s at 4 samples/sec (every 5 ticks)
    public static final int MAX_GUILT_LOG = 32;

    public record MovementSample(double x, double y, double z, float yaw, float pitch, boolean sneaking, boolean swinging, boolean jumping) {
        public CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putDouble("x", x);
            tag.putDouble("y", y);
            tag.putDouble("z", z);
            tag.putFloat("yaw", yaw);
            tag.putFloat("pitch", pitch);
            tag.putBoolean("sneak", sneaking);
            tag.putBoolean("swing", swinging);
            tag.putBoolean("jump", jumping);
            return tag;
        }

        public static MovementSample fromTag(CompoundTag tag) {
            return new MovementSample(
                    tag.getDouble("x"),
                    tag.getDouble("y"),
                    tag.getDouble("z"),
                    tag.getFloat("yaw"),
                    tag.getFloat("pitch"),
                    tag.getBoolean("sneak"),
                    tag.getBoolean("swing"),
                    tag.getBoolean("jump")
            );
        }
    }

    private BlockPos spawnPos;
    private BlockPos anchorBasePos;
    private BlockPos bedPos;
    private BlockPos favoriteChestPos;
    private BlockPos dayOneHolePos;
    private BlockPos dayOneTreePos;
    private String signatureBlockId = "minecraft:oak_planks";
    private String dayOneToolId = "minecraft:wooden_pickaxe";
    private long totalPauseTicks;
    private long currentAfkTicks;
    private int chestOpenCount;
    private final Deque<MovementSample> movementSnapshots = new ArrayDeque<>();
    private final List<String> guiltActions = new ArrayList<>();
    private final List<BlockPos> placedTorches = new ArrayList<>();

    public void recordMovement(double x, double y, double z, float yaw, float pitch, boolean sneaking, boolean swinging, boolean jumping) {
        movementSnapshots.addLast(new MovementSample(x, y, z, yaw, pitch, sneaking, swinging, jumping));
        while (movementSnapshots.size() > MAX_SNAPSHOTS) {
            movementSnapshots.removeFirst();
        }
    }

    public List<MovementSample> getMovementSnapshots() {
        return new ArrayList<>(movementSnapshots);
    }

    public void recordGuiltAction(String entry) {
        if (entry == null || entry.isBlank()) return;
        guiltActions.add(entry);
        while (guiltActions.size() > MAX_GUILT_LOG) {
            guiltActions.remove(0);
        }
    }

    public List<String> getGuiltActions() {
        return List.copyOf(guiltActions);
    }

    public void recordTorch(BlockPos pos) {
        if (pos == null) return;
        placedTorches.add(pos.immutable());
        while (placedTorches.size() > 64) {
            placedTorches.remove(0);
        }
    }

    public List<BlockPos> getPlacedTorches() {
        return List.copyOf(placedTorches);
    }

    public BlockPos getSpawnPos() { return spawnPos; }
    public void setSpawnPos(BlockPos pos) { if (this.spawnPos == null && pos != null) this.spawnPos = pos.immutable(); }

    public BlockPos getAnchorBasePos() { return anchorBasePos != null ? anchorBasePos : (bedPos != null ? bedPos : spawnPos); }
    public void setAnchorBasePos(BlockPos pos) { this.anchorBasePos = pos != null ? pos.immutable() : null; }

    public BlockPos getBedPos() { return bedPos; }
    public void setBedPos(BlockPos pos) { this.bedPos = pos != null ? pos.immutable() : null; }

    public BlockPos getFavoriteChestPos() { return favoriteChestPos; }
    public void setFavoriteChestPos(BlockPos pos) {
        this.favoriteChestPos = pos != null ? pos.immutable() : null;
        this.chestOpenCount++;
    }

    public int getChestOpenCount() { return chestOpenCount; }

    public BlockPos getDayOneHolePos() { return dayOneHolePos; }
    public void setDayOneHolePos(BlockPos pos) { if (this.dayOneHolePos == null && pos != null) this.dayOneHolePos = pos.immutable(); }

    public BlockPos getDayOneTreePos() { return dayOneTreePos; }
    public void setDayOneTreePos(BlockPos pos) { if (this.dayOneTreePos == null && pos != null) this.dayOneTreePos = pos.immutable(); }

    public String getSignatureBlockId() { return signatureBlockId; }
    public void setSignatureBlockId(String id) { if (id != null && !id.isBlank()) this.signatureBlockId = id; }

    public String getDayOneToolId() { return dayOneToolId; }
    public void setDayOneToolId(String id) {
        if ("minecraft:wooden_pickaxe".equals(this.dayOneToolId) && id != null && !id.isBlank()) {
            this.dayOneToolId = id;
        }
    }

    public long getTotalPauseTicks() { return totalPauseTicks; }
    public void addPauseTicks(long ticks) { this.totalPauseTicks += Math.max(0, ticks); }

    public long getCurrentAfkTicks() { return currentAfkTicks; }
    public void setCurrentAfkTicks(long ticks) { this.currentAfkTicks = Math.max(0, ticks); }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        putPos(tag, "spawnPos", spawnPos);
        putPos(tag, "anchorBasePos", anchorBasePos);
        putPos(tag, "bedPos", bedPos);
        putPos(tag, "favoriteChestPos", favoriteChestPos);
        putPos(tag, "dayOneHolePos", dayOneHolePos);
        putPos(tag, "dayOneTreePos", dayOneTreePos);
        tag.putString("signatureBlockId", signatureBlockId);
        tag.putString("dayOneToolId", dayOneToolId);
        tag.putLong("totalPauseTicks", totalPauseTicks);
        tag.putLong("currentAfkTicks", currentAfkTicks);
        tag.putInt("chestOpenCount", chestOpenCount);

        ListTag snaps = new ListTag();
        for (MovementSample s : movementSnapshots) {
            snaps.add(s.toTag());
        }
        tag.put("movementSnapshots", snaps);

        ListTag guilt = new ListTag();
        for (String g : guiltActions) {
            guilt.add(StringTag.valueOf(g));
        }
        tag.put("guiltActions", guilt);

        ListTag torches = new ListTag();
        for (BlockPos p : placedTorches) {
            CompoundTag pt = new CompoundTag();
            pt.putInt("x", p.getX());
            pt.putInt("y", p.getY());
            pt.putInt("z", p.getZ());
            torches.add(pt);
        }
        tag.put("placedTorches", torches);
        return tag;
    }

    public static MemoryBuffer load(CompoundTag tag) {
        MemoryBuffer buf = new MemoryBuffer();
        buf.spawnPos = getPos(tag, "spawnPos");
        buf.anchorBasePos = getPos(tag, "anchorBasePos");
        buf.bedPos = getPos(tag, "bedPos");
        buf.favoriteChestPos = getPos(tag, "favoriteChestPos");
        buf.dayOneHolePos = getPos(tag, "dayOneHolePos");
        buf.dayOneTreePos = getPos(tag, "dayOneTreePos");
        if (tag.contains("signatureBlockId")) buf.signatureBlockId = tag.getString("signatureBlockId");
        if (tag.contains("dayOneToolId")) buf.dayOneToolId = tag.getString("dayOneToolId");
        buf.totalPauseTicks = tag.getLong("totalPauseTicks");
        buf.currentAfkTicks = tag.getLong("currentAfkTicks");
        buf.chestOpenCount = tag.getInt("chestOpenCount");

        ListTag snaps = tag.getList("movementSnapshots", Tag.TAG_COMPOUND);
        for (int i = 0; i < snaps.size(); i++) {
            buf.movementSnapshots.addLast(MovementSample.fromTag(snaps.getCompound(i)));
        }

        ListTag guilt = tag.getList("guiltActions", Tag.TAG_STRING);
        for (int i = 0; i < guilt.size(); i++) {
            buf.guiltActions.add(guilt.getString(i));
        }

        ListTag torches = tag.getList("placedTorches", Tag.TAG_COMPOUND);
        for (int i = 0; i < torches.size(); i++) {
            CompoundTag pt = torches.getCompound(i);
            buf.placedTorches.add(new BlockPos(pt.getInt("x"), pt.getInt("y"), pt.getInt("z")));
        }
        return buf;
    }

    private static void putPos(CompoundTag tag, String key, BlockPos pos) {
        if (pos != null) {
            tag.putLong(key, pos.asLong());
        }
    }

    private static BlockPos getPos(CompoundTag tag, String key) {
        return tag.contains(key) ? BlockPos.of(tag.getLong(key)) : null;
    }
}
