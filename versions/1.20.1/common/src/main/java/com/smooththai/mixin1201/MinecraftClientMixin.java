package com.smooththai.mixin1201;

import com.smooththai.client.SmoothThaiClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Loader-independent client tick hook. Used once per session to start the optional Caxton
 * download after the game directory and toast manager are available.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftClientMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void smooththai$clientTick(CallbackInfo ci) {
        SmoothThaiClient.onClientTick();
    }
}
