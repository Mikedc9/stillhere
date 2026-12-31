package com.stillhere.client;

import com.stillhere.StillHereMod;
import com.stillhere.entities.BlankPlayerEntity;
import com.stillhere.entities.ModEntities;
import com.stillhere.entities.NullChunkEntity;
import com.stillhere.entities.OldFriendEntity;
import com.stillhere.entities.OutlineEntity;
import com.stillhere.entities.RememberEntity;
import com.stillhere.entities.SeenEntity;
import com.stillhere.entities.TheHostEntity;
import com.stillhere.entities.UnseenEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * Registers GeckoLib 4.8.4 renderers for all 6 custom entities.
 */
public final class StillHereEntityRenderers {
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.OUTLINE.get(), OutlineRenderer::new);
        event.registerEntityRenderer(ModEntities.BLANK_PLAYER.get(), BlankPlayerRenderer::new);
        event.registerEntityRenderer(ModEntities.REMEMBER.get(), RememberRenderer::new);
        event.registerEntityRenderer(ModEntities.NULL_CHUNK.get(), NullChunkRenderer::new);
        event.registerEntityRenderer(ModEntities.OLD_FRIEND.get(), OldFriendRenderer::new);
        event.registerEntityRenderer(ModEntities.THE_HOST.get(), TheHostRenderer::new);
        event.registerEntityRenderer(ModEntities.SEEN.get(), SeenRenderer::new);
        event.registerEntityRenderer(ModEntities.UNSEEN.get(), UnseenRenderer::new);
    }

    private static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, path);
    }

    public static class OutlineRenderer extends GeoEntityRenderer<OutlineEntity> {
        public OutlineRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<>(rl("outline")));
        }

        @Override
        public RenderType getRenderType(OutlineEntity animatable, ResourceLocation texture,
                                        @Nullable MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityTranslucent(texture);
        }

        @Override
        public Color getRenderColor(OutlineEntity animatable, float partialTick, int packedLight) {
            // Faint translucent fog-edge presence
            return Color.ofRGBA(0.86f, 0.89f, 0.92f, 0.78f);
        }
    }

    public static class BlankPlayerRenderer extends GeoEntityRenderer<BlankPlayerEntity> {
        public BlankPlayerRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<>(rl("blank_player")));
        }

        @Override
        public RenderType getRenderType(BlankPlayerEntity animatable, ResourceLocation texture,
                                        @Nullable MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityCutoutNoCull(texture);
        }
    }

    public static class RememberRenderer extends GeoEntityRenderer<RememberEntity> {
        public RememberRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<>(rl("remember")));
        }

        @Override
        public RenderType getRenderType(RememberEntity animatable, ResourceLocation texture,
                                        @Nullable MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityTranslucent(texture);
        }

        @Override
        public Color getRenderColor(RememberEntity animatable, float partialTick, int packedLight) {
            // Subtle flickering desaturated alpha
            float flicker = 0.68f + 0.18f * (float) Math.sin((animatable.tickCount + partialTick) * 0.65f);
            return Color.ofRGBA(0.75f, 0.77f, 0.80f, flicker);
        }

        @Override
        public ResourceLocation getTextureLocation(RememberEntity animatable) {
            // Note: our remember.geo.json uses packed UVs matched to remember.png;
            // we keep remember.png for exact UV mapping while applying flickering desaturated tint,
            // and fall back cleanly if local player exists.
            AbstractClientPlayer player = Minecraft.getInstance().player;
            if (player != null && animatable.getAnimState() == RememberEntity.STATE_SKIN_SHED) {
                return super.getTextureLocation(animatable);
            }
            return super.getTextureLocation(animatable);
        }
    }

    public static class NullChunkRenderer extends GeoEntityRenderer<NullChunkEntity> {
        public NullChunkRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<>(rl("null_chunk")));
        }

        @Override
        public RenderType getRenderType(NullChunkEntity animatable, ResourceLocation texture,
                                        @Nullable MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityCutoutNoCull(texture);
        }
    }

    public static class OldFriendRenderer extends GeoEntityRenderer<OldFriendEntity> {
        public OldFriendRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<>(rl("old_friend")));
        }

        @Override
        public RenderType getRenderType(OldFriendEntity animatable, ResourceLocation texture,
                                        @Nullable MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityCutoutNoCull(texture);
        }

        @Override
        public boolean shouldShowName(OldFriendEntity animatable) {
            return true;
        }
    }

    public static class TheHostRenderer extends GeoEntityRenderer<TheHostEntity> {
        public TheHostRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<>(rl("the_host")));
        }

        @Override
        public RenderType getRenderType(TheHostEntity animatable, ResourceLocation texture,
                                        @Nullable MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityCutoutNoCull(texture);
        }

        @Override
        public Color getRenderColor(TheHostEntity animatable, float partialTick, int packedLight) {
            // Stark austere classic black silhouette with crisp square cutout (minimal emissive)
            return Color.WHITE;
        }
    }

    public static class SeenRenderer extends GeoEntityRenderer<SeenEntity> {
        public SeenRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<>(rl("seen")));
        }

        @Override
        public RenderType getRenderType(SeenEntity animatable, ResourceLocation texture,
                                        @Nullable MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityCutoutNoCull(texture);
        }
    }

    public static class UnseenRenderer extends GeoEntityRenderer<UnseenEntity> {
        public UnseenRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<>(rl("unseen")));
        }

        @Override
        public RenderType getRenderType(UnseenEntity animatable, ResourceLocation texture,
                                        @Nullable MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityTranslucent(texture);
        }

        @Override
        public Color getRenderColor(UnseenEntity animatable, float partialTick, int packedLight) {
            // Subtle flickering shadow-rim alpha shift
            float pulse = 0.86f + 0.12f * (float) Math.sin((animatable.tickCount + partialTick) * 0.45f);
            return Color.ofRGBA(0.96f, 0.96f, 0.98f, pulse);
        }
    }

    private StillHereEntityRenderers() {
    }
}
