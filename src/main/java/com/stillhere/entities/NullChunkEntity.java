package com.stillhere.entities;

import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * NULL_CHUNK: Matte-black void monolith in bright light; unfolds asymmetrical stair/axis limbs in darkness.
 * Moves ONLY during brief 0.1s light-blink ticks.
 */
public class NullChunkEntity extends AbstractStillHereEntity {
    public static final int STATE_VOID_HUM = 0;
    public static final int STATE_UNFOLD = 1;
    public static final int STATE_CEILING = 2;
    public static final int STATE_BLINK_RUSH = 3;

    public NullChunkEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) return;

        int light = this.level().getMaxLocalRawBrightness(this.blockPosition());
        if (light >= 11 && getAnimState() != STATE_CEILING) {
            setAnimState(STATE_VOID_HUM);
            return;
        }

        if (getAnimState() == STATE_VOID_HUM) {
            setAnimState(STATE_UNFOLD);
        }

        Player nearest = this.level().getNearestPlayer(this, 32.0);
        if (!(nearest instanceof ServerPlayer sp)) return;

        // Every 2 seconds, 2-tick (0.1s) blink-rush lunge when in darkness
        if (getAnimState() != STATE_CEILING && this.tickCount % 40 < 3) {
            setAnimState(STATE_BLINK_RUSH);
            Vec3 dir = sp.position().subtract(this.position());
            double dist = dir.length();
            if (dist > 2.2) {
                Vec3 step = dir.normalize().scale(1.6);
                this.setPos(this.getX() + step.x, this.getY(), this.getZ() + step.z);
            } else {
                // Dark ambush Snap with conditional lethality roll + remastered NULL_CHUNK jumpscare audio
                StillHereSavedData data = StillHereSavedData.get(sp.server);
                data.addTerror(16.0);
                com.stillhere.audio.SoundDirector.playJumpscareSignature(sp, "null_chunk");
                StillHereNetworking.sendClientUi(sp, "ENTITY_JUMPSCARE", "null_chunk", 16);
                boolean killed = com.stillhere.core.LethalityEngine.resolveCatch(
                        sp,
                        com.stillhere.core.LethalityEngine.LEFT_IN_DARK,
                        false,
                        false,
                        "IT REACHED YOU IN THE DARK."
                );
                if (!killed) {
                    StillHereNetworking.sendFakeSubtitle(sp, "Breathing (same room)", 0, 0, -1, 60);
                }
                this.discard();
            }
        } else if (getAnimState() == STATE_BLINK_RUSH) {
            setAnimState(STATE_UNFOLD);
        }

        if (this.tickCount % 80 == 0) {
            this.level().playSound(null, this.blockPosition(), ModSounds.SFX_VOID_HUM.get(), SoundSource.AMBIENT, 0.6f, 0.9f);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 2, state -> {
            return switch (getAnimState()) {
                case STATE_UNFOLD -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("unfold_corridor"));
                case STATE_CEILING -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("ceiling_compress"));
                case STATE_BLINK_RUSH -> state.setAndContinue(RawAnimation.begin().thenLoop("blink_rush"));
                default -> state.setAndContinue(RawAnimation.begin().thenLoop("void_hum"));
            };
        }));
    }
}
