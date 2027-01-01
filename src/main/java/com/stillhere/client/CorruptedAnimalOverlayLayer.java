package com.stillhere.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.stillhere.core.ModAttachments;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Client-only corrupted visual overlay layer for Corrupted Passive Animals (v1.5.0).
 * Draws a dark, twitching, desaturated void-and-crimson distortion shell over any animal
 * marked with ModAttachments.CORRUPTED_ANIMAL so it looks unmistakably wrong!
 */
public final class CorruptedAnimalOverlayLayer<T extends LivingEntity, M extends EntityModel<T>>
        extends RenderLayer<T, M> {

    public CorruptedAnimalOverlayLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, T entity,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (!Boolean.TRUE.equals(entity.getData(ModAttachments.CORRUPTED_ANIMAL))) return;

        float t = entity.tickCount + partialTick;
        boolean twitch = ((entity.tickCount / 5 + entity.getId()) % 7) == 0;
        float tiltDeg = twitch ? (float) (Math.sin(t * 1.9f) * 9.5f) : (float) (Math.sin(t * 0.35f) * 3.0f);

        poseStack.pushPose();
        // Subtle uncanny twitchy tilt & slight swollen static-shell scale
        poseStack.mulPose(Axis.ZP.rotationDegrees(tiltDeg));
        poseStack.scale(1.035f, 1.035f, 1.035f);

        // Dark void-crimson flickering overlay tint (ARGB packed int in MC 1.21.1)
        int color = twitch ? 0xC83A060C : 0xB4120A10;
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(getTextureLocation(entity)));
        this.getParentModel().renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, color);
        poseStack.popPose();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void registerLayers(EntityRenderersEvent.AddLayers event) {
        for (EntityType<?> type : event.getEntityTypes()) {
            try {
                var renderer = event.getRenderer((EntityType) type);
                if (renderer instanceof LivingEntityRenderer livingRenderer) {
                    livingRenderer.addLayer(new CorruptedAnimalOverlayLayer(livingRenderer));
                }
            } catch (Throwable ignored) {
                // Skip non-living or custom third-party renderers safely
            }
        }
    }
}
