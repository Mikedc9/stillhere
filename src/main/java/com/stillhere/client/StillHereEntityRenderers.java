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
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import software.bernie.geckolib.util.Color;

/**
 * Registers GeckoLib 4.8.4 renderers for all 8 custom entities.
 * v1.7.0: Adds AutoGlowingGeoLayer (_glowmask.png emissive eyes/teeth/cracks) + minimum visibility
 * block-light floor on all horror entities so they pierce through pitch-dark dimensions and night fog!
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
            this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        @Override
        protected int getBlockLightLevel(OutlineEntity entity, BlockPos pos) {
            return Math.max(super.getBlockLightLevel(entity, pos), 7);
        }

        @Override
        public RenderType getRenderType(OutlineEntity animatable, ResourceLocation texture,
                                        @Nullable MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityTranslucent(texture);
        }

        @Override
        public Color getRenderColor(OutlineEntity animatable, float partialTick, int packedLight) {
            return Color.ofRGBA(0.92f, 0.94f, 0.97f, 0.88f);
        }
    }

    public static class BlankPlayerRenderer extends GeoEntityRenderer<BlankPlayerEntity> {
        public BlankPlayerRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<>(rl("blank_player")));
            this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        @Override
        protected int getBlockLightLevel(BlankPlayerEntity entity, BlockPos pos) {
            return Math.max(super.getBlockLightLevel(entity, pos), 7);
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
            this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        @Override
        protected int getBlockLightLevel(RememberEntity entity, BlockPos pos) {
            return Math.max(super.getBlockLightLevel(entity, pos), 7);
        }

        @Override
        public RenderType getRenderType(RememberEntity animatable, ResourceLocation texture,
                                        @Nullable MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityTranslucent(texture);
        }

        @Override
        public Color getRenderColor(RememberEntity animatable, float partialTick, int packedLight) {
            float flicker = 0.78f + 0.18f * (float) Math.sin((animatable.tickCount + partialTick) * 0.65f);
            return Color.ofRGBA(0.84f, 0.87f, 0.92f, flicker);
        }

        @Override
        public ResourceLocation getTextureLocation(RememberEntity animatable) {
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
            this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        @Override
        protected int getBlockLightLevel(NullChunkEntity entity, BlockPos pos) {
            // Clearly discernible ominous dark silhouette even in 0.06 ambient_light zero_light corridors!
            return Math.max(super.getBlockLightLevel(entity, pos), 6);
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
        protected int getBlockLightLevel(TheHostEntity entity, BlockPos pos) {
            return Math.max(super.getBlockLightLevel(entity, pos), 7);
        }

        @Override
        public RenderType getRenderType(TheHostEntity animatable, ResourceLocation texture,
                                        @Nullable MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityCutoutNoCull(texture);
        }

        @Override
        public Color getRenderColor(TheHostEntity animatable, float partialTick, int packedLight) {
            return Color.WHITE;
        }
    }

    public static class SeenRenderer extends GeoEntityRenderer<SeenEntity> {
        public SeenRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<>(rl("seen")));
            this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        @Override
        protected int getBlockLightLevel(SeenEntity entity, BlockPos pos) {
            return Math.max(super.getBlockLightLevel(entity, pos), 8);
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
            this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        @Override
        protected int getBlockLightLevel(UnseenEntity entity, BlockPos pos) {
            return Math.max(super.getBlockLightLevel(entity, pos), 8);
        }

        @Override
        public RenderType getRenderType(UnseenEntity animatable, ResourceLocation texture,
                                        @Nullable MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityTranslucent(texture);
        }

        @Override
        public Color getRenderColor(UnseenEntity animatable, float partialTick, int packedLight) {
            float pulse = 0.90f + 0.10f * (float) Math.sin((animatable.tickCount + partialTick) * 0.45f);
            return Color.ofRGBA(0.98f, 0.98f, 1.0f, pulse);
        }
    }

    private StillHereEntityRenderers() {
    }
}
