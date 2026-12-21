package com.biznpp.kiaura.mixin;

import com.biznpp.kiaura.client.AuraClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds punchy damped camera shake when a Shockwave [G] detonates nearby.
 */
@Mixin(GameRenderer.class)
public abstract class CameraShakeMixin {
    @Inject(method = "bobHurt", at = @At("TAIL"))
    private void kiaura$shockwaveShake(CameraRenderState cameraRenderState, PoseStack poseStack, CallbackInfo ci) {
        float trauma = AuraClientState.getShakeTrauma();
        if (trauma <= 0.001f) return;

        float intensity = trauma * trauma * 3.8f;
        double t = System.currentTimeMillis() * 0.055;
        poseStack.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(t * 1.9) * intensity));
        poseStack.mulPose(Axis.XP.rotationDegrees((float) Math.cos(t * 2.3) * intensity * 0.65f));
    }
}
