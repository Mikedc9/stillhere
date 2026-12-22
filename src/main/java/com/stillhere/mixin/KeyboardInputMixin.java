package com.stillhere.mixin;

import com.stillhere.client.ClientHorrorState;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Locks player WASD/jump/sneak movement during Event #87 (Whiteout) climax & Event #51 (Sleep Paralysis).
 * Always auto-expires cleanly via ClientHorrorState tick timer.
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void stillhere$lockMovement(boolean isSneaking, float sneakingSpeedMultiplier, CallbackInfo ci) {
        if (ClientHorrorState.movementLockTicks > 0) {
            this.up = false;
            this.down = false;
            this.left = false;
            this.right = false;
            this.forwardImpulse = 0.0F;
            this.leftImpulse = 0.0F;
            this.jumping = false;
            this.shiftKeyDown = false;
        }
    }
}
