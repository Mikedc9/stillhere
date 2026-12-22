package com.stillhere.entities;

import com.stillhere.StillHereMod;
import com.stillhere.core.SliceHooks;
import com.stillhere.core.StillHereSavedData;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, StillHereMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<OutlineEntity>> OUTLINE =
            ENTITY_TYPES.register("outline", () -> EntityType.Builder.of(OutlineEntity::new, MobCategory.MISC)
                    .sized(0.55F, 2.25F)
                    .clientTrackingRange(64)
                    .build("outline"));

    public static final DeferredHolder<EntityType<?>, EntityType<BlankPlayerEntity>> BLANK_PLAYER =
            ENTITY_TYPES.register("blank_player", () -> EntityType.Builder.of(BlankPlayerEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(64)
                    .build("blank_player"));

    public static final DeferredHolder<EntityType<?>, EntityType<RememberEntity>> REMEMBER =
            ENTITY_TYPES.register("remember", () -> EntityType.Builder.of(RememberEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(64)
                    .build("remember"));

    public static final DeferredHolder<EntityType<?>, EntityType<NullChunkEntity>> NULL_CHUNK =
            ENTITY_TYPES.register("null_chunk", () -> EntityType.Builder.of(NullChunkEntity::new, MobCategory.MISC)
                    .sized(0.95F, 2.2F)
                    .clientTrackingRange(64)
                    .build("null_chunk"));

    public static final DeferredHolder<EntityType<?>, EntityType<OldFriendEntity>> OLD_FRIEND =
            ENTITY_TYPES.register("old_friend", () -> EntityType.Builder.of(OldFriendEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(64)
                    .build("old_friend"));

    public static final DeferredHolder<EntityType<?>, EntityType<TheHostEntity>> THE_HOST =
            ENTITY_TYPES.register("the_host", () -> EntityType.Builder.of(TheHostEntity::new, MobCategory.MISC)
                    .sized(0.9F, 3.0F)
                    .clientTrackingRange(96)
                    .build("the_host"));

    public static void register(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        modBus.addListener(ModEntities::registerAttributes);

        // Bind Slice 2 entity spawner for /stillhere spawn <entity>
        SliceHooks.entitySpawner = ModEntities::spawnByName;
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(OUTLINE.get(), AbstractStillHereEntity.createBaseAttributes().build());
        event.put(BLANK_PLAYER.get(), AbstractStillHereEntity.createBaseAttributes().build());
        event.put(REMEMBER.get(), AbstractStillHereEntity.createBaseAttributes().build());
        event.put(NULL_CHUNK.get(), AbstractStillHereEntity.createBaseAttributes().build());
        event.put(OLD_FRIEND.get(), AbstractStillHereEntity.createBaseAttributes().build());
        event.put(THE_HOST.get(), AbstractStillHereEntity.createBaseAttributes().build());
    }

    public static boolean spawnByName(ServerPlayer player, String name) {
        ServerLevel level = player.serverLevel();
        Vec3 ahead = player.position().add(player.getLookAngle().multiply(1, 0, 1).normalize().scale(7.0));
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
            default -> null;
        };
        if (entity == null) return false;
        entity.moveTo(ahead.x, player.getY(), ahead.z, player.getYRot() + 180.0F, 0.0F);
        level.addFreshEntity(entity);
        return true;
    }

    private ModEntities() {
    }
}
