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

/**
 * Drives the Veil 1.2.1 OpenGL post-processing pipeline (`stillhere:stillhere_fx`).
 * v1.2.0: Smooth 2-tick interpolation on all uniforms, tailored moods across all 13 dimensions,
 * and guaranteed cleanup on death, disconnect, or dimension change so shaders NEVER get stuck.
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

    public static void update() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.player.isAlive()) {
            disableSafely();
            return;
        }
        try {
            PostProcessingManager ppm = VeilRenderSystem.renderer().getPostProcessingManager();
            if (ppm == null) return;

            String dimNs = mc.level.dimension().location().getNamespace();
            String dimPath = mc.level.dimension().location().getPath();
            boolean inStillHereDim = StillHereMod.MOD_ID.equals(dimNs);

            boolean active = inStillHereDim
                    || ClientHorrorState.corruptionStage >= 1
                    || ClientHorrorState.visualDurationTicks > 0
                    || ClientHorrorState.betaLightingTicks > 0
                    || ClientHorrorState.closureMode != StillHereSavedData.ClosureMode.NONE;

            if (!active && smoothDesat < 0.01f && smoothVignette < 0.01f && smoothWhiteout < 0.01f && smoothWarmth < 0.01f && smoothGlitch < 0.01f) {
                if (ppm.isActive(PIPELINE_ID)) ppm.remove(PIPELINE_ID);
                return;
            }

            if (!ppm.isActive(PIPELINE_ID)) {
                ppm.add(PIPELINE_ID);
            }

            PostPipeline pipeline = ppm.getPipeline(PIPELINE_ID);
            if (pipeline == null) return;

            shaderTime += 0.05f;
            float targetDesat = switch (ClientHorrorState.corruptionStage) {
                case 0 -> 0.0f;
                case 1 -> 0.14f;
                case 2 -> 0.34f;
                case 3 -> 0.58f;
                default -> 0.78f;
            };
            float targetVignette = switch (ClientHorrorState.corruptionStage) {
                case 0 -> 0.06f;
                case 1 -> 0.22f;
                case 2 -> 0.38f;
                case 3 -> 0.56f;
                default -> 0.72f;
            };

            if (ClientHorrorState.phase >= 5) {
                targetDesat = 0.0f;
                targetVignette = 0.10f;
            }

            float targetGlitch = 0.0f;
            float chromatic = 0.0f;
            float strobe = 0.0f;
            float targetWhiteout = 0.0f;
            float targetWarmth = (ClientHorrorState.betaLightingTicks > 0 || ClientHorrorState.phase >= 5) ? 0.65f : 0.0f;

            // Tailored shader atmosphere per custom stillhere dimension (all 13!)
            if (inStillHereDim) {
                switch (dimPath) {
                    case "whiteout" -> {
                        targetWhiteout = 0.78f;
                        targetDesat = 0.45f;
                    }
                    case "before_loaded" -> {
                        targetWhiteout = 0.35f;
                        targetDesat = 0.22f;
                    }
                    case "zero_light", "narrow_hall", "endless_basement", "attic" -> {
                        targetDesat = 0.52f;
                        targetVignette = 0.76f;
                    }
                    case "static_clearing" -> {
                        targetDesat = 0.68f;
                        targetVignette = 0.68f;
                        targetGlitch = 0.14f;
                    }
                    case "old_house", "treehouse", "last_campfire", "unpacked_bedroom", "quiet_pier", "old_swing" -> {
                        // Warm, bittersweet nostalgic golden/amber haze
                        targetDesat = 0.08f;
                        targetVignette = 0.20f;
                        targetWarmth = 0.72f;
                    }
                    default -> targetWhiteout = 0.50f;
                }
            }

            if (ClientHorrorState.visualDurationTicks > 0) {
                float k = ClientHorrorState.visualIntensity;
                switch (ClientHorrorState.visualEffectId) {
                    case 1 -> { // Glitch scanline tear + RGB split
                        targetGlitch = Math.max(targetGlitch, k);
                        chromatic = k * 0.9f;
                    }
                    case 2 -> { // Strobe / monochrome high-contrast flash
                        strobe = k;
                        chromatic = k * 0.6f;
                    }
                    case 3 -> { // Full Whiteout panic
                        targetGlitch = Math.max(targetGlitch, k);
                        chromatic = k * 1.2f;
                        targetWhiteout = Math.max(targetWhiteout, 0.85f);
                    }
                    case 4 -> { // Warm cream vanishing horizon
                        targetWarmth = 0.75f;
                        targetWhiteout = 0.45f;
                    }
                }
            }

            // Smooth 2-tick interpolation so transitions feel natural (except instant strobe hits)
            smoothDesat = Mth.lerp(0.35f, smoothDesat, targetDesat);
            smoothVignette = Mth.lerp(0.35f, smoothVignette, targetVignette);
            smoothWhiteout = Mth.lerp(0.35f, smoothWhiteout, targetWhiteout);
            smoothWarmth = Mth.lerp(0.35f, smoothWarmth, targetWarmth);
            smoothGlitch = Mth.lerp(0.45f, smoothGlitch, targetGlitch);

            setFloat(pipeline, "uTime", shaderTime);
            setFloat(pipeline, "uDesaturation", smoothDesat);
            setFloat(pipeline, "uVignette", smoothVignette);
            setFloat(pipeline, "uGlitchTear", smoothGlitch);
            setFloat(pipeline, "uChromaticSplit", chromatic);
            setFloat(pipeline, "uStrobeInvert", strobe);
            setFloat(pipeline, "uWhiteoutFog", smoothWhiteout);
            setFloat(pipeline, "uBetaWarmth", smoothWarmth);
            setFloat(pipeline, "uFlashGuard", StillHereConfig.isFlashGuard() ? 1.0f : 0.0f);
        } catch (Throwable ignored) {
        }
    }

    public static void disableSafely() {
        smoothDesat = 0.0f;
        smoothVignette = 0.0f;
        smoothWhiteout = 0.0f;
        smoothWarmth = 0.0f;
        smoothGlitch = 0.0f;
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
