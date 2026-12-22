package com.stillhere.core;

import com.stillhere.StillHereMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class StillHereNetworking {
    public static final String PROTOCOL_VERSION = "1";

    // --- 1. S2C State Sync ---
    public record SyncHorrorStatePayload(
            float terror,
            float ache,
            float guilt,
            float cling,
            float corruption,
            int phase,
            int corruptionStage,
            int clingBandOrdinal,
            int closureOrdinal,
            int movementLockTicks,
            int visualEffectId,
            float visualIntensity,
            int visualDurationTicks,
            boolean skyPupilActive,
            int skyTearTicks,
            int skyFlipTicks,
            int betaLightingTicks,
            boolean reverseDayCounter
    ) implements CustomPacketPayload {
        public static final Type<SyncHorrorStatePayload> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "sync_state"));

        public static final StreamCodec<ByteBuf, SyncHorrorStatePayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public SyncHorrorStatePayload decode(ByteBuf buf) {
                return new SyncHorrorStatePayload(
                        buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                        buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(),
                        buf.readInt(), buf.readInt(), buf.readFloat(), buf.readInt(),
                        buf.readBoolean(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readBoolean()
                );
            }

            @Override
            public void encode(ByteBuf buf, SyncHorrorStatePayload p) {
                buf.writeFloat(p.terror);
                buf.writeFloat(p.ache);
                buf.writeFloat(p.guilt);
                buf.writeFloat(p.cling);
                buf.writeFloat(p.corruption);
                buf.writeInt(p.phase);
                buf.writeInt(p.corruptionStage);
                buf.writeInt(p.clingBandOrdinal);
                buf.writeInt(p.closureOrdinal);
                buf.writeInt(p.movementLockTicks);
                buf.writeInt(p.visualEffectId);
                buf.writeFloat(p.visualIntensity);
                buf.writeInt(p.visualDurationTicks);
                buf.writeBoolean(p.skyPupilActive);
                buf.writeInt(p.skyTearTicks);
                buf.writeInt(p.skyFlipTicks);
                buf.writeInt(p.betaLightingTicks);
                buf.writeBoolean(p.reverseDayCounter);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // --- 2. S2C Direct Viewport Message (NOT chat; renders across screen even under F1) ---
    public record ViewportMessagePayload(
            String text,
            int colorRgb,
            int anchorOrdinal, // 0=CENTER, 1=TOP_LEFT, 2=TOP_RIGHT, 3=BOTTOM_LEFT, 4=BOTTOM_RIGHT, 5=SCATTER
            int durationTicks,
            float tremble,
            boolean bypassF1
    ) implements CustomPacketPayload {
        public static final Type<ViewportMessagePayload> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "viewport_msg"));

        public static final StreamCodec<ByteBuf, ViewportMessagePayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, ViewportMessagePayload::text,
                ByteBufCodecs.INT, ViewportMessagePayload::colorRgb,
                ByteBufCodecs.INT, ViewportMessagePayload::anchorOrdinal,
                ByteBufCodecs.INT, ViewportMessagePayload::durationTicks,
                ByteBufCodecs.FLOAT, ViewportMessagePayload::tremble,
                ByteBufCodecs.BOOL, ViewportMessagePayload::bypassF1,
                ViewportMessagePayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // --- 3. S2C Fake Accessibility Subtitle ---
    public record FakeSubtitlePayload(
            String text,
            double offsetX,
            double offsetY,
            double offsetZ,
            int durationTicks
    ) implements CustomPacketPayload {
        public static final Type<FakeSubtitlePayload> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "fake_subtitle"));

        public static final StreamCodec<ByteBuf, FakeSubtitlePayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, FakeSubtitlePayload::text,
                ByteBufCodecs.DOUBLE, FakeSubtitlePayload::offsetX,
                ByteBufCodecs.DOUBLE, FakeSubtitlePayload::offsetY,
                ByteBufCodecs.DOUBLE, FakeSubtitlePayload::offsetZ,
                ByteBufCodecs.INT, FakeSubtitlePayload::durationTicks,
                FakeSubtitlePayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // --- 4. S2C Client UI & Special Effect Trigger ---
    public record TriggerClientUiPayload(
            String action,
            String stringArg,
            int intArg
    ) implements CustomPacketPayload {
        public static final Type<TriggerClientUiPayload> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "client_ui"));

        public static final StreamCodec<ByteBuf, TriggerClientUiPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, TriggerClientUiPayload::action,
                ByteBufCodecs.STRING_UTF8, TriggerClientUiPayload::stringArg,
                ByteBufCodecs.INT, TriggerClientUiPayload::intArg,
                TriggerClientUiPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // --- 5. C2S Client Behavioral Report (Pause, Quit attempt, AFK, Closure choice) ---
    public record ClientReportPayload(
            String reportType,
            String stringArg,
            int intArg
    ) implements CustomPacketPayload {
        public static final Type<ClientReportPayload> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "client_report"));

        public static final StreamCodec<ByteBuf, ClientReportPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, ClientReportPayload::reportType,
                ByteBufCodecs.STRING_UTF8, ClientReportPayload::stringArg,
                ByteBufCodecs.INT, ClientReportPayload::intArg,
                ClientReportPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(SyncHorrorStatePayload.TYPE, SyncHorrorStatePayload.STREAM_CODEC, StillHereNetworking::handleSync);
        registrar.playToClient(ViewportMessagePayload.TYPE, ViewportMessagePayload.STREAM_CODEC, StillHereNetworking::handleViewport);
        registrar.playToClient(FakeSubtitlePayload.TYPE, FakeSubtitlePayload.STREAM_CODEC, StillHereNetworking::handleSubtitle);
        registrar.playToClient(TriggerClientUiPayload.TYPE, TriggerClientUiPayload.STREAM_CODEC, StillHereNetworking::handleClientUi);
        registrar.playToServer(ClientReportPayload.TYPE, ClientReportPayload.STREAM_CODEC, StillHereNetworking::handleClientReport);
    }

    private static void handleSync(SyncHorrorStatePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> SliceHooks.clientSyncHandler.accept(payload));
    }

    private static void handleViewport(ViewportMessagePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> SliceHooks.clientViewportHandler.accept(payload));
    }

    private static void handleSubtitle(FakeSubtitlePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> SliceHooks.clientSubtitleHandler.accept(payload));
    }

    private static void handleClientUi(TriggerClientUiPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> SliceHooks.clientUiHandler.accept(payload));
    }

    private static void handleClientReport(ClientReportPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                TensionEngine.onClientReport(sp, payload);
            }
        });
    }

    // --- Convenience Senders ---
    public static void syncState(ServerPlayer player, StillHereSavedData data) {
        syncStateWithTransient(player, data, 0, 0, 0f, 0, data.getCorruptionStage() >= 4, 0, 0, 0, false);
    }

    public static void syncStateWithTransient(
            ServerPlayer player,
            StillHereSavedData data,
            int movementLockTicks,
            int visualEffectId,
            float visualIntensity,
            int visualDurationTicks,
            boolean skyPupilActive,
            int skyTearTicks,
            int skyFlipTicks,
            int betaLightingTicks,
            boolean reverseDayCounter
    ) {
        PacketDistributor.sendToPlayer(player, new SyncHorrorStatePayload(
                (float) data.getTerror(),
                (float) data.getAche(),
                (float) data.getGuilt(),
                (float) data.getCling(),
                (float) data.getCorruption(),
                data.getPhase(),
                data.getCorruptionStage(),
                data.getClingBand().ordinal(),
                data.getClosureMode().ordinal(),
                movementLockTicks,
                visualEffectId,
                visualIntensity,
                visualDurationTicks,
                skyPupilActive,
                skyTearTicks,
                skyFlipTicks,
                betaLightingTicks,
                reverseDayCounter
        ));
    }

    public static void sendViewport(ServerPlayer player, String text, int colorRgb, int anchorOrdinal, int durationTicks, float tremble) {
        PacketDistributor.sendToPlayer(player, new ViewportMessagePayload(text, colorRgb, anchorOrdinal, durationTicks, tremble, true));
    }

    public static void sendFakeSubtitle(ServerPlayer player, String text, double ox, double oy, double oz, int durationTicks) {
        PacketDistributor.sendToPlayer(player, new FakeSubtitlePayload(text, ox, oy, oz, durationTicks));
    }

    public static void sendClientUi(ServerPlayer player, String action, String stringArg, int intArg) {
        PacketDistributor.sendToPlayer(player, new TriggerClientUiPayload(action, stringArg, intArg));
    }

    public static void sendReportToServer(String reportType, String stringArg, int intArg) {
        PacketDistributor.sendToServer(new ClientReportPayload(reportType, stringArg, intArg));
    }

    private StillHereNetworking() {
    }
}
