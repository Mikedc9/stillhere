package com.stillhere.client;

import com.stillhere.StillHereMod;
import com.stillhere.core.ModSounds;
import com.stillhere.core.SliceHooks;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Client-side entrypoint for stillhere v1.2.0:
 * - Archive Settings in-game config screen
 * - GeckoLib 4.8.4 entity renderers
 * - Veil 1.2.1 smooth post-processing shader controller (zero stuck shaders!)
 * - Field Journal diegetic screen, audio ducking, direct viewport text, fake subtitles
 * - Pause/Quit hooks with strict One-Trick Quit Bypass
 * - Tailored fog/camera overrides across all 13 custom dimensions
 */
@Mod(value = StillHereMod.MOD_ID, dist = Dist.CLIENT)
public class StillHereClient {
    private static boolean wasFocused = true;
    private static int titleCooldown = 0;
    private static int audioDuckTicks = 0;
    private static ResourceLocation lastDim = null;

    public StillHereClient(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, StillHereClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(StillHereEntityRenderers::register);
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener(
                (ResourceManagerReloadListener) rm -> {
                    ClientHorrorState.movementLockTicks = 0;
                    ClientHorrorState.visualDurationTicks = 0;
                    ClientHorrorState.skyFlipTicks = 0;
                    VeilShaderController.onResourceReload();
                }
        ));

        SliceHooks.clientSyncHandler = ClientHorrorState::applySync;
        SliceHooks.clientViewportHandler = ViewportMessageRenderer::push;
        SliceHooks.clientSubtitleHandler = FakeSubtitleInjector::push;
        SliceHooks.clientUiHandler = StillHereClient::handleUiTrigger;

