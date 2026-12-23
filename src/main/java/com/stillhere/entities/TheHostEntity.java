package com.stillhere.entities;

import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * THE_HOST: Serene 3-block cosmic figure standing on mirror-flat water at the Unloaded Horizon Dock.
 * Non-violent; delivers the final existential realization and triggers Phase 5 Closure choice.
 */
public class TheHostEntity extends AbstractStillHereEntity {
    public static final int STATE_SERENE = 0;
    public static final int STATE_TURN_GAZE = 1;
    public static final int STATE_EXTEND_HAND = 2;
    public static final int STATE_FADE_MORNING = 3;

    private boolean offeredClosure = false;

    public TheHostEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) return;

        Player nearest = this.level().getNearestPlayer(this, 48.0);
        if (!(nearest instanceof ServerPlayer sp)) return;

        this.getLookControl().setLookAt(sp, 15.0F, 15.0F);
        double dist = this.distanceTo(sp);
        if (dist < 14.0 && getAnimState() == STATE_SERENE) {
            setAnimState(STATE_TURN_GAZE);
        }
        if (dist < 6.5 && !offeredClosure) {
            offeredClosure = true;
            setAnimState(STATE_EXTEND_HAND);
            StillHereSavedData data = StillHereSavedData.get(sp.server);
            com.stillhere.core.AdvancementHelper.grant(sp, "unloaded_dock");
            StillHereNetworking.sendViewport(sp, "I only left the wrapper running so you wouldn't lose it.", 0xFFF0DC, 0, 120, 0.0f);
            StillHereNetworking.sendClientUi(sp, "CLOSURE_CREDITS", "", 0);
            StillHereNetworking.syncState(sp, data);
        }
    }

    @Override
    protected void onPlayerStruck(ServerPlayer player) {
        // Non-violent even if struck — responds only with sorrow
        StillHereSavedData data = StillHereSavedData.get(player.server);
        data.addAche(8.0);
        StillHereNetworking.sendViewport(player, "It's okay. You don't have to be afraid anymore.", 0xF5E6D3, 0, 90, 0.0f);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 6, state -> {
            return switch (getAnimState()) {
                case STATE_TURN_GAZE -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("turn_gaze"));
                case STATE_EXTEND_HAND -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("extend_hand"));
                case STATE_FADE_MORNING -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("fade_morning"));
                default -> state.setAndContinue(RawAnimation.begin().thenLoop("serene_idle"));
            };
        }));
    }
}
