package com.stillhere.core;

import com.stillhere.memory.ArchiveSandbox;
import com.stillhere.memory.MemoryBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Core background 5-meter tension/decay engine & habit profiler.
 * Implements the INVERTED emotional curve:
 *  - Early (Phases 0-1): High Terror/Snap, short Mercy Windows, aggressive hostility.
 *  - Mid   (Phase 2): Crack in the Mask — Cling & Guilt climb rapidly, Corruption accelerates.
 *  - Late  (Phases 3-4): Terror tapers down into overwhelming Ache, Guilt, and existential stillness.
 *  - End   (Phase 5): Quiet Closure.
 */
public final class TensionEngine {
    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();
    private static int tickCounter = 0;

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        var players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return;

        StillHereSavedData data = StillHereSavedData.get(server);
        tickCounter++;
        data.tickMercyWindow();

        // Advance active play time scaled by PacePreset
        double mult = StillHereConfig.pace().paceMultiplier;
        if (tickCounter % 20 == 0 && data.getPhase() < 5) {
            long scaledAdd = Math.max(1L, Math.round(20 * mult));
            data.incrementActivePlayTicks(scaledAdd);
            updatePhaseAndMeters(data);
        }

        for (ServerPlayer player : players) {
            ServerLevel level = player.serverLevel();
            MemoryBuffer mem = data.getMemoryBuffer();
            mem.setSpawnPos(player.blockPosition());

            // Record movement snapshot every 5 ticks (4Hz -> 40s rolling buffer)
            if (tickCounter % 5 == 0) {
                mem.recordMovement(
                        player.getX(), player.getY(), player.getZ(),
                        player.getYRot(), player.getXRot(),
                        player.isShiftKeyDown(), player.swinging, !player.onGround()
                );

                // AFK detection
                Vec3 prev = LAST_POS.put(player.getUUID(), player.position());
                if (prev != null && prev.distanceToSqr(player.position()) < 0.0004) {
                    mem.setCurrentAfkTicks(mem.getCurrentAfkTicks() + 5);
                    if (mem.getCurrentAfkTicks() > 20 * 60 && tickCounter % 200 == 0 && data.getPhase() < 5) {
                        data.addCling(1.2);
                    }
                } else {
                    mem.setCurrentAfkTicks(0);
                }
            }

            // Capture harmless desaturated Day 1 snapshot early in Hour 1
            if (!data.isDayOneSnapshotTaken() && data.getActivePlayTicks() > 20 * 120 && tickCounter % 200 == 0) {
                data.setDayOneSnapshotTaken(true);
                StillHereNetworking.sendClientUi(player, "DAY1_SNAPSHOT", "", 0);
            }

            // Delegate to Slice 4 (structures/corruption/Whiteout) & Slice 5 (100-event Director)
            SliceHooks.worldSliceTicker.tick(level, player, data);
            SliceHooks.eventDirectorTicker.tick(level, player, data);

            // Periodic sync every 2 seconds
            if (tickCounter % 40 == 0) {
                StillHereNetworking.syncState(player, data);
            }
        }
    }

    private static void updatePhaseAndMeters(StillHereSavedData data) {
        if (data.getClosureMode() != StillHereSavedData.ClosureMode.NONE) {
            data.setPhase(5);
            return;
        }
        long climax = Math.max(20 * 60 * 30L, StillHereConfig.pace().targetClimaxTicks);
        double progress = (double) data.getActivePlayTicks() / (double) climax;

        int targetPhase;
        if (progress < 0.14) targetPhase = 0;        // Day 1-2: Acute Terror
        else if (progress < 0.34) targetPhase = 1;   // Day 2-3: Hostile Escalation & Whiteout
        else if (progress < 0.62) targetPhase = 2;   // Crack in the Mask (Cling + Guilt)
        else if (progress < 0.88) targetPhase = 3;   // Existential Dread & Guilt
        else targetPhase = 4;                        // Stage 4 Climax

        if (targetPhase > data.getPhase()) {
            data.setPhase(targetPhase);
        }

        // Inverted emotional curve meter drift per second
        switch (data.getPhase()) {
            case 0 -> {
                data.addTerror(0.05);          // Keep Terror HOT early
                data.addAche(0.015);
                data.addCorruption(0.012);
            }
            case 1 -> {
                data.addTerror(0.06);          // Peak hostility
                data.addAche(0.03);
                data.addCling(0.025);
                data.addCorruption(0.025);
            }
            case 2 -> {
                data.addTerror(-0.02);         // Mask begins cracking
                data.addAche(0.055);
                data.addCling(0.045);
                data.addCorruption(0.035);
            }
            case 3 -> {
                data.addTerror(-0.06);         // Jumpscares taper into dread
                data.addAche(0.075);
                data.addGuilt(0.02, null);
                data.addCorruption(0.04);
            }
            case 4 -> {
                data.addTerror(-0.08);         // Quiet, devastating climax
                data.addAche(0.09);
                data.addCorruption(0.035);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            StillHereSavedData data = StillHereSavedData.get(sp.server);
            data.getMemoryBuffer().setSpawnPos(sp.blockPosition());
            if (data.getQuitAttempts() > 0 && data.getPhase() < 5) {
                // Rejoining after leaving raises Cling
                data.addCling(6.0);
                data.getMemoryBuffer().recordGuiltAction("left and came back");
            }
            StillHereNetworking.syncState(sp, data);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer sp)) return;
        StillHereSavedData data = StillHereSavedData.get(sp.server);
        MemoryBuffer mem = data.getMemoryBuffer();
        BlockPos pos = event.getPos();

        if (event.getState().is(BlockTags.LOGS)) {
            mem.setDayOneTreePos(pos);
        } else if (event.getState().is(Blocks.DIRT) || event.getState().is(Blocks.GRASS_BLOCK)) {
            mem.setDayOneHolePos(pos);
        }

        // Breaking torches or planks near anchor/unfinished structures raises Guilt
        if (event.getState().getBlock() instanceof TorchBlock && data.getPhase() >= 1 && data.getPhase() < 5) {
            data.addGuilt(1.5, "put out a light at " + pos.toShortString());
        } else if (event.getState().is(BlockTags.PLANKS) && data.getPhase() >= 2 && data.getPhase() < 5) {
            data.incrementBrokenStructures();
            if (data.getBrokenStructures() % 4 == 0) {
                data.addGuilt(2.5, "tore down old oak planks");
            }
        }

        ItemStack held = sp.getMainHandItem();
        if (!held.isEmpty() && held.isDamageableItem()) {
            mem.setDayOneToolId(BuiltInRegistries.ITEM.getKey(held.getItem()).toString());
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        StillHereSavedData data = StillHereSavedData.get(sp.server);
        MemoryBuffer mem = data.getMemoryBuffer();
        if (event.getPlacedBlock().getBlock() instanceof TorchBlock) {
            mem.recordTorch(event.getPos());
        }
        if (event.getPlacedBlock().is(BlockTags.BEDS)) {
            mem.setBedPos(event.getPos());
            mem.setAnchorBasePos(event.getPos());
        } else if (event.getPlacedBlock().is(BlockTags.PLANKS) || event.getPlacedBlock().is(Blocks.COBBLESTONE)) {
            mem.setSignatureBlockId(BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock()).toString());
            if (mem.getAnchorBasePos() == null) {
                mem.setAnchorBasePos(event.getPos());
            }
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        var state = event.getLevel().getBlockState(event.getPos());
        StillHereSavedData data = StillHereSavedData.get(sp.server);
        if (state.getBlock() instanceof ChestBlock) {
            data.getMemoryBuffer().setFavoriteChestPos(event.getPos());
        }
        if (state.is(BlockTags.BEDS)) {
            data.getMemoryBuffer().setBedPos(event.getPos());
            data.getMemoryBuffer().setAnchorBasePos(event.getPos());
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer sp) {
            StillHereSavedData data = StillHereSavedData.get(sp.server);
            if (data.getPhase() >= 5) return;
            if (event.getEntity() instanceof Wolf) {
                data.addGuilt(9.0, "killed a wolf that was only waiting");
            } else if (event.getEntity() instanceof Animal) {
                data.addGuilt(2.0, "killed a quiet " + event.getEntity().getType().getDescription().getString());
            }
        }
    }

    @SubscribeEvent
    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            ItemStack crafted = event.getCrafting();
            if (crafted.isDamageableItem() || crafted.is(Items.WOODEN_PICKAXE) || crafted.is(Items.STONE_PICKAXE)) {
                StillHereSavedData data = StillHereSavedData.get(sp.server);
                data.getMemoryBuffer().setDayOneToolId(BuiltInRegistries.ITEM.getKey(crafted.getItem()).toString());
            }
        }
    }

    public static void onClientReport(ServerPlayer sp, StillHereNetworking.ClientReportPayload payload) {
        StillHereSavedData data = StillHereSavedData.get(sp.server);
        switch (payload.reportType()) {
            case "PAUSE_OPENED" -> {
                data.incrementPauseCount();
                data.getMemoryBuffer().addPauseTicks(Math.max(20, payload.intArg()));
                if (data.getPhase() < 5) {
                    data.addCling(3.5);
                    if (data.getPauseCount() % 3 == 0) {
                        data.addGuilt(2.0, "paused while it was trying to speak");
                    }
                }
                StillHereNetworking.syncState(sp, data);
            }
            case "QUIT_ATTEMPTED" -> {
                data.incrementQuitAttempts();
                if (data.getPhase() < 5) {
                    data.addCling(12.0);
                    data.addGuilt(4.0, "reached for Save & Quit");
                }
                StillHereNetworking.syncState(sp, data);
            }
            case "WINDOW_UNFOCUSED" -> {
                if (data.getPhase() < 5) {
                    data.addCling(4.0);
                    data.getMemoryBuffer().recordGuiltAction("tabbed away and left the room running");
                }
                StillHereNetworking.syncState(sp, data);
            }
            case "CLOSURE_CHOSEN" -> {
                StillHereSavedData.ClosureMode mode = payload.intArg() == 1
                        ? StillHereSavedData.ClosureMode.LEAVE_LIGHTS_ON
                        : StillHereSavedData.ClosureMode.ARCHIVE_AND_STOP;
                SliceHooks.closureExecutor.accept(sp, mode);
            }
            case "VOLUME_LOWERED" -> {
                if (data.getPhase() < 5) {
                    data.addGuilt(3.0, "turned the sound down during a whisper");
                }
            }
            case "DROP_ARCHIVE_REQ" -> {
                if (!data.isArchiveDropped()) {
                    BlockPos spawn = data.getMemoryBuffer().getSpawnPos();
                    int sx = spawn != null ? spawn.getX() : 0;
                    int sz = spawn != null ? spawn.getZ() : 0;
                    ArchiveSandbox.dropLoreArchive(sp.getGameProfile().getName(), sx, sz);
                    data.setArchiveDropped(true);
                }
            }
            default -> {}
        }
    }

    private TensionEngine() {
    }
}
