package com.stillhere.client;

import com.stillhere.StillHereMod;
import com.stillhere.core.ModSounds;
import com.stillhere.core.SliceHooks;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Client-side entrypoint for stillhere:
 * - Archive Settings in-game config screen
 * - GeckoLib 4.8.4 entity renderers
 * - Veil 1.2.1 post-processing shader controller
 * - Direct viewport text, fake subtitles, Pause/Quit hooks with One-Trick Quit Bypass
 * - Fog/camera overrides, guilt tooltips, window title whispers, and Day 1 snapshot capture
 */
@Mod(value = StillHereMod.MOD_ID, dist = Dist.CLIENT)
public class StillHereClient {
    private static boolean wasFocused = true;
    private static int titleCooldown = 0;

    public StillHereClient(IEventBus modBus, ModContainer container) {
        // In-game Archive Settings screen via Mods -> stillhere -> Config
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        // Register all 6 GeckoLib entity renderers
        modBus.addListener(StillHereEntityRenderers::register);

        // Bind Slice 3 client packet handlers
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
            case "CLOSURE_CHOICE" -> mc.setScreen(new ClosureChoiceScreen());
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
        if (mc.player == null) return;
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
            default -> null;
        };
        if (se != null && mc.level != null) {
            mc.level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(), se, SoundSource.MUSIC, 0.7f, 1.0f, false);
        }
    }

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientHorrorState.tick();
        ViewportMessageRenderer.tick();
        FakeSubtitleInjector.tick();
        VeilShaderController.update();

        if (mc.player != null && mc.level != null) {
            // Alt-tab / window focus check (Event #62)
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
    public void onPauseScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof PauseScreen)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || ClientHorrorState.phase >= 5) return;

        StillHereNetworking.sendReportToServer("PAUSE_OPENED", "", 20);

        // Dynamically rewrite the Save & Quit / Disconnect button based on ClingBand
        String quitLabel = switch (ClientHorrorState.clingBand) {
            case POLITE -> null;
            case ANXIOUS -> "Leave Me Here?";
            case DESPERATE -> "Leave Him Sitting";
            case CLINGING_PANIC -> "DON'T CLOSE THE WINDOW";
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
        // Event #63 Unfinished Countdown behind pause menu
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
                case "old_house" -> {
                    // Thick warm-gray twilight dusk fog (~16-20 blocks visibility)
                    event.setNearPlaneDistance(3.5F);
                    event.setFarPlaneDistance(19.0F);
                    event.setCanceled(true);
                }
                case "zero_light" -> {
                    // Suffocating pitch-black subterranean maze fog
                    event.setNearPlaneDistance(1.2F);
                    event.setFarPlaneDistance(11.5F);
                    event.setCanceled(true);
                }
                case "before_loaded" -> {
                    // High-altitude milky-blue Alpha void fog
                    event.setNearPlaneDistance(8.0F);
                    event.setFarPlaneDistance(36.0F);
                    event.setCanceled(true);
                }
                default -> {
                    // Dense 14-18 block pure-white milky Beta fog (whiteout)
                    event.setNearPlaneDistance(3.0F);
                    event.setFarPlaneDistance(16.0F);
                    event.setCanceled(true);
                }
            }
        } else if (ClientHorrorState.visualDurationTicks > 0 && ClientHorrorState.visualEffectId == 4) {
            // Event #39 Vanishing Horizon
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
                case "old_house" -> {
                    event.setRed(0.57F);
                    event.setGreen(0.55F);
                    event.setBlue(0.53F);
                }
                case "zero_light" -> {
                    event.setRed(0.02F);
                    event.setGreen(0.02F);
                    event.setBlue(0.03F);
                }
                case "before_loaded" -> {
                    event.setRed(0.76F);
                    event.setGreen(0.86F);
                    event.setBlue(0.98F);
                }
                default -> {
                    event.setRed(0.96F);
                    event.setGreen(0.97F);
                    event.setBlue(0.96F);
                }
            }
        } else if (ClientHorrorState.visualDurationTicks > 0 && ClientHorrorState.visualEffectId == 4) {
            // Warm cream #F3EFE4
            event.setRed(0.953F);
            event.setGreen(0.937F);
            event.setBlue(0.894F);
        } else if (ClientHorrorState.phase >= 5) {
            // Bittersweet quiet morning
            event.setRed(0.94F);
            event.setGreen(0.89F);
            event.setBlue(0.80F);
        } else if (ClientHorrorState.corruptionStage >= 4) {
            // Permanent bruising twilight / milky slate
            event.setRed(0.55F);
            event.setGreen(0.54F);
            event.setBlue(0.60F);
        }
    }

    @SubscribeEvent
    public void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (ClientHorrorState.skyFlipTicks > 0) {
            // Event #52 Skybox Turn upside-down horizon flip
            event.setRoll(180.0F);
        } else if (ClientHorrorState.movementLockTicks > 0) {
            // Subtle trembling camera during Whiteout chase / Sleep Paralysis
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
            String line = ClientHorrorState.guilt >= 50.0f
                    ? "You left one just like this in a chest nobody opened again."
                    : "It still smells like an old survival world.";
            event.getToolTip().add(Component.literal(line).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
    }

    @SubscribeEvent
    public void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientHorrorState.resetOnDisconnect();
        ViewportMessageRenderer.clear();
        FakeSubtitleInjector.clear();
        VeilShaderController.disableSafely();
    }
}
