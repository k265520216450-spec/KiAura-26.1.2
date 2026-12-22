package com.biznpp.kiaura.mixin;

import com.biznpp.kiaura.client.AuraClientState;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Pulls back third-person camera distance smoothly while charging Light Sphere [I].
 */
@Mixin(Camera.class)
public abstract class LightSphereCameraMixin {
    @ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true, require = 0)
    private float kiaura$pullBackForLightSphere(float maxZoom) {
        float bonus = AuraClientState.getLightSphereCameraBonus();
        return bonus > 0.001f ? maxZoom + bonus : maxZoom;
    }
}
