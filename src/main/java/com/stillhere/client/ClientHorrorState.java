package com.stillhere.client;

import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;

/**
 * Client-side mirror of server horror meters, transient shader effects, movement lock, and One-Trick Quit Bypass state.
 */
public final class ClientHorrorState {
    public static float terror = 64.0f;
    public static float ache = 8.0f;
    public static float guilt = 0.0f;
    public static float cling = 10.0f;
    public static float corruption = 4.0f;

    public static int phase = 0;
    public static int corruptionStage = 0;
    public static StillHereSavedData.ClingBand clingBand = StillHereSavedData.ClingBand.POLITE;
    public static StillHereSavedData.ClosureMode closureMode = StillHereSavedData.ClosureMode.NONE;

    // Transient visual & control timers
    public static int movementLockTicks = 0;
    public static int visualEffectId = 0; // 1=GlitchTear+RGB, 2=StrobeInvert/Blackout, 3=FullWhiteoutPanic, 4=VanishingHorizonCream
    public static float visualIntensity = 0.0f;
    public static int visualDurationTicks = 0;

    public static boolean skyPupilActive = false;
    public static int skyTearTicks = 0;
    public static int skyFlipTicks = 0;
    public static int betaLightingTicks = 0;
    public static boolean reverseDayCounter = false;
    public static int deadAirTicks = 0;
    public static int lastTimeCounterTicks = 0;
    public static String fakeAchievementTitle = null;
    public static String fakeAchievementSub = null;
    public static int fakeAchievementTicks = 0;

    // Strict One-Trick Quit Bypass: per-session / per-trigger flag
    // Clicking Quit a second time ALWAYS bypasses interception and disconnects cleanly.
    public static boolean quitInterceptedOnce = false;

    public static void applySync(StillHereNetworking.SyncHorrorStatePayload p) {
        terror = p.terror();
        ache = p.ache();
        guilt = p.guilt();
        cling = p.cling();
        corruption = p.corruption();
        phase = p.phase();
        corruptionStage = p.corruptionStage();
        StillHereSavedData.ClingBand[] bands = StillHereSavedData.ClingBand.values();
        clingBand = bands[Math.max(0, Math.min(p.clingBandOrdinal(), bands.length - 1))];
        StillHereSavedData.ClosureMode[] modes = StillHereSavedData.ClosureMode.values();
        closureMode = modes[Math.max(0, Math.min(p.closureOrdinal(), modes.length - 1))];

        if (p.movementLockTicks() > 0) movementLockTicks = Math.max(movementLockTicks, p.movementLockTicks());
        if (p.visualDurationTicks() > 0) {
            visualEffectId = p.visualEffectId();
            visualIntensity = p.visualIntensity();
            visualDurationTicks = Math.max(visualDurationTicks, p.visualDurationTicks());
        }
        skyPupilActive = p.skyPupilActive();
        if (p.skyTearTicks() > 0) skyTearTicks = Math.max(skyTearTicks, p.skyTearTicks());
        if (p.skyFlipTicks() > 0) skyFlipTicks = Math.max(skyFlipTicks, p.skyFlipTicks());
        if (p.betaLightingTicks() > 0) betaLightingTicks = Math.max(betaLightingTicks, p.betaLightingTicks());
        reverseDayCounter = p.reverseDayCounter();
    }

    public static void tick() {
        if (movementLockTicks > 0) movementLockTicks--;
        if (visualDurationTicks > 0) {
            visualDurationTicks--;
            if (visualDurationTicks == 0) {
                visualEffectId = 0;
                visualIntensity = 0.0f;
            }
        }
        if (skyTearTicks > 0) skyTearTicks--;
        if (skyFlipTicks > 0) skyFlipTicks--;
        if (betaLightingTicks > 0) betaLightingTicks--;
        if (deadAirTicks > 0) deadAirTicks--;
        if (lastTimeCounterTicks > 0) lastTimeCounterTicks--;
        if (fakeAchievementTicks > 0) fakeAchievementTicks--;
    }

    public static void resetOnDisconnect() {
        movementLockTicks = 0;
        visualEffectId = 0;
        visualIntensity = 0.0f;
        visualDurationTicks = 0;
        skyTearTicks = 0;
        skyFlipTicks = 0;
        betaLightingTicks = 0;
        deadAirTicks = 0;
        quitInterceptedOnce = false;
    }

    private ClientHorrorState() {
    }
}
