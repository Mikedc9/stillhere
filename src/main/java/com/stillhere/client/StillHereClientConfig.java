package com.stillhere.client;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

/**
 * Client-only configuration for stillhere (strictly registered on Dist.CLIENT):
 * - enableCustomTitleScreen (default ON)
 * - lastTitleMood (persists quiet reactive Title Screen mood across sessions using standard NeoForge config API)
 */
public final class StillHereClientConfig {
    public enum TitleMood {
        INITIAL,
        MID_HORROR,
        ARCHIVED
    }

    public static final Client CLIENT;
    public static final ModConfigSpec SPEC;

    static {
        Pair<Client, ModConfigSpec> pair = new ModConfigSpec.Builder().configure(Client::new);
        CLIENT = pair.getLeft();
        SPEC = pair.getRight();
    }

    public static final class Client {
        public final ModConfigSpec.BooleanValue enableCustomTitleScreen;
        public final ModConfigSpec.EnumValue<TitleMood> lastTitleMood;

        private Client(ModConfigSpec.Builder builder) {
            builder.comment("Client visual & Title Screen settings for stillhere.").push("client_settings");

            enableCustomTitleScreen = builder
                    .comment("Custom Title Screen (default ON): calm nostalgic dusk/porch backdrop that quietly reacts to your world progress.")
                    .define("enableCustomTitleScreen", true);

            lastTitleMood = builder
                    .comment("Persisted reactive Title Screen mood (automatically updated by gameplay: INITIAL, MID_HORROR, ARCHIVED).")
                    .defineEnum("lastTitleMood", TitleMood.INITIAL);

            builder.pop();
        }
    }

    public static boolean isCustomTitleScreenEnabled() {
        try {
            return CLIENT.enableCustomTitleScreen.get();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static TitleMood getTitleMood() {
        try {
            return CLIENT.lastTitleMood.get();
        } catch (Throwable ignored) {
            return TitleMood.INITIAL;
        }
    }

    public static void setTitleMood(TitleMood mood) {
        try {
            if (CLIENT.lastTitleMood.get() != mood) {
                CLIENT.lastTitleMood.set(mood);
                SPEC.save();
            }
        } catch (Throwable ignored) {
        }
    }

    private StillHereClientConfig() {
    }
}
