package com.biznpp.kiaura.mixin.client;

import com.biznpp.kiaura.client.ClientAuraState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class CameraShakeMixin {

    @Inject(method = "*", at = @At("HEAD"), cancellable = true, require = 0)
    private void kiaura$applyShockwaveShake(CameraRenderState cameraRenderState, PoseStack poseStack, CallbackInfo ci) {
        float shake = ClientAuraState.getCameraShake();
        if (shake <= 0.001f || poseStack == null) return;

        float dx = (float) (Math.random() - 0.5) * shake * 0.12f;
        float dy = (float) (Math.random() - 0.5) * shake * 0.12f;
        poseStack.translate(dx, dy, 0.0f);
    }
}
