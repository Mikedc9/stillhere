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

/**
 * Drives the Veil 1.2.1 OpenGL post-processing pipeline (`stillhere:stillhere_fx`).
 * Handles progressive Stage 0-4 desaturation/vignette, Broken-Script scanline tears,
 * RGB chromatic split, strobe/monochrome flash (with Photosensitivity Flash Guard),
 * milky Beta whiteout fog, and nostalgic golden lighting.
 */
public final class VeilShaderController {
    public static final ResourceLocation PIPELINE_ID =
            ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "stillhere_fx");

    private static float shaderTime = 0.0f;

    public static void update() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            disableSafely();
            return;
        }
        try {
            PostProcessingManager ppm = VeilRenderSystem.renderer().getPostProcessingManager();
            if (ppm == null) return;

            boolean inWhiteout = mc.level.dimension().location().getNamespace().equals(StillHereMod.MOD_ID);
            boolean active = inWhiteout
                    || ClientHorrorState.corruptionStage >= 1
                    || ClientHorrorState.visualDurationTicks > 0
                    || ClientHorrorState.betaLightingTicks > 0
                    || ClientHorrorState.closureMode != StillHereSavedData.ClosureMode.NONE;

            if (!active) {
                if (ppm.isActive(PIPELINE_ID)) ppm.remove(PIPELINE_ID);
                return;
            }

            if (!ppm.isActive(PIPELINE_ID)) {
                ppm.add(PIPELINE_ID);
            }

            PostPipeline pipeline = ppm.getPipeline(PIPELINE_ID);
            if (pipeline == null) return;

            shaderTime += 0.05f;
            float stage = ClientHorrorState.corruptionStage;
            float desat = switch (ClientHorrorState.corruptionStage) {
                case 0 -> 0.0f;
                case 1 -> 0.14f;
                case 2 -> 0.34f;
                case 3 -> 0.58f;
                default -> 0.78f;
            };
            float vignette = switch (ClientHorrorState.corruptionStage) {
                case 0 -> 0.08f;
                case 1 -> 0.22f;
                case 2 -> 0.38f;
                case 3 -> 0.56f;
                default -> 0.72f;
            };

            if (ClientHorrorState.phase >= 5) {
                desat = 0.0f;
                vignette = 0.12f;
            }

            float glitchTear = 0.0f;
            float chromatic = 0.0f;
            float strobe = 0.0f;
            float whiteout = inWhiteout ? 0.78f : 0.0f;
            float betaWarmth = (ClientHorrorState.betaLightingTicks > 0 || ClientHorrorState.phase >= 5) ? 0.65f : 0.0f;

            if (ClientHorrorState.visualDurationTicks > 0) {
                float k = ClientHorrorState.visualIntensity;
                switch (ClientHorrorState.visualEffectId) {
                    case 1 -> { // Glitch scanline tear + RGB split
                        glitchTear = k;
                        chromatic = k * 0.9f;
                    }
                    case 2 -> { // Strobe / monochrome high-contrast flash
                        strobe = k;
                        chromatic = k * 0.6f;
                    }
                    case 3 -> { // Full Whiteout panic
                        glitchTear = k;
                        chromatic = k * 1.2f;
                        whiteout = Math.max(whiteout, 0.85f);
                    }
                    case 4 -> { // Warm cream vanishing horizon
                        betaWarmth = 0.75f;
                        whiteout = 0.45f;
                    }
                }
            }

            setFloat(pipeline, "uTime", shaderTime);
            setFloat(pipeline, "uDesaturation", desat);
            setFloat(pipeline, "uVignette", vignette);
            setFloat(pipeline, "uGlitchTear", glitchTear);
            setFloat(pipeline, "uChromaticSplit", chromatic);
            setFloat(pipeline, "uStrobeInvert", strobe);
            setFloat(pipeline, "uWhiteoutFog", whiteout);
            setFloat(pipeline, "uBetaWarmth", betaWarmth);
            setFloat(pipeline, "uFlashGuard", StillHereConfig.isFlashGuard() ? 1.0f : 0.0f);
        } catch (Throwable ignored) {
            // Never crash rendering if Veil pipeline is still reloading
        }
    }

    public static void disableSafely() {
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
