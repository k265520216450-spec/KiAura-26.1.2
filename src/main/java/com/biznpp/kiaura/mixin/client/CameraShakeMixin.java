package com.biznpp.kiaura.mixin.client;

import com.biznpp.kiaura.client.ClientAuraState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies punchy, damped camera shake when a Shockwave [G], Light Sphere [I], or Combo detonates.
 * Note for MC 26.1.2: verify bobView signature against GameRenderer via javap if CameraRenderState is injected.
 */
@Mixin(GameRenderer.class)
public abstract class CameraShakeMixin {
    @Inject(method = "bobView", at = @At("TAIL"))
    private void kiaura$applyShockwaveShake(PoseStack poseStack, float partialTick, CallbackInfo ci) {
        float strength = ClientAuraState.currentShakeFactor();
        if (strength <= 0.005f) return;

        float phase = (ClientAuraState.shakeTicksRemaining + partialTick) * 3.1f;
        float roll = (float) Math.sin(phase * 1.7f) * 3.2f * strength;
        float pitch = (float) Math.cos(phase * 2.3f) * 1.9f * strength;
        float tx = (float) Math.sin(phase * 2.9f) * 0.08f * strength;
        float ty = (float) Math.cos(phase * 3.4f) * 0.06f * strength;

        poseStack.translate(tx, ty, 0.0f);
        poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
    }
}
