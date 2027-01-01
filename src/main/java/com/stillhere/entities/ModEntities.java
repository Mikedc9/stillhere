package com.stillhere.entities;

import com.stillhere.StillHereMod;
import com.stillhere.core.SliceHooks;
import com.stillhere.core.StillHereSavedData;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, StillHereMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<OutlineEntity>> OUTLINE =
            ENTITY_TYPES.register("outline", () -> EntityType.Builder.of(OutlineEntity::new, MobCategory.MISC)
                    .sized(0.55F, 2.25F)
                    .clientTrackingRange(96)
                    .build("outline"));

    public static final DeferredHolder<EntityType<?>, EntityType<BlankPlayerEntity>> BLANK_PLAYER =
            ENTITY_TYPES.register("blank_player", () -> EntityType.Builder.of(BlankPlayerEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(96)
                    .build("blank_player"));

    public static final DeferredHolder<EntityType<?>, EntityType<RememberEntity>> REMEMBER =
            ENTITY_TYPES.register("remember", () -> EntityType.Builder.of(RememberEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(96)
                    .build("remember"));

    public static final DeferredHolder<EntityType<?>, EntityType<NullChunkEntity>> NULL_CHUNK =
            ENTITY_TYPES.register("null_chunk", () -> EntityType.Builder.of(NullChunkEntity::new, MobCategory.MISC)
                    .sized(0.95F, 2.2F)
                    .clientTrackingRange(96)
                    .build("null_chunk"));

    public static final DeferredHolder<EntityType<?>, EntityType<OldFriendEntity>> OLD_FRIEND =
            ENTITY_TYPES.register("old_friend", () -> EntityType.Builder.of(OldFriendEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(96)
                    .build("old_friend"));

    public static final DeferredHolder<EntityType<?>, EntityType<TheHostEntity>> THE_HOST =
            ENTITY_TYPES.register("the_host", () -> EntityType.Builder.of(TheHostEntity::new, MobCategory.MISC)
                    .sized(0.9F, 3.0F)
                    .clientTrackingRange(96)
                    .build("the_host"));

    // v1.4.0 — Two Natural Overworld Horror Entities (#7 SEEN & #8 UNSEEN)
    public static final DeferredHolder<EntityType<?>, EntityType<SeenEntity>> SEEN =
            ENTITY_TYPES.register("seen", () -> EntityType.Builder.of(SeenEntity::new, MobCategory.MONSTER)
                    .sized(0.75F, 2.45F)
                    .clientTrackingRange(96)
                    .build("seen"));

    public static final DeferredHolder<EntityType<?>, EntityType<UnseenEntity>> UNSEEN =
            ENTITY_TYPES.register("unseen", () -> EntityType.Builder.of(UnseenEntity::new, MobCategory.MONSTER)
                    .sized(0.75F, 2.60F)
                    .clientTrackingRange(96)
                    .build("unseen"));

    public static void register(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        modBus.addListener(ModEntities::registerAttributes);
        modBus.addListener(ModEntities::registerSpawnPlacements);

        // Bind entity spawner for /stillhere spawn <entity>
        SliceHooks.entitySpawner = ModEntities::spawnByName;
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(OUTLINE.get(), AbstractStillHereEntity.createBaseAttributes().build());
        event.put(BLANK_PLAYER.get(), AbstractStillHereEntity.createBaseAttributes().build());
        event.put(REMEMBER.get(), AbstractStillHereEntity.createBaseAttributes().build());
        event.put(NULL_CHUNK.get(), AbstractStillHereEntity.createBaseAttributes().build());
        event.put(OLD_FRIEND.get(), AbstractStillHereEntity.createBaseAttributes().build());
        event.put(THE_HOST.get(), AbstractStillHereEntity.createBaseAttributes().build());
        event.put(SEEN.get(), SeenEntity.createSeenAttributes().build());
        event.put(UNSEEN.get(), UnseenEntity.createUnseenAttributes().build());
    }

    private static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(SEEN.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SeenEntity::canSpawnSeen, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(UNSEEN.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                UnseenEntity::canSpawnUnseen, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    public static boolean spawnByName(ServerPlayer player, String name) {
        ServerLevel level = player.serverLevel();
        if ("blank_player_stalker".equals(name)) {
            BlankPlayerEntity bp = BLANK_PLAYER.get().create(level);
            if (bp == null) return false;
            net.minecraft.core.BlockPos ahead = com.stillhere.world.SafePlacementHelper.findSafeAhead(player, 46);
            double dist = Math.sqrt(ahead.distToCenterSqr(player.position()));
            if (dist < 30.0) {
                ahead = com.stillhere.world.SafePlacementHelper.findSafeAhead(player, 40);
            }
            net.minecraft.world.phys.Vec3 toPlayer = player.position().subtract(net.minecraft.world.phys.Vec3.atBottomCenterOf(ahead));
            float yaw = (float) (Math.atan2(toPlayer.z, toPlayer.x) * (180.0 / Math.PI)) - 90.0F;
            bp.moveTo(ahead.getX() + 0.5, ahead.getY(), ahead.getZ() + 0.5, yaw, 0.0F);
            bp.setDistantOverworldStalker(true);
            level.addFreshEntity(bp);
            return true;
        }
        int spawnDist = switch (name) {
            case "seen", "unseen", "outline", "blank_player" -> 36;
            case "null_chunk" -> 24;
            default -> 14;
        };
        net.minecraft.core.BlockPos safePos = com.stillhere.world.SafePlacementHelper.findSafeAhead(player, spawnDist);
        AbstractStillHereEntity entity = switch (name) {
            case "outline" -> OUTLINE.get().create(level);
            case "blank_player" -> BLANK_PLAYER.get().create(level);
            case "remember" -> {
                RememberEntity r = REMEMBER.get().create(level);
                if (r != null) {
                    r.loadPlayback(StillHereSavedData.get(player.server).getMemoryBuffer().getMovementSnapshots());
                }
                yield r;
            }
            case "null_chunk" -> NULL_CHUNK.get().create(level);
            case "old_friend" -> OLD_FRIEND.get().create(level);
            case "the_host" -> THE_HOST.get().create(level);
            case "seen" -> SEEN.get().create(level);
            case "unseen" -> UNSEEN.get().create(level);
            default -> null;
        };
        if (entity == null) return false;
        entity.moveTo(safePos.getX() + 0.5, safePos.getY(), safePos.getZ() + 0.5, player.getYRot() + 180.0F, 0.0F);
        level.addFreshEntity(entity);
        return true;
    }

    private ModEntities() {
    }
}
