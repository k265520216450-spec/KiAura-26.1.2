package com.biznpp.kiaura.mixin.client;

import com.biznpp.kiaura.client.ClientAuraState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies punchy, damped camera shake when a Shockwave [G], Light Sphere [I], or Combo detonates.
 * MC 26.1.2 bobView descriptor: (CameraRenderState, PoseStack)V.
 */
@Mixin(GameRenderer.class)
public abstract class CameraShakeMixin {
    @Inject(method = "bobView", at = @At("TAIL"))
    private void kiaura$applyShockwaveShake(CameraRenderState cameraRenderState, PoseStack poseStack, CallbackInfo ci) {
        float strength = ClientAuraState.currentShakeFactor();
        if (strength <= 0.005f) return;

        // Time-based phase (1 tick = 50_000_000 ns) so animation stays smooth without relying on CameraRenderState fields.
        double phase = (System.nanoTime() / 50_000_000.0) * 3.1;
        float roll = (float) Math.sin(phase * 1.7) * 3.2f * strength;
        float pitch = (float) Math.cos(phase * 2.3) * 1.9f * strength;
        float tx = (float) Math.sin(phase * 2.9) * 0.08f * strength;
        float ty = (float) Math.cos(phase * 3.4) * 0.06f * strength;

        poseStack.translate(tx, ty, 0.0f);
        poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
    }
}
