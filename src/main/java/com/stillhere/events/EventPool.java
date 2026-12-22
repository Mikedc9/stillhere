package com.stillhere.events;

import com.stillhere.core.StillHereSavedData;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;

public enum EventPool {
    A_MICRO_ANOMALY,
    B_NOSTALGIC,
    C_CHAT_UI_FOURTH_WALL,
    D_EXISTENTIAL_CRISIS,
    E_WORLD_GEOMETRY,
    F_AUDIO_ANOMALY,
    G_ACUTE_SNAP,
    H_DONT_LEAVE_ME,
    I_DEEP_NOSTALGIA,
    J_DARK_PSYCH_SNAP,
    K_BROKEN_SCRIPT,
    L_OVERWHELMING_GUILT,
    SIGNATURE_HOOK;

    public record Entry(
            int id,
            String name,
            EventPool pool,
            int minPhase,
            int maxPhase,
            boolean isAcuteSnap,
            long cooldownTicks,
            BiConsumer<ServerPlayer, StillHereSavedData> action
    ) {}
}