        NeoForge.EVENT_BUS.register(this);
    }

    private static void handleUiTrigger(StillHereNetworking.TriggerClientUiPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        switch (payload.action()) {
            case "FAKE_QUIT" -> {
                if (StillHereConfig.COMMON.enableQuitInterception.get() && !ClientHorrorState.quitInterceptedOnce) {
                    ClientHorrorState.quitInterceptedOnce = true;
                    mc.setScreen(new FakeQuitScreen(
                            payload.stringArg().isBlank() ? "Saving world... Wait. Listen." : payload.stringArg(),
                            "You don't have to leave yet. The lights are still on."));
                }
            }
            case "FAKE_DISCONNECT" -> mc.setScreen(new FakeDisconnectScreen(
                    payload.stringArg().isBlank() ? "Internal Exception: stillhere.memory.EmptyRoom" : payload.stringArg()));
            case "FAKE_RESPAWN" -> mc.setScreen(new FakeRespawnScreen());
            case "CLOSURE_CREDITS" -> mc.setScreen(new ClosureCreditsScreen());
            case "CLOSURE_CHOICE" -> mc.setScreen(new ClosureChoiceScreen());
            case "SET_TITLE_MOOD" -> {
                try {
                    StillHereClientConfig.setTitleMood(StillHereClientConfig.TitleMood.valueOf(payload.stringArg()));
                } catch (IllegalArgumentException ignored) {}
            }
            case "OPEN_JOURNAL" -> mc.setScreen(new FieldJournalScreen(payload.stringArg()));
            case "WINDOW_TITLE" -> {
                if (!StillHereConfig.isStreamerMode() && mc.getWindow() != null) {
                    GLFW.glfwSetWindowTitle(mc.getWindow().getWindow(), payload.stringArg());
                    titleCooldown = 20 * 25;
                }
            }
            case "DAY1_SNAPSHOT" -> DayOneSnapshotHelper.captureSafely();
            case "DEAD_AIR" -> {
                ClientHorrorState.deadAirTicks = Math.max(40, payload.intArg());
                mc.getSoundManager().stop();
            }
            case "AUDIO_DUCK" -> {
                audioDuckTicks = Math.max(audioDuckTicks, Math.max(20, payload.intArg()));
                mc.getSoundManager().stop(null, SoundSource.MUSIC);
            }
            case "CLEAR_TRANSIENT" -> {
                ClientHorrorState.movementLockTicks = 0;
                ClientHorrorState.visualDurationTicks = 0;
                ClientHorrorState.visualEffectId = 0;
                ClientHorrorState.visualIntensity = 0.0f;
                ClientHorrorState.skyFlipTicks = 0;
            }
            case "FAKE_ACHIEVEMENT" -> {
                ClientHorrorState.fakeAchievementTitle = payload.stringArg().isBlank() ? "Memory Saved" : payload.stringArg();
                ClientHorrorState.fakeAchievementSub = "You didn't leave yet.";
                ClientHorrorState.fakeAchievementTicks = Math.max(80, payload.intArg());
            }
            case "LAST_TIME_COUNTER" -> ClientHorrorState.lastTimeCounterTicks = Math.max(120, payload.intArg());
            case "PLAY_TRACK" -> playTrackByName(mc, payload.stringArg());
            default -> {}
        }
    }

    private static void playTrackByName(Minecraft mc, String track) {
        if (mc.player == null || mc.level == null) return;
        SoundEvent se = switch (track) {
            case "left_on_read" -> ModSounds.TRACK_01_LEFT_ON_READ.get();
            case "july_porch" -> ModSounds.TRACK_02_JULY_PORCH.get();
            case "cedarline_air" -> ModSounds.TRACK_03_CEDARLINE_AIR.get();
            case "tape_04_sunday" -> ModSounds.TRACK_04_TAPE_04_SUNDAY.get();
            case "shallow_echo" -> ModSounds.TRACK_05_SHALLOW_ECHO.get();
            case "hallway_hum" -> ModSounds.TRACK_06_HALLWAY_HUM.get();
            case "nobody_else" -> ModSounds.TRACK_07_NOBODY_ELSE.get();
            case "still_smelting" -> ModSounds.TRACK_08_STILL_SMELTING.get();
            case "memory_leak" -> ModSounds.TRACK_09_MEMORY_LEAK.get();
            case "almost_home" -> ModSounds.TRACK_10_ALMOST_HOME.get();
            case "static_window" -> ModSounds.TRACK_11_STATIC_WINDOW.get();
            case "turn_off_the_lights" -> ModSounds.TRACK_12_TURN_OFF_THE_LIGHTS.get();
            case "porch_dog" -> ModSounds.TRACK_13_PORCH_DOG.get();
            case "under_the_floor" -> ModSounds.TRACK_14_UNDER_THE_FLOOR.get();
            case "flat_sky" -> ModSounds.TRACK_15_FLAT_SKY.get();
            case "cobble_rain" -> ModSounds.TRACK_16_COBBLE_RAIN.get();
            case "someone_watched" -> ModSounds.TRACK_17_SOMEONE_WATCHED.get();
            case "empty_street" -> ModSounds.TRACK_18_EMPTY_STREET.get();
            case "last_heart" -> ModSounds.TRACK_19_LAST_HEART.get();
            case "did_you_mean_to" -> ModSounds.TRACK_20_DID_YOU_MEAN_TO.get();
            case "narrow_buzz" -> ModSounds.TRACK_21_NARROW_BUZZ.get();
            case "black_water" -> ModSounds.TRACK_22_BLACK_WATER.get();
            case "rafters_creak" -> ModSounds.TRACK_23_RAFTERS_CREAK.get();
            case "static_ring" -> ModSounds.TRACK_24_STATIC_RING.get();
            case "summer_ladder" -> ModSounds.TRACK_25_SUMMER_LADDER.get();
            case "last_embers" -> ModSounds.TRACK_26_LAST_EMBERS.get();
            default -> null;
        };
        if (se != null) {
            mc.getSoundManager().stop(null, SoundSource.MUSIC);
            float vol = audioDuckTicks > 0 ? 0.32f : 0.68f;
            mc.level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(), se, SoundSource.MUSIC, vol, 1.0f, false);
        }
    }

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (audioDuckTicks > 0) audioDuckTicks--;

        // Detect dimension changes cleanly so Veil shaders & transient camera locks never leak across worlds
        if (mc.level != null) {
            ResourceLocation curDim = mc.level.dimension().location();
            if (lastDim != null && !lastDim.equals(curDim)) {
                ClientHorrorState.movementLockTicks = 0;
                ClientHorrorState.skyFlipTicks = 0;
            }
            lastDim = curDim;
        } else {
            lastDim = null;
        }

        ClientHorrorState.tick();
        ViewportMessageRenderer.tick();
        FakeSubtitleInjector.tick();
        VeilShaderController.update();

        if (mc.player != null && mc.level != null) {
            boolean focused = mc.isWindowActive();
            if (wasFocused && !focused && ClientHorrorState.phase < 5) {
                StillHereNetworking.sendReportToServer("WINDOW_UNFOCUSED", "", 0);
                if (!StillHereConfig.isStreamerMode() && mc.getWindow() != null) {
                    GLFW.glfwSetWindowTitle(mc.getWindow().getWindow(), "stillhere - don't delete");
                    titleCooldown = 20 * 15;
                }
            }
            wasFocused = focused;

            if (titleCooldown > 0) {
                titleCooldown--;
                if (titleCooldown == 0 && mc.getWindow() != null) {
                    mc.updateTitle();
                }
            }
        }
    }

    @SubscribeEvent
    public void onRenderGuiPost(RenderGuiEvent.Post event) {
        ViewportMessageRenderer.render(event.getGuiGraphics());
        FakeSubtitleInjector.render(event.getGuiGraphics());
    }

    @SubscribeEvent
    public void onTitleScreenInit(ScreenEvent.Init.Post event) {
        TitleScreenHandler.onScreenInit(event);
    }

    @SubscribeEvent
    public void onTitleScreenRenderPre(ScreenEvent.Render.Pre event) {
        TitleScreenHandler.onRenderPre(event);
    }

    @SubscribeEvent
    public void onTitleScreenRenderPost(ScreenEvent.Render.Post event) {
        TitleScreenHandler.onRenderPost(event);
    }

    @SubscribeEvent
    public void onPauseScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof PauseScreen)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || ClientHorrorState.phase >= 5) return;

        StillHereNetworking.sendReportToServer("PAUSE_OPENED", "", 20);

        String quitLabel = switch (ClientHorrorState.clingBand) {
            case POLITE -> null;
            case ANXIOUS -> Component.translatable("stillhere.pause.quit.anxious").getString();
            case DESPERATE -> Component.translatable("stillhere.pause.quit.desperate").getString();
            case CLINGING_PANIC -> Component.translatable("stillhere.pause.quit.panic").getString();
        };

        Button quitTarget = null;
        for (GuiEventListener child : event.getListenersList()) {
            if (child instanceof Button btn) {
                String msg = btn.getMessage().getString();
                if (msg.contains("Save and Quit") || msg.contains("Disconnect")) {
                    quitTarget = btn;
                    if (quitLabel != null) {
                        btn.setMessage(Component.literal(quitLabel));
                    }
                }
            }
        }

        // Strict One-Trick Quit Bypass: ONLY intercept the FIRST Quit attempt at Cling >= 30
        if (quitTarget != null
                && StillHereConfig.COMMON.enableQuitInterception.get()
                && ClientHorrorState.cling >= 30.0f
                && !ClientHorrorState.quitInterceptedOnce) {
            int bx = quitTarget.getX();
            int by = quitTarget.getY();
            int bw = quitTarget.getWidth();
            int bh = quitTarget.getHeight();
            Component label = quitTarget.getMessage();
            event.removeListener(quitTarget);
            event.addListener(Button.builder(label, b -> {
                ClientHorrorState.quitInterceptedOnce = true;
                StillHereNetworking.sendReportToServer("QUIT_ATTEMPTED", "", 1);
                mc.setScreen(new FakeQuitScreen(
                        "Saving chunks... Keeping you warm...",
                        "Click 'Quit Anyway' below to exit cleanly right now."));
            }).bounds(bx, by, bw, bh).build());
        }
    }

    @SubscribeEvent
    public void onPauseScreenRender(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof PauseScreen)) return;
        if (ClientHorrorState.phase >= 5 || ClientHorrorState.cling < 25.0f) return;
        Minecraft mc = Minecraft.getInstance();
        int sec = 10 - (int) ((System.currentTimeMillis() / 1000L) % 9);
        event.getGuiGraphics().drawCenteredString(
                mc.font,
                "don't go... " + sec,
                event.getScreen().width / 2,
                event.getScreen().height - 24,
                0x88CCCCCC
        );
    }

    @SubscribeEvent
    public void onFogDensity(ViewportEvent.RenderFog event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        String dimNs = mc.level.dimension().location().getNamespace();
        String dimPath = mc.level.dimension().location().getPath();
        if (StillHereMod.MOD_ID.equals(dimNs)) {
            switch (dimPath) {
                case "old_house" -> { event.setNearPlaneDistance(3.5F); event.setFarPlaneDistance(19.0F); }
                case "zero_light" -> { event.setNearPlaneDistance(1.2F); event.setFarPlaneDistance(11.5F); }
                case "before_loaded" -> { event.setNearPlaneDistance(8.0F); event.setFarPlaneDistance(36.0F); }
                // 4 Terrifying Jumpscare Dimensions
                case "narrow_hall" -> { event.setNearPlaneDistance(1.5F); event.setFarPlaneDistance(13.0F); }
                case "endless_basement" -> { event.setNearPlaneDistance(1.0F); event.setFarPlaneDistance(9.5F); }
                case "attic" -> { event.setNearPlaneDistance(1.5F); event.setFarPlaneDistance(12.0F); }
                case "static_clearing" -> { event.setNearPlaneDistance(3.0F); event.setFarPlaneDistance(16.0F); }
                // 5 Nostalgic "Remembering the Past" Dimensions
                case "treehouse" -> { event.setNearPlaneDistance(7.0F); event.setFarPlaneDistance(28.0F); }
                case "last_campfire" -> { event.setNearPlaneDistance(4.0F); event.setFarPlaneDistance(21.0F); }
                case "unpacked_bedroom" -> { event.setNearPlaneDistance(5.0F); event.setFarPlaneDistance(22.0F); }
                case "quiet_pier" -> { event.setNearPlaneDistance(6.0F); event.setFarPlaneDistance(32.0F); }
                case "old_swing" -> { event.setNearPlaneDistance(8.0F); event.setFarPlaneDistance(34.0F); }
                // Whiteout (#87)
                default -> { event.setNearPlaneDistance(3.0F); event.setFarPlaneDistance(16.0F); }
            }
            event.setCanceled(true);
        } else if (ClientHorrorState.visualDurationTicks > 0 && ClientHorrorState.visualEffectId == 4) {
            event.setNearPlaneDistance(6.0F);
            event.setFarPlaneDistance(28.0F);
            event.setCanceled(true);
        } else if (ClientHorrorState.corruptionStage >= 3 && ClientHorrorState.phase < 5) {
            float far = ClientHorrorState.corruptionStage >= 4 ? 38.0F : 64.0F;
            event.setNearPlaneDistance(8.0F);
            event.setFarPlaneDistance(far);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onFogColor(ViewportEvent.ComputeFogColor event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        String dimNs = mc.level.dimension().location().getNamespace();
        String dimPath = mc.level.dimension().location().getPath();
        if (StillHereMod.MOD_ID.equals(dimNs)) {
            switch (dimPath) {
                case "old_house" -> { event.setRed(0.57F); event.setGreen(0.55F); event.setBlue(0.53F); }
                case "zero_light" -> { event.setRed(0.02F); event.setGreen(0.02F); event.setBlue(0.03F); }
                case "before_loaded" -> { event.setRed(0.76F); event.setGreen(0.86F); event.setBlue(0.98F); }
                case "narrow_hall" -> { event.setRed(0.07F); event.setGreen(0.08F); event.setBlue(0.09F); }
                case "endless_basement" -> { event.setRed(0.02F); event.setGreen(0.02F); event.setBlue(0.025F); }
                case "attic" -> { event.setRed(0.09F); event.setGreen(0.08F); event.setBlue(0.07F); }
                case "static_clearing" -> { event.setRed(0.24F); event.setGreen(0.18F); event.setBlue(0.19F); }
                case "treehouse" -> { event.setRed(0.94F); event.setGreen(0.83F); event.setBlue(0.62F); }
                case "last_campfire" -> { event.setRed(0.42F); event.setGreen(0.39F); event.setBlue(0.48F); }
                case "unpacked_bedroom" -> { event.setRed(0.92F); event.setGreen(0.81F); event.setBlue(0.64F); }
                case "quiet_pier" -> { event.setRed(0.86F); event.setGreen(0.68F); event.setBlue(0.72F); }
                case "old_swing" -> { event.setRed(0.95F); event.setGreen(0.89F); event.setBlue(0.75F); }
                default -> { event.setRed(0.96F); event.setGreen(0.97F); event.setBlue(0.96F); }
            }
        } else if (ClientHorrorState.visualDurationTicks > 0 && ClientHorrorState.visualEffectId == 4) {
            event.setRed(0.953F);
            event.setGreen(0.937F);
            event.setBlue(0.894F);
        } else if (ClientHorrorState.phase >= 5) {
            event.setRed(0.94F);
            event.setGreen(0.89F);
            event.setBlue(0.80F);
        } else if (ClientHorrorState.corruptionStage >= 4) {
            event.setRed(0.55F);
            event.setGreen(0.54F);
            event.setBlue(0.60F);
        }
    }

    @SubscribeEvent
    public void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (ClientHorrorState.skyFlipTicks > 0) {
            event.setRoll(180.0F);
        } else if (ClientHorrorState.movementLockTicks > 0) {
            double t = System.nanoTime() * 1e-8;
            event.setRoll((float) (Math.sin(t * 2.7) * 2.2));
            event.setPitch(event.getPitch() + (float) (Math.cos(t * 3.1) * 0.9));
        }
    }

    @SubscribeEvent
    public void onItemTooltip(ItemTooltipEvent event) {
        if (ClientHorrorState.phase >= 5) return;
        if (ClientHorrorState.corruptionStage < 2 && ClientHorrorState.guilt < 35.0f) return;
        int hash = Math.abs(event.getItemStack().getItem().hashCode());
        if (hash % 7 == 0) {
            String key = ClientHorrorState.guilt >= 50.0f
                    ? "tooltip.stillhere.guilt_item.high"
                    : "tooltip.stillhere.guilt_item.low";
            event.getToolTip().add(Component.translatable(key).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
    }

    @SubscribeEvent
    public void onClientClone(ClientPlayerNetworkEvent.Clone event) {
        // Zero stuck Veil shaders after death/respawn!
        ClientHorrorState.movementLockTicks = 0;
        ClientHorrorState.visualDurationTicks = 0;
        ClientHorrorState.visualEffectId = 0;
        ClientHorrorState.visualIntensity = 0.0f;
        ClientHorrorState.skyFlipTicks = 0;
        VeilShaderController.disableSafely();
    }

    @SubscribeEvent
    public void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        // Persist reactive Title Screen mood across sessions cleanly!
        if (ClientHorrorState.closureMode == com.stillhere.core.StillHereSavedData.ClosureMode.ARCHIVE_AND_STOP) {
            StillHereClientConfig.setTitleMood(StillHereClientConfig.TitleMood.ARCHIVED);
        } else if (ClientHorrorState.phase >= 3 && ClientHorrorState.phase < 5) {
            StillHereClientConfig.setTitleMood(StillHereClientConfig.TitleMood.MID_HORROR);
        }
        TitleScreenHandler.resetAudioFlag();
        ClientHorrorState.resetOnDisconnect();
        ViewportMessageRenderer.clear();
        FakeSubtitleInjector.clear();
        VeilShaderController.disableSafely();
        lastDim = null;
        audioDuckTicks = 0;
    }
}
