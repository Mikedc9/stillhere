package com.stillhere.core;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * Clean cross-slice dispatch hooks so Slice 1 commands & engine remain decoupled
 * while Slices 2-5 register entities, client UI, structures, Whiteout, and all 100 events.
 */
public final class SliceHooks {
    @FunctionalInterface
    public interface EventTrigger {
        boolean trigger(ServerPlayer player, int eventId);
    }

    @FunctionalInterface
    public interface StructureSpawner {
        boolean spawn(ServerPlayer player, String structureId, BlockPos origin);
    }

    @FunctionalInterface
    public interface EntitySpawner {
        boolean spawn(ServerPlayer player, String entityId);
    }

    @FunctionalInterface
    public interface ServerWorldTicker {
        void tick(ServerLevel level, ServerPlayer player, StillHereSavedData data);
    }

    // Registered by Slice 2
    public static EntitySpawner entitySpawner = (p, id) -> false;

    // Registered by Slice 3 (client side)
    public static Consumer<StillHereNetworking.SyncHorrorStatePayload> clientSyncHandler = p -> {};
    public static Consumer<StillHereNetworking.ViewportMessagePayload> clientViewportHandler = p -> {};
    public static Consumer<StillHereNetworking.FakeSubtitlePayload> clientSubtitleHandler = p -> {};
    public static Consumer<StillHereNetworking.TriggerClientUiPayload> clientUiHandler = p -> {};

    // Registered by Slice 4
    public static StructureSpawner structureSpawner = (p, id, pos) -> false;
    public static BiFunction<ServerPlayer, Boolean, Boolean> whiteoutHandler = (p, enter) -> false;
    public static ServerWorldTicker worldSliceTicker = (lvl, p, data) -> {};

    // Registered by Slice 5
    public static EventTrigger eventTrigger = (p, id) -> false;
    public static ServerWorldTicker eventDirectorTicker = (lvl, p, data) -> {};
    public static BiConsumer<ServerPlayer, StillHereSavedData.ClosureMode> closureExecutor = (p, mode) -> {
        StillHereSavedData data = StillHereSavedData.get(p.server);
        data.setClosureMode(mode);
        StillHereNetworking.syncState(p, data);
    };

    private SliceHooks() {
    }
}
