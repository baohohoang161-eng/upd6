package dev.mobkite.mixin;

import dev.mobkite.Kiter;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
    @Inject(method = "tick", at = @At("TAIL"))
    private void mobkite$drive(CallbackInfo ci) {
        if (!Kiter.running && !Kiter.drive) return;
        float x = Kiter.left, y = Kiter.forward;
        this.moveVector = new Vec2(x, y);
        this.keyPresses = new Input(y > 0.01f, y < -0.01f, x > 0.01f, x < -0.01f,
                Kiter.jump, false, Kiter.sprint);
    }
}
