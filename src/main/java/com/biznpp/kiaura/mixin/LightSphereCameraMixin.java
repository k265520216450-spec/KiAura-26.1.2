package com.biznpp.kiaura.mixin;

import com.biznpp.kiaura.client.ClientAuraState;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Tự kéo lùi camera góc nhìn thứ 3 mượt theo độ to của quả cầu [I]. */
@Mixin(Camera.class)
public abstract class LightSphereCameraMixin {
    @ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true, require = 0)
    private float kiaura$pullBackForLightSphere(float maxZoom) {
        float bonus = ClientAuraState.getLightSphereCameraBonus();
        return bonus > 0.001f ? maxZoom + bonus : maxZoom;
    }
}
