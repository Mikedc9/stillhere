package com.stillhere.core;

import com.stillhere.audio.SoundDirector;
import com.stillhere.memory.ArchiveSandbox;
import com.stillhere.memory.MemoryBuffer;
import com.stillhere.world.DimensionEventController;
import com.stillhere.world.SafePlacementHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Core background 5-meter tension/decay engine, habit profiler, Field Journal delivery,
 * empathetic vs. aggressive player agency feedback, and clean mid-teleport reload safety.
 */
public final class TensionEngine {
    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();
    private static final Map<UUID, Long> LAST_PAUSE_TICK = new HashMap<>();
    private static final Map<UUID, Integer> RAPID_PAUSE_BURST = new HashMap<>();
    private static final Map<UUID, Long> LAST_EMPATHY_TICK = new HashMap<>();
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
            long gameTime = server.overworld().getGameTime();
            updatePhaseAndMeters(data, gameTime);
        }

        for (ServerPlayer player : players) {
            ServerLevel level = player.serverLevel();
            PlayerHorrorProfile prof = data.getProfile(player);
            MemoryBuffer mem = prof.getMemoryBuffer();
            if (!DimensionEventController.isStillHereDimension(level.dimension())) {
                mem.setSpawnPos(player.blockPosition());
                data.getMemoryBuffer().setSpawnPos(player.blockPosition());
            }

            // Record movement snapshot every 5 ticks (4Hz -> 40s rolling buffer, per-UUID!)
            if (tickCounter % 5 == 0) {
                mem.recordMovement(
                        player.getX(), player.getY(), player.getZ(),
                        player.getYRot(), player.getXRot(),
                        player.isShiftKeyDown(), player.swinging, !player.onGround()
                );
                data.getMemoryBuffer().recordMovement(
                        player.getX(), player.getY(), player.getZ(),
                        player.getYRot(), player.getXRot(),
                        player.isShiftKeyDown(), player.swinging, !player.onGround()
                );

                // AFK detection (per player)
                Vec3 prev = LAST_POS.put(player.getUUID(), player.position());
                if (prev != null && prev.distanceToSqr(player.position()) < 0.0004) {
                    mem.setCurrentAfkTicks(mem.getCurrentAfkTicks() + 5);
                    if (mem.getCurrentAfkTicks() > 20 * 60 && tickCounter % 200 == 0 && data.getPhase() < 5) {
                        prof.addCling(1.2);
                        data.addCling(1.2);
                    }
                } else {
                    mem.setCurrentAfkTicks(0);
                }
            }

            // Give Field Journal subtly early on (per-UUID!)
            if (!prof.isFieldJournalGiven() && data.getActivePlayTicks() > 20 * 90 && tickCounter % 40 == 0) {
                giveFieldJournalSubtly(player, data);
            }

            // Capture harmless desaturated Day 1 snapshot early in Hour 1 (per-UUID!)
            if (!prof.isDayOneSnapshotTaken() && data.getActivePlayTicks() > 20 * 120 && tickCounter % 200 == 0) {
                prof.setDayOneSnapshotTaken(true);
                data.setDayOneSnapshotTaken(true);
                StillHereNetworking.sendClientUi(player, "DAY1_SNAPSHOT", "", 0);
            }

            // Delegate to world slice ticker & EventDirector
            SliceHooks.worldSliceTicker.tick(level, player, data);
            SliceHooks.eventDirectorTicker.tick(level, player, data);

            // Periodic sync every 2 seconds
            if (tickCounter % 40 == 0) {
                StillHereNetworking.syncState(player, data);
            }
        }
    }

    public static void giveFieldJournalSubtly(ServerPlayer player, StillHereSavedData data) {
        PlayerHorrorProfile prof = data.getProfile(player);
        if (prof.isFieldJournalGiven()) return;
        prof.setFieldJournalGiven(true);
        data.setFieldJournalGiven(true);
        ItemStack journal = new ItemStack(ModItems.FIELD_JOURNAL.get());
        if (!player.getInventory().add(journal)) {
            player.drop(journal, false);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.7f, 0.9f);
        StillHereNetworking.sendFakeSubtitle(player, "An old Field Journal is tucked in your bag", 0, 0, 0, 80);
    }

    private static void updatePhaseAndMeters(StillHereSavedData data, long gameTime) {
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

        boolean corrPaused = data.isCorruptionPaused(gameTime);
        // v1.6.0: Slower, steadier Corruption curve (~42% slower across all phases)
        switch (data.getPhase()) {
            case 0 -> {
                data.addTerror(0.05);
                data.addAche(0.015);
                if (!corrPaused) data.addCorruption(0.007);
            }
            case 1 -> {
                data.addTerror(0.06);
                data.addAche(0.03);
                data.addCling(0.025);
                if (!corrPaused) data.addCorruption(0.014);
            }
            case 2 -> {
                data.addTerror(-0.02);
                data.addAche(0.055);
                data.addCling(0.045);
                if (!corrPaused) data.addCorruption(0.020);
            }
            case 3 -> {
                data.addTerror(-0.06);
                data.addAche(0.075);
                data.addGuilt(0.02, null);
                if (!corrPaused) data.addCorruption(0.023);
            }
            case 4 -> {
                data.addTerror(-0.08);
                data.addAche(0.09);
                if (!corrPaused) data.addCorruption(0.020);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            StillHereSavedData data = StillHereSavedData.get(sp.server);

            // Clean Mid-Teleport Persistence: if logged out or crashed inside ANY stillhere:* dimension, restore cleanly!
            if (DimensionEventController.isStillHereDimension(sp.serverLevel().dimension())) {
                DimensionEventController.handleRelogInStillHereDimension(sp, data);
                return;
            }

            data.getMemoryBuffer().setSpawnPos(sp.blockPosition());
            if (data.getQuitAttempts() > 0 && data.getPhase() < 5) {
                data.addCling(6.0);
                data.getMemoryBuffer().recordGuiltAction("left and came back");
            }
            StillHereNetworking.syncState(sp, data);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            StillHereSavedData data = StillHereSavedData.get(sp.server);
            // Clear stuck client transient visual states cleanly across dimension swaps
            StillHereNetworking.sendClientUi(sp, "CLEAR_TRANSIENT", "", 0);
            StillHereNetworking.syncState(sp, data);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer sp)) return;
        StillHereSavedData data = StillHereSavedData.get(sp.server);

        // Phase 5 Archive & Stop — peaceful read-only Museum Mode prevents destructive grief (unless Creative)!
        if (data.getClosureMode() == StillHereSavedData.ClosureMode.ARCHIVE_AND_STOP && !sp.isCreative()) {
            event.setCanceled(true);
            StillHereNetworking.sendFakeSubtitle(sp, "This world is archived peacefully (read-only museum mode)", 0, 0, 0, 65);
            return;
        }

        PlayerHorrorProfile prof = data.getProfile(sp);
        MemoryBuffer mem = prof.getMemoryBuffer();
        BlockPos pos = event.getPos();

        if (event.getState().is(BlockTags.LOGS)) {
            mem.setDayOneTreePos(pos);
        } else if (event.getState().is(Blocks.DIRT) || event.getState().is(Blocks.GRASS_BLOCK)) {
            mem.setDayOneHolePos(pos);
        }

        if (data.getPhase() < 5) {
            if (event.getState().getBlock() instanceof TorchBlock && data.getPhase() >= 1) {
                data.addGuilt(1.5, "put out a light at " + pos.toShortString());
            } else if (event.getState().getBlock() instanceof LanternBlock || event.getState().is(BlockTags.FLOWERS)) {
                BlockPos anchor = data.getAnchorOr(pos);
                if (!pos.closerThan(anchor, 18.0)) {
                    data.addGuilt(3.0, "tore up something left for someone else");
                    data.addTerror(4.0);
                    data.addCorruption(0.9);
                }
            } else if (event.getState().is(BlockTags.PLANKS) && data.getPhase() >= 2) {
                data.incrementBrokenStructures();
                if (data.getBrokenStructures() % 4 == 0) {
                    data.addGuilt(2.5, "tore down old oak planks");
                    data.addTerror(3.0);
                }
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
        PlayerHorrorProfile prof = data.getProfile(sp);
        MemoryBuffer mem = prof.getMemoryBuffer();
        BlockPos pos = event.getPos();

        if (event.getPlacedBlock().getBlock() instanceof TorchBlock) {
            mem.recordTorch(pos);
        }
        if (event.getPlacedBlock().is(BlockTags.BEDS)) {
            mem.setBedPos(pos);
            mem.setAnchorBasePos(pos);
            giveFieldJournalSubtly(sp, data);
        } else if (event.getPlacedBlock().is(BlockTags.PLANKS) || event.getPlacedBlock().is(Blocks.COBBLESTONE)) {
            mem.setSignatureBlockId(BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock()).toString());
            if (mem.getAnchorBasePos() == null) {
                mem.setAnchorBasePos(pos);
            }
        }

        // Empathetic Player Action Feedback: placing a flower or lantern away from your own bed/at ruins
        if (data.getPhase() < 5 && (event.getPlacedBlock().is(BlockTags.FLOWERS) || event.getPlacedBlock().getBlock() instanceof LanternBlock)) {
            BlockPos anchor = data.getAnchorOr(pos);
            long now = sp.serverLevel().getGameTime();
            long last = LAST_EMPATHY_TICK.getOrDefault(sp.getUUID(), 0L);
            if (!pos.closerThan(anchor, 16.0) && now - last > 20 * 45) {
                LAST_EMPATHY_TICK.put(sp.getUUID(), now);
                triggerEmpathyReward(sp, data, pos, "Left a quiet light where nobody had been in a long time.");
            }
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer sp)) return;
        ItemEntity ie = event.getEntity();
        ItemStack st = ie.getItem();
        boolean isDogFood = st.is(Items.BONE) || st.is(Items.BEEF) || st.is(Items.COOKED_BEEF)
                || st.is(Items.PORKCHOP) || st.is(Items.COOKED_PORKCHOP) || st.is(Items.BREAD);
        if (!isDogFood) return;

        ServerLevel level = sp.serverLevel();
        List<Wolf> wolves = level.getEntitiesOfClass(Wolf.class, new AABB(sp.blockPosition()).inflate(8.0));
        if (!wolves.isEmpty()) {
            StillHereSavedData data = StillHereSavedData.get(sp.server);
            long now = level.getGameTime();
            long last = LAST_EMPATHY_TICK.getOrDefault(sp.getUUID(), 0L);
            if (now - last > 20 * 30) {
                LAST_EMPATHY_TICK.put(sp.getUUID(), now);
                triggerEmpathyReward(sp, data, wolves.get(0).blockPosition(), "Shared food with a waiting wolf.");
            }
        }
    }

    public static void triggerEmpathyReward(ServerPlayer player, StillHereSavedData data, BlockPos pos, String journalNote) {
        ServerLevel level = player.serverLevel();
        data.incrementEmpathyCount();
        data.addGuilt(-5.0, null);
        data.addAche(-2.5);
        data.addTerror(-6.0);
        data.pauseCorruptionFor(level.getGameTime(), 20L * 120L); // 2-minute Corruption freeze
        if (journalNote != null && !journalNote.isBlank()) {
            data.addJournalNote(journalNote);
        }
        level.sendParticles(ParticleTypes.END_ROD,
                pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                14, 0.45, 0.55, 0.45, 0.015);
        SoundDirector.playSfx(player, ModSounds.SFX_WARM_CHIME.get(), 0.72f, 1.0f);
        StillHereNetworking.sendFakeSubtitle(player, "Warm dust motes drift upward (Corruption hushed)", 0, 0.5, 1, 75);
        StillHereNetworking.syncState(player, data);
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        var state = event.getLevel().getBlockState(event.getPos());
        StillHereSavedData data = StillHereSavedData.get(sp.server);
        MemoryBuffer mem = data.getProfile(sp).getMemoryBuffer();
        if (state.getBlock() instanceof ChestBlock) {
            mem.setFavoriteChestPos(event.getPos());
            data.getMemoryBuffer().setFavoriteChestPos(event.getPos());
        }
        if (state.is(BlockTags.BEDS)) {
            mem.setBedPos(event.getPos());
            mem.setAnchorBasePos(event.getPos());
            data.getMemoryBuffer().setBedPos(event.getPos());
            data.getMemoryBuffer().setAnchorBasePos(event.getPos());
            giveFieldJournalSubtly(sp, data);
        }
        if (event.getLevel().getBlockEntity(event.getPos()) instanceof SignBlockEntity) {
            data.incrementArgSignsRead();
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer sp) {
            StillHereSavedData data = StillHereSavedData.get(sp.server);
            if (data.getPhase() >= 5) return;
            if (event.getEntity() instanceof Wolf) {
                data.addGuilt(9.0, "killed a wolf that was only waiting");
                data.addTerror(8.0);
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
                long now = sp.serverLevel().getGameTime();
                long prev = LAST_PAUSE_TICK.getOrDefault(sp.getUUID(), 0L);
                LAST_PAUSE_TICK.put(sp.getUUID(), now);
                if (now - prev < 20 * 12) {
                    int burst = RAPID_PAUSE_BURST.merge(sp.getUUID(), 1, Integer::sum);
                    if (burst >= 3 && data.getPhase() < 5) {
                        RAPID_PAUSE_BURST.put(sp.getUUID(), 0);
                        data.addTerror(7.0);
                        data.addCling(7.0);
                        data.addGuilt(3.0, "kept spamming ESC while it was speaking");
                        StillHereNetworking.sendViewport(sp, "PAUSING DOESN'T MAKE IT LEAVE.", 0xFFD6D6, 0, 65, 2.5f);
                        SoundDirector.playSfx(sp, ModSounds.SFX_STATIC_SNAP.get(), 0.7f, 0.9f);
                    }
                } else {
                    RAPID_PAUSE_BURST.put(sp.getUUID(), 1);
                }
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
