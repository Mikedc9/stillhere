package com.stillhere.core;

import com.mojang.serialization.Codec;
import com.stillhere.StillHereMod;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * NeoForge 1.21.1 Data Attachments for v1.5.0:
 * - CORRUPTED_ANIMAL: persists hit-triggered corrupted passive animals across world reloads and syncs to clients.
 * - STARE_FOLLOW_TICKS: syncs eerie passive animal StareFollow state to clients.
 */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, StillHereMod.MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> CORRUPTED_ANIMAL =
            ATTACHMENT_TYPES.register("corrupted_animal", () ->
                    AttachmentType.builder(() -> false)
                            .serialize(Codec.BOOL)
                            .sync(ByteBufCodecs.BOOL)
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> STARE_FOLLOW_TICKS =
            ATTACHMENT_TYPES.register("stare_follow_ticks", () ->
                    AttachmentType.builder(() -> 0)
                            .sync(ByteBufCodecs.VAR_INT)
                            .build());

    public static void register(IEventBus modBus) {
        ATTACHMENT_TYPES.register(modBus);
    }

    private ModAttachments() {
    }
}
