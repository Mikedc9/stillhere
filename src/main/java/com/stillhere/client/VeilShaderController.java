package com.stillhere.client;

import com.stillhere.StillHereMod;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereSavedData;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.post.PostPipeline;
import foundry.veil.api.client.render.post.PostProcessingManager;
import foundry.veil.api.client.render.shader.uniform.ShaderUniformAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.fml.ModList;

/**
 * Veil 1.2.1 Post-Processing Controller with Safe Fallback Wrapper (v1.3.0):
 * - Smooth 2-tick uniform interpolation across all 13 custom dimensions & 5 Corruption stages.
 * - Detects Iris/Oculus shader packs OR Veil shader compile/runtime errors, logs ONE clean warning,
 *   and gracefully falls back to vanilla screen-space vignette/tint/glitch overlays (zero black screens!).
 * - Resets cleanly on death, respawn, dimension change, logout, and F3+T resource reloads.
 */
public final class VeilShaderController {
    public static final ResourceLocation PIPELINE_ID =
            ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "stillhere_fx");

    private static float shaderTime = 0.0f;
    private static float smoothDesat = 0.0f;
    private static float smoothVignette = 0.0f;
    private static float smoothWhiteout = 0.0f;
    private static float smoothWarmth = 0.0f;
    private static float smoothGlitch = 0.0f;
    private static float lastStrobe = 0.0f;

    private static boolean usingFallbackOverlay = false;
    private static boolean loggedFallbackWarning = false;
    private static boolean checkedShaderPacks = false;

    public static boolean isUsingFallbackOverlay() { return usingFallbackOverlay; }
    public static float getFallbackVignette() { return smoothVignette; }
    public static float getFallbackWhiteout() { return smoothWhiteout; }
    public static float getFallbackWarmth() { return smoothWarmth; }
    public static float getFallbackGlitch() { return smoothGlitch; }
    public static float getFallbackStrobe() { return lastStrobe; }

    public static void update() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.player.isAlive()) {
            disableSafely();
            return;
        }

        if (!checkedShaderPacks) {
            checkedShaderPacks = true;
            if (ModList.get().isLoaded("iris") || ModList.get().isLoaded("oculus")) {
                enableFallback("External shader loader (Iris/Oculus) detected — using safe vanilla screen-space fallback overlays.");
            }
        }

        String dimNs = mc.level.dimension().location().getNamespace();
        String dimPath = mc.level.dimension().location().getPath();
        boolean inStillHereDim = StillHereMod.MOD_ID.equals(dimNs);

        boolean active = inStillHereDim
                || ClientHorrorState.corruptionStage >= 1
                || ClientHorrorState.visualDurationTicks > 0
                || ClientHorrorState.betaLightingTicks > 0
                || ClientHorrorState.closureMode != StillHereSavedData.ClosureMode.NONE;

        if (!active && smoothDesat < 0.01f && smoothVignette < 0.01f && smoothWhiteout < 0.01f && smoothWarmth < 0.01f && smoothGlitch < 0.01f) {
            lastStrobe = 0.0f;
            removePipelineSafely();
            return;
        }

        shaderTime += 0.05f;
        float targetDesat = switch (ClientHorrorState.corruptionStage) {
            case 0 -> 0.0f;
            case 1 -> 0.14f;
            case 2 -> 0.34f;
            case 3 -> 0.58f;
            default -> 0.78f;
        };
        float targetVignette = switch (ClientHorrorState.corruptionStage) {
            case 0 -> 0.05f;
            case 1 -> 0.18f;
            case 2 -> 0.30f;
            case 3 -> 0.44f;
            default -> 0.56f;
        };

        if (ClientHorrorState.phase >= 5) {
            targetDesat = 0.0f;
            targetVignette = 0.08f;
        }

        float targetGlitch = 0.0f;
        float chromatic = 0.0f;
        float strobe = 0.0f;
        float targetWhiteout = 0.0f;
        float targetWarmth = (ClientHorrorState.betaLightingTicks > 0 || ClientHorrorState.phase >= 5) ? 0.65f : 0.0f;

        if (inStillHereDim) {
            switch (dimPath) {
                // v1.4.0: Whiteout shader fog density reduced by >50% (0.78 -> 0.32) for clear Beta visibility
                case "whiteout" -> { targetWhiteout = 0.32f; targetDesat = 0.28f; targetVignette = 0.12f; }
                case "before_loaded" -> { targetWhiteout = 0.18f; targetDesat = 0.16f; targetVignette = 0.14f; }
                // v1.4.0: Clamped vignette in dark horror realms so walls/floors/entities remain readable
                case "zero_light", "narrow_hall", "endless_basement", "attic", "the_below" -> { targetDesat = 0.42f; targetVignette = 0.38f; }
                case "static_clearing" -> { targetDesat = 0.50f; targetVignette = 0.42f; targetGlitch = 0.12f; }
                case "old_house", "treehouse", "last_campfire", "unpacked_bedroom", "quiet_pier", "old_swing" -> {
                    targetDesat = 0.06f; targetVignette = 0.16f; targetWarmth = 0.68f;
                }
                default -> targetWhiteout = 0.25f;
            }
        }

        if (ClientHorrorState.visualDurationTicks > 0) {
            float k = ClientHorrorState.visualIntensity;
            switch (ClientHorrorState.visualEffectId) {
                case 1 -> { targetGlitch = Math.max(targetGlitch, k); chromatic = k * 0.9f; }
                case 2 -> { strobe = k; chromatic = k * 0.6f; }
                case 3 -> { targetGlitch = Math.max(targetGlitch, k); chromatic = k * 1.2f; targetWhiteout = Math.max(targetWhiteout, 0.85f); }
                case 4 -> { targetWarmth = 0.75f; targetWhiteout = 0.45f; }
            }
        }

        smoothDesat = Mth.lerp(0.35f, smoothDesat, targetDesat);
        smoothVignette = Mth.lerp(0.35f, smoothVignette, targetVignette);
        smoothWhiteout = Mth.lerp(0.35f, smoothWhiteout, targetWhiteout);
        smoothWarmth = Mth.lerp(0.35f, smoothWarmth, targetWarmth);
        smoothGlitch = Mth.lerp(0.45f, smoothGlitch, targetGlitch);
        lastStrobe = strobe;

        if (usingFallbackOverlay) {
            removePipelineSafely();
            return;
        }

        try {
            PostProcessingManager ppm = VeilRenderSystem.renderer().getPostProcessingManager();
            if (ppm == null) {
                enableFallback("Veil PostProcessingManager unavailable — switching to safe vanilla screen-space overlays.");
                return;
            }
            if (!ppm.isActive(PIPELINE_ID)) {
                ppm.add(PIPELINE_ID);
            }
            PostPipeline pipeline = ppm.getPipeline(PIPELINE_ID);
            if (pipeline == null) {
                enableFallback("Veil post pipeline failed to initialize — switching to safe vanilla screen-space overlays.");
                return;
            }

            setFloat(pipeline, "uTime", shaderTime);
            setFloat(pipeline, "uDesaturation", smoothDesat);
            setFloat(pipeline, "uVignette", smoothVignette);
            setFloat(pipeline, "uGlitchTear", smoothGlitch);
            setFloat(pipeline, "uChromaticSplit", chromatic);
            setFloat(pipeline, "uStrobeInvert", strobe);
            setFloat(pipeline, "uWhiteoutFog", smoothWhiteout);
            setFloat(pipeline, "uBetaWarmth", smoothWarmth);
            setFloat(pipeline, "uFlashGuard", StillHereConfig.isFlashGuard() ? 1.0f : 0.0f);
        } catch (Throwable t) {
            enableFallback("Veil shader error (" + t.getClass().getSimpleName() + ") — switching to safe vanilla screen-space overlays.");
            removePipelineSafely();
        }
    }

    private static void enableFallback(String reason) {
        usingFallbackOverlay = true;
        if (!loggedFallbackWarning) {
            loggedFallbackWarning = true;
            StillHereMod.LOGGER.warn("[stillhere] {}", reason);
        }
    }

    public static void onResourceReload() {
        disableSafely();
        // Re-allow Veil check on resource reload unless Iris/Oculus is installed
        if (!ModList.get().isLoaded("iris") && !ModList.get().isLoaded("oculus")) {
            usingFallbackOverlay = false;
        }
    }

    public static void disableSafely() {
        smoothDesat = 0.0f;
        smoothVignette = 0.0f;
        smoothWhiteout = 0.0f;
        smoothWarmth = 0.0f;
        smoothGlitch = 0.0f;
        lastStrobe = 0.0f;
        removePipelineSafely();
    }

    private static void removePipelineSafely() {
        try {
            PostProcessingManager ppm = VeilRenderSystem.renderer().getPostProcessingManager();
            if (ppm != null && ppm.isActive(PIPELINE_ID)) {
                ppm.remove(PIPELINE_ID);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void setFloat(PostPipeline pipeline, String name, float val) {
        ShaderUniformAccess u = pipeline.getUniformSafe(name);
        if (u != null) {
            u.setFloat(val);
        }
    }

    private VeilShaderController() {
    }
}
