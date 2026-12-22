package com.stillhere.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.stillhere.core.SliceHooks;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.memory.ArchiveSandbox;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * Comprehensive dev/testing command suite: /stillhere ...
 * Lets every meter, stage, phase, entity, structure, Whiteout, archive drop, closure, and event (#1-#100) be tested immediately.
 */
public final class StillHereCommands {
    private static final List<String> METER_NAMES = List.of("terror", "ache", "guilt", "cling", "corruption");
    private static final List<String> ENTITY_NAMES = List.of(
            "outline", "blank_player", "remember", "null_chunk", "old_friend", "the_host"
    );
    private static final List<String> STRUCTURE_NAMES = List.of(
            "house_loop", "shallow_basin", "hallway_09", "descent_spiral", "basement_cutout",
            "quiet_grid", "drain_room", "half_crossing", "dock_00"
    );

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("stillhere")
                .requires(src -> src.hasPermission(2))

                // /stillhere status
                .then(Commands.literal("status").executes(ctx -> {
                    StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                            "[stillhere] Phase %d | Stage %d | ClingBand %s | Pace %s | Closure %s%n" +
                            "Meters -> Terror: %.1f | Ache: %.1f | Guilt: %.1f | Cling: %.1f | Corruption: %.1f%%%n" +
                            "Events fired: %d | Whiteouts: %d | Pauses: %d | Quits: %d | MercyTicks: %d",
                            d.getPhase(), d.getCorruptionStage(), d.getClingBand().name(),
                            StillHereConfig.pace().name(), d.getClosureMode().name(),
                            d.getTerror(), d.getAche(), d.getGuilt(), d.getCling(), d.getCorruption(),
                            d.getTriggeredEventCount(), d.getWhiteoutCount(), d.getPauseCount(),
                            d.getQuitAttempts(), d.getMercyWindowTicks()
                    )), false);
                    return 1;
                }))

                // /stillhere meter <name> <0-100>
                .then(Commands.literal("meter")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(METER_NAMES, b))
                                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 100.0))
                                        .executes(ctx -> {
                                            String name = StringArgumentType.getString(ctx, "name").toLowerCase();
                                            double val = DoubleArgumentType.getDouble(ctx, "value");
                                            StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                                            switch (name) {
                                                case "terror" -> d.setTerror(val);
                                                case "ache" -> d.setAche(val);
                                                case "guilt" -> d.setGuilt(val);
                                                case "cling" -> d.setCling(val);
                                                case "corruption" -> d.setCorruption(val);
                                                default -> {
                                                    ctx.getSource().sendFailure(Component.literal("Unknown meter: " + name));
                                                    return 0;
                                                }
                                            }
                                            syncAll(ctx.getSource(), d);
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "[stillhere] Set " + name + " = " + val + " (Stage " + d.getCorruptionStage() + ")"), true);
                                            return 1;
                                        }))))

                // /stillhere stage <0-4>
                .then(Commands.literal("stage")
                        .then(Commands.argument("stage", IntegerArgumentType.integer(0, 4))
                                .executes(ctx -> {
                                    int st = IntegerArgumentType.getInteger(ctx, "stage");
                                    StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                                    d.setCorruptionStage(st);
                                    syncAll(ctx.getSource(), d);
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "[stillhere] Corruption Stage set to " + st + " (" + d.getCorruption() + "%)"), true);
                                    return 1;
                                })))

                // /stillhere phase <0-5>
                .then(Commands.literal("phase")
                        .then(Commands.argument("phase", IntegerArgumentType.integer(0, 5))
                                .executes(ctx -> {
                                    int ph = IntegerArgumentType.getInteger(ctx, "phase");
                                    StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                                    d.setPhase(ph);
                                    syncAll(ctx.getSource(), d);
                                    ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Phase set to " + ph), true);
                                    return 1;
                                })))

                // /stillhere event <1-100>
                .then(Commands.literal("event")
                        .then(Commands.argument("id", IntegerArgumentType.integer(1, 100))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    int id = IntegerArgumentType.getInteger(ctx, "id");
                                    boolean ok = SliceHooks.eventTrigger.trigger(player, id);
                                    if (ok) {
                                        ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Triggered Event #" + id), true);
                                        return 1;
                                    } else {
                                        ctx.getSource().sendFailure(Component.literal("[stillhere] Event #" + id + " failed or is not registered yet."));
                                        return 0;
                                    }
                                })))

                // /stillhere spawn <entity>
                .then(Commands.literal("spawn")
                        .then(Commands.argument("entity", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(ENTITY_NAMES, b))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String id = StringArgumentType.getString(ctx, "entity").toLowerCase();
                                    boolean ok = SliceHooks.entitySpawner.spawn(player, id);
                                    if (ok) {
                                        ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Spawned entity: " + id), true);
                                        return 1;
                                    } else {
                                        ctx.getSource().sendFailure(Component.literal("[stillhere] Unknown/unavailable entity: " + id));
                                        return 0;
                                    }
                                })))

                // /stillhere structure <name>
                .then(Commands.literal("structure")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(STRUCTURE_NAMES, b))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String id = StringArgumentType.getString(ctx, "name").toLowerCase();
                                    BlockPos origin = player.blockPosition().relative(player.getDirection(), 6);
                                    boolean ok = SliceHooks.structureSpawner.spawn(player, id, origin);
                                    if (ok) {
                                        ctx.getSource().sendSuccess(() -> Component.literal(
                                                "[stillhere] Built structure " + id + " at " + origin.toShortString()), true);
                                        return 1;
                                    } else {
                                        ctx.getSource().sendFailure(Component.literal("[stillhere] Unknown/unavailable structure: " + id));
                                        return 0;
                                    }
                                })))

                // /stillhere whiteout [enter|exit]
                .then(Commands.literal("whiteout")
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            boolean ok = SliceHooks.whiteoutHandler.apply(player, true);
                            ctx.getSource().sendSuccess(() -> Component.literal(ok ? "[stillhere] Entered Whiteout (#87)" : "[stillhere] Whiteout unavailable"), true);
                            return ok ? 1 : 0;
                        })
                        .then(Commands.literal("enter").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            boolean ok = SliceHooks.whiteoutHandler.apply(player, true);
                            return ok ? 1 : 0;
                        }))
                        .then(Commands.literal("exit").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            boolean ok = SliceHooks.whiteoutHandler.apply(player, false);
                            return ok ? 1 : 0;
                        })))

                // /stillhere archive [drop|clear]
                .then(Commands.literal("archive")
                        .then(Commands.literal("drop").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                            BlockPos sp = d.getMemoryBuffer().getSpawnPos();
                            int count = ArchiveSandbox.dropLoreArchive(player.getGameProfile().getName(),
                                    sp != null ? sp.getX() : 0, sp != null ? sp.getZ() : 0);
                            d.setArchiveDropped(true);
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "[stillhere] Dropped " + count + " sandboxed ARG files into " + ArchiveSandbox.getArchiveRoot()), true);
                            return 1;
                        }))
                        .then(Commands.literal("clear").executes(ctx -> {
                            int removed = ArchiveSandbox.clearSandbox();
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "[stillhere] Cleared " + removed + " files from stillhere_archive/"), true);
                            return 1;
                        })))

                // /stillhere closure [open|lights_on|archive_stop]
                .then(Commands.literal("closure")
                        .then(Commands.literal("open").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            StillHereNetworking.sendClientUi(player, "CLOSURE_CHOICE", "", 0);
                            return 1;
                        }))
                        .then(Commands.literal("lights_on").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            SliceHooks.closureExecutor.accept(player, StillHereSavedData.ClosureMode.LEAVE_LIGHTS_ON);
                            ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Phase 5 Closure: Leave the Lights On"), true);
                            return 1;
                        }))
                        .then(Commands.literal("archive_stop").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            SliceHooks.closureExecutor.accept(player, StillHereSavedData.ClosureMode.ARCHIVE_AND_STOP);
                            ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Phase 5 Closure: Archive & Stop"), true);
                            return 1;
                        })))

                // /stillhere reset
                .then(Commands.literal("reset").executes(ctx -> {
                    StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                    d.resetAll();
                    syncAll(ctx.getSource(), d);
                    ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Reset all meters, phase, and memory state."), true);
                    return 1;
                }))
        );
    }

    private static void syncAll(CommandSourceStack src, StillHereSavedData d) {
        for (ServerPlayer sp : src.getServer().getPlayerList().getPlayers()) {
            StillHereNetworking.syncState(sp, d);
        }
    }

    private StillHereCommands() {
    }
}
