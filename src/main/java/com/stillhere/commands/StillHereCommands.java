package com.stillhere.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.stillhere.audio.SoundDirector;
import com.stillhere.core.LethalityEngine;
import com.stillhere.core.ModBlocks;
import com.stillhere.core.ModItems;
import com.stillhere.core.SliceHooks;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.items.FieldJournalItem;
import com.stillhere.memory.ArchiveSandbox;
import com.stillhere.world.CorruptionEngine;
import com.stillhere.world.DimensionEventController;
import com.stillhere.world.SafePlacementHelper;
import com.stillhere.world.WhiteoutController;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Comprehensive v1.5.0 dev/testing command suite: /stillhere ...
 * Supports all 144 events (incl. Sleep Events #138-#144), 13 teleport dimensions, 26 structures,
 * 8 entities + blank_player_stalker, passive/corrupted animal testing, dynamic entity fog controls,
 * remastered full-screen entity jumpscare previews, 12 glitched blocks, 21 Corruption features + Stages 0-4,
 * 26 OST tracks, Field Journal, and Lethality controls.
 */
public final class StillHereCommands {
    private static final List<String> METER_NAMES = List.of("terror", "ache", "guilt", "cling", "corruption");
    private static final List<String> ENTITY_NAMES = List.of(
            "outline", "blank_player", "remember", "null_chunk", "old_friend", "the_host", "seen", "unseen"
    );
    private static final List<String> SPAWN_ENTITY_NAMES = List.of(
            "outline", "blank_player", "blank_player_stalker", "remember", "null_chunk", "old_friend", "the_host", "seen", "unseen"
    );
    private static final List<String> STRUCTURE_NAMES = List.of(
            "house_loop", "shallow_basin", "hallway_09", "descent_spiral", "basement_cutout",
            "quiet_grid", "drain_room", "half_crossing", "dock_00",
            "old_cobble_tower", "abandoned_minecart_line", "empty_classroom", "floating_dirt_hut",
            "empty_sandstone_hall", "one_street_town", "overgrown_greenhouse", "flooded_cellar_well",
            "broken_bridge_archive", "the_forgotten_dockhouse", "memory_mailbox_row",
            "old_server_spawn_platform", "the_unfinished_fence_farm", "hollow_lighthouse",
            "childhood_bunker", "corrupted_player_echo", "abandoned_player_base"
    );
    private static final List<String> TELEPORT_NAMES = List.of(
            "whiteout", "old_house", "zero_light", "before_loaded",
            "narrow_hall", "endless_basement", "attic", "static_clearing", "the_below",
            "treehouse", "last_campfire", "unpacked_bedroom", "quiet_pier", "old_swing",
            "exit"
    );
    private static final List<String> TRACK_NAMES = List.of(
            "left_on_read", "july_porch", "cedarline_air", "tape_04_sunday",
            "shallow_echo", "hallway_hum", "nobody_else", "still_smelting",
            "memory_leak", "almost_home", "static_window", "turn_off_the_lights",
            "porch_dog", "under_the_floor", "flat_sky", "cobble_rain",
            "someone_watched", "empty_street", "last_heart", "did_you_mean_to",
            "narrow_buzz", "black_water", "rafters_creak", "static_ring",
            "summer_ladder", "last_embers"
    );

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        List<String> trackSuggestions = new ArrayList<>(TRACK_NAMES);
        for (int i = 1; i <= TRACK_NAMES.size(); i++) trackSuggestions.add("track_" + i);

        dispatcher.register(Commands.literal("stillhere")
                .requires(src -> src.hasPermission(2))

                // /stillhere status
                .then(Commands.literal("status").executes(ctx -> {
                    StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                    long mercyRem = LethalityEngine.getRemainingMercySeconds(ctx.getSource().getLevel(), d);
                    String lethalMode = switch (d.getLethalOverrideMode()) {
                        case 1 -> "FORCED";
                        case -1 -> "OFF (override)";
                        default -> StillHereConfig.COMMON.allowLethalEvents.get() ? "ON" : "OFF (config)";
                    };
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                            "[stillhere v1.7.0] Phase %d | Stage %d | ClingBand %s | Pace %s | Closure %s%n" +
                            "Meters -> Terror: %.1f | Ache: %.1f | Guilt: %.1f | Cling: %.1f | Corruption: %.1f%%%n" +
                            "Events fired: %d/145 | Structures: %d/26 | Realms: %d/14 | Empathy: %d%n" +
                            "Lethality: %s | InvMode: %s | Post-Death Mercy remaining: %ds",
                            d.getPhase(), d.getCorruptionStage(), d.getClingBand().name(),
                            StillHereConfig.pace().name(), d.getClosureMode().name(),
                            d.getTerror(), d.getAche(), d.getGuilt(), d.getCling(), d.getCorruption(),
                            d.getTriggeredEventCount(), d.getDiscoveredStructures().size(),
                            d.getVisitedRealms().size(), d.getEmpathyCount(),
                            lethalMode, StillHereConfig.COMMON.deathInventoryMode.get().name(), mercyRem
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
                                .executes(ctx -> setCorruptionStage(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "stage")))))

                // /stillhere corruption <stage <0..4> | spawn <feature>>
                .then(Commands.literal("corruption")
                        .then(Commands.literal("stage")
                                .then(Commands.argument("stage", IntegerArgumentType.integer(0, 4))
                                        .executes(ctx -> setCorruptionStage(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "stage")))))
                        .then(Commands.literal("spawn")
                                .then(Commands.argument("feature", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(CorruptionEngine.FEATURE_TYPES, b))
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            String feat = StringArgumentType.getString(ctx, "feature").toLowerCase();
                                            boolean ok = CorruptionEngine.spawnFeature(player, feat);
                                            if (ok) {
                                                ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Spawned corruption feature: " + feat), true);
                                                return 1;
                                            }
                                            ctx.getSource().sendFailure(Component.literal("[stillhere] Unknown corruption feature: " + feat));
                                            return 0;
                                        }))))

                // /stillhere block <glitch_block_id>
                .then(Commands.literal("block")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(ModBlocks.allGlitchBlocks().keySet(), b))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String id = StringArgumentType.getString(ctx, "id").toLowerCase();
                                    Map<String, DeferredBlock<Block>> all = ModBlocks.allGlitchBlocks();
                                    DeferredBlock<Block> holder = all.get(id);
                                    if (holder == null) {
                                        ctx.getSource().sendFailure(Component.literal("[stillhere] Unknown glitched block: " + id));
                                        return 0;
                                    }
                                    ItemStack stack = new ItemStack(holder.get().asItem(), 16);
                                    if (!player.getInventory().add(stack)) player.drop(stack, false);
                                    BlockPos ahead = SafePlacementHelper.findSafeAhead(player, 3);
                                    player.serverLevel().setBlock(ahead, holder.get().defaultBlockState(), 3);
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "[stillhere] Placed & gave 16x stillhere:" + id + " at " + ahead.toShortString()), true);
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

                // /stillhere event <1-145> & /stillhere force <1-145>
                .then(Commands.literal("event")
                        .then(Commands.argument("id", IntegerArgumentType.integer(1, 145))
                                .executes(ctx -> runEvent(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "id")))))
                .then(Commands.literal("force")
                        .then(Commands.argument("id", IntegerArgumentType.integer(1, 145))
                                .executes(ctx -> runEvent(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "id")))))

                // /stillhere teleport <all 14 realms | exit>
                .then(Commands.literal("teleport")
                        .then(Commands.argument("dest", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(TELEPORT_NAMES, b))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String dest = StringArgumentType.getString(ctx, "dest").toLowerCase();
                                    boolean ok = switch (dest) {
                                        case "whiteout" -> WhiteoutController.enterWhiteout(player);
                                        case "old_house" -> DimensionEventController.enterOldHouse(player);
                                        case "zero_light" -> DimensionEventController.enterZeroLight(player);
                                        case "before_loaded" -> DimensionEventController.enterBeforeLoaded(player);
                                        case "narrow_hall" -> DimensionEventController.enterNarrowHall(player);
                                        case "endless_basement" -> DimensionEventController.enterEndlessBasement(player);
                                        case "attic" -> DimensionEventController.enterAttic(player);
                                        case "static_clearing" -> DimensionEventController.enterStaticClearing(player);
                                        case "the_below" -> DimensionEventController.enterTheBelow(player);
                                        case "treehouse" -> DimensionEventController.enterTreehouse(player);
                                        case "last_campfire" -> DimensionEventController.enterLastCampfire(player);
                                        case "unpacked_bedroom" -> DimensionEventController.enterUnpackedBedroom(player);
                                        case "quiet_pier" -> DimensionEventController.enterQuietPier(player);
                                        case "old_swing" -> DimensionEventController.enterOldSwing(player);
                                        case "exit" -> DimensionEventController.returnToOrigin(player, false);
                                        default -> false;
                                    };
                                    if (ok) {
                                        ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Teleported -> " + dest), true);
                                        return 1;
                                    }
                                    ctx.getSource().sendFailure(Component.literal("[stillhere] Unknown/unavailable teleport target: " + dest));
                                    return 0;
                                })))

                // /stillhere music <track> and /stillhere play <track|track_1..track_26>
                .then(Commands.literal("music")
                        .then(Commands.argument("track", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(trackSuggestions, b))
                                .executes(ctx -> playTrackCmd(ctx.getSource(), StringArgumentType.getString(ctx, "track")))))
                .then(Commands.literal("play")
                        .then(Commands.argument("track", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(trackSuggestions, b))
                                .executes(ctx -> playTrackCmd(ctx.getSource(), StringArgumentType.getString(ctx, "track")))))

                // /stillhere journal [open|give|status|reset]
                .then(Commands.literal("journal")
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            StillHereSavedData d = StillHereSavedData.get(p.server);
                            StillHereNetworking.sendClientUi(p, "OPEN_JOURNAL", FieldJournalItem.buildDiegeticJournalText(d), 0);
                            return 1;
                        })
                        .then(Commands.literal("open").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            StillHereSavedData d = StillHereSavedData.get(p.server);
                            StillHereNetworking.sendClientUi(p, "OPEN_JOURNAL", FieldJournalItem.buildDiegeticJournalText(d), 0);
                            return 1;
                        }))
                        .then(Commands.literal("give").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            ItemStack st = new ItemStack(ModItems.FIELD_JOURNAL.get());
                            if (!p.getInventory().add(st)) p.drop(st, false);
                            ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Gave Field Journal."), true);
                            return 1;
                        }))
                        .then(Commands.literal("status").executes(ctx -> {
                            StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                                    "[stillhere] Journal -> Structures: %d/26 | Realms: %d/14 | Notes: %d | Empathy: %d",
                                    d.getDiscoveredStructures().size(), d.getVisitedRealms().size(),
                                    d.getJournalNotes().size(), d.getEmpathyCount())), false);
                            return 1;
                        }))
                        .then(Commands.literal("reset").executes(ctx -> {
                            StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                            d.resetJournal();
                            ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Reset Field Journal discoveries and notes."), true);
                            return 1;
                        })))

                // /stillhere lethal <force|status|off|normal>
                .then(Commands.literal("lethal")
                        .then(Commands.literal("force").executes(ctx -> {
                            StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                            d.setLethalOverrideMode(1);
                            ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Lethal mode -> FORCE (next eligible catch kills unconditionally)"), true);
                            return 1;
                        }))
                        .then(Commands.literal("off").executes(ctx -> {
                            StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                            d.setLethalOverrideMode(-1);
                            ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Lethal mode -> OFF (all damage strictly non-lethal)"), true);
                            return 1;
                        }))
                        .then(Commands.literal("normal").executes(ctx -> {
                            StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                            d.setLethalOverrideMode(0);
                            ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Lethal mode -> NORMAL (conditional 15-30%+ roll + 20m mercy)"), true);
                            return 1;
                        }))
                        .then(Commands.literal("status").executes(ctx -> {
                            StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                            long rem = LethalityEngine.getRemainingMercySeconds(ctx.getSource().getLevel(), d);
                            String mode = d.getLethalOverrideMode() == 1 ? "FORCE" : (d.getLethalOverrideMode() == -1 ? "OFF" : "NORMAL");
                            ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                                    "[stillhere] Lethal Config: %s | Override: %s | InvMode: %s | Post-Death Mercy: %ds (%dm %ds) | EntityAttacks: %d",
                                    StillHereConfig.COMMON.allowLethalEvents.get(), mode,
                                    StillHereConfig.COMMON.deathInventoryMode.get().name(),
                                    rem, rem / 60, rem % 60, d.getEntityAttackCount()
                            )), false);
                            return 1;
                        })))

                // /stillhere entity unseen <status|reset>
                .then(Commands.literal("entity")
                        .then(Commands.literal("unseen")
                                .then(Commands.literal("status").executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    StillHereSavedData d = StillHereSavedData.get(player.server);
                                    int count = d.getProfile(player).getUnseenEncounterCount();
                                    float nextDmg = com.stillhere.entities.UnseenEntity.computeUnseenDamage(count + 1);
                                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                                            "[stillhere] UNSEEN encounters for %s: %d | Next hit damage: %.1f HP (%.1f hearts)",
                                            player.getGameProfile().getName(), count, nextDmg, nextDmg / 2.0f)), false);
                                    return 1;
                                }))
                                .then(Commands.literal("reset").executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    StillHereSavedData d = StillHereSavedData.get(player.server);
                                    d.getProfile(player).resetUnseenEncounterCount();
                                    d.setDirty();
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "[stillhere] Reset UNSEEN encounter counter for " + player.getGameProfile().getName() + " to 0."), true);
                                    return 1;
                                }))))

                // /stillhere jumpscare <entity_name> (preview remastered loud horror audio + visuals!)
                .then(Commands.literal("jumpscare")
                        .then(Commands.argument("entity", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(ENTITY_NAMES, b))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String ent = StringArgumentType.getString(ctx, "entity").toLowerCase();
                                    StillHereNetworking.sendClientUi(player, "ENTITY_JUMPSCARE", ent, 18);
                                    SoundDirector.playJumpscareSignature(player, ent);
                                    ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Triggered remastered jumpscare preview: " + ent), true);
                                    return 1;
                                })))

                // /stillhere animal <stare|corrupt>
                .then(Commands.literal("animal")
                        .then(Commands.literal("stare").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            var res = com.stillhere.events.PassiveAnimalHorrorManager.forceNearestAnimalStare(player);
                            if (res.isPresent()) {
                                ctx.getSource().sendSuccess(() -> Component.literal(
                                        "[stillhere] Forced StareFollow on nearest " + res.get() + " (non-hostile, 0 dmg)."), true);
                                return 1;
                            }
                            ctx.getSource().sendFailure(Component.literal(
                                    "[stillhere] No eligible passive land animal found within 28 blocks."));
                            return 0;
                        }))
                        .then(Commands.literal("corrupt").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            var res = com.stillhere.events.PassiveAnimalHorrorManager.forceNearestAnimalCorrupt(player);
                            if (res.isPresent()) {
                                ctx.getSource().sendSuccess(() -> Component.literal(
                                        "[stillhere] Converted nearest " + res.get() + " into a Corrupted Animal!"), true);
                                return 1;
                            }
                            ctx.getSource().sendFailure(Component.literal(
                                    "[stillhere] No eligible passive land animal found within 28 blocks."));
                            return 0;
                        })))

                // /stillhere fog <status|test|clear>
                .then(Commands.literal("fog")
                        .then(Commands.literal("status").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            int nearby = player.serverLevel().getEntitiesOfClass(
                                    com.stillhere.entities.AbstractStillHereEntity.class,
                                    player.getBoundingBox().inflate(10.0)).size();
                            StillHereNetworking.sendClientUi(player, "FOG_STATUS", "", 0);
                            ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                                    "[stillhere] Dynamic Entity Fog enabled: %s | Active horror entities within 10b: %d",
                                    StillHereConfig.COMMON.enableDynamicEntityFog.get(), nearby)), false);
                            return 1;
                        }))
                        .then(Commands.literal("test").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            StillHereNetworking.sendClientUi(player, "FOG_TEST", "", 20 * 25);
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "[stillhere] Rolling in dynamic entity-proximity fog test for 25s (run /stillhere fog clear to reset)."), true);
                            return 1;
                        }))
                        .then(Commands.literal("clear").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            StillHereNetworking.sendClientUi(player, "FOG_CLEAR", "", 0);
                            ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Cleared dynamic entity-proximity fog."), true);
                            return 1;
                        })))

                // /stillhere spawn <entity>
                .then(Commands.literal("spawn")
                        .then(Commands.argument("entity", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(SPAWN_ENTITY_NAMES, b))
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

                // /stillhere structure <name> (all 25 structures!)
                .then(Commands.literal("structure")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(STRUCTURE_NAMES, b))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String id = StringArgumentType.getString(ctx, "name").toLowerCase();
                                    BlockPos origin = SafePlacementHelper.findSafeAhead(player, 8);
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
                        .then(Commands.literal("enter").executes(ctx -> SliceHooks.whiteoutHandler.apply(ctx.getSource().getPlayerOrException(), true) ? 1 : 0))
                        .then(Commands.literal("exit").executes(ctx -> SliceHooks.whiteoutHandler.apply(ctx.getSource().getPlayerOrException(), false) ? 1 : 0)))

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

                // /stillhere closure [open|credits|lights_on|archive_stop]
                .then(Commands.literal("closure")
                        .then(Commands.literal("open").executes(ctx -> {
                            StillHereNetworking.sendClientUi(ctx.getSource().getPlayerOrException(), "CLOSURE_CREDITS", "", 0);
                            return 1;
                        }))
                        .then(Commands.literal("credits").executes(ctx -> {
                            StillHereNetworking.sendClientUi(ctx.getSource().getPlayerOrException(), "CLOSURE_CREDITS", "", 0);
                            return 1;
                        }))
                        .then(Commands.literal("lights_on").executes(ctx -> {
                            SliceHooks.closureExecutor.accept(ctx.getSource().getPlayerOrException(), StillHereSavedData.ClosureMode.LEAVE_LIGHTS_ON);
                            ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Phase 5 Closure: Leave the Lights On"), true);
                            return 1;
                        }))
                        .then(Commands.literal("archive_stop").executes(ctx -> {
                            SliceHooks.closureExecutor.accept(ctx.getSource().getPlayerOrException(), StillHereSavedData.ClosureMode.ARCHIVE_AND_STOP);
                            ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Phase 5 Closure: Archive & Stop"), true);
                            return 1;
                        })))

                // /stillhere reset
                .then(Commands.literal("reset").executes(ctx -> {
                    StillHereSavedData d = StillHereSavedData.get(ctx.getSource().getServer());
                    d.resetAll();
                    syncAll(ctx.getSource(), d);
                    ctx.getSource().sendSuccess(() -> Component.literal("[stillhere] Reset all meters, phase, journal, and memory state."), true);
                    return 1;
                }))
        );
    }

    private static int setCorruptionStage(CommandSourceStack src, int st) {
        StillHereSavedData d = StillHereSavedData.get(src.getServer());
        d.setCorruptionStage(st);
        syncAll(src, d);
        src.sendSuccess(() -> Component.literal(
                "[stillhere] Corruption Stage set to " + st + " (" + d.getCorruption() + "%)"), true);
        return 1;
    }

    private static int playTrackCmd(CommandSourceStack src, String raw) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        String key = raw.toLowerCase();
        if (key.startsWith("track_")) {
            try {
                int idx = Integer.parseInt(key.substring(6)) - 1;
                if (idx >= 0 && idx < TRACK_NAMES.size()) key = TRACK_NAMES.get(idx);
            } catch (NumberFormatException ignored) {
            }
        }
        if (!TRACK_NAMES.contains(key)) {
            src.sendFailure(Component.literal("[stillhere] Unknown track: " + raw));
            return 0;
        }
        String finalKey = key;
        SoundDirector.playTrack(player, finalKey);
        src.sendSuccess(() -> Component.literal("[stillhere] Playing track: " + finalKey), true);
        return 1;
    }

    private static int runEvent(CommandSourceStack src, int id) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        boolean ok = SliceHooks.eventTrigger.trigger(player, id);
        if (ok) {
            src.sendSuccess(() -> Component.literal("[stillhere] Triggered Event #" + id), true);
            return 1;
        } else {
            src.sendFailure(Component.literal("[stillhere] Event #" + id + " failed or is not registered yet."));
            return 0;
        }
    }

    private static void syncAll(CommandSourceStack src, StillHereSavedData d) {
        for (ServerPlayer sp : src.getServer().getPlayerList().getPlayers()) {
            StillHereNetworking.syncState(sp, d);
        }
    }

    private StillHereCommands() {
    }
}
