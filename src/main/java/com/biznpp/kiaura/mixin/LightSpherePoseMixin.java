package com.biznpp.kiaura.mixin;

import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.client.ClientAuraState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tư thế giơ tay phải lên trời khi giữ tụ quả cầu [I] (giống V4). */
@Mixin(PlayerModel.class)
public abstract class LightSpherePoseMixin extends HumanoidModel<AvatarRenderState> {
    protected LightSpherePoseMixin(ModelPart root) {
        super(root);
    }

    @Inject(method = "setupAnim", at = @At("TAIL"), require = 0)
    private void kiaura$raiseHandForLightSphere(AvatarRenderState state, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Entity entity = mc.level.getEntity(state.id);
        if (!(entity instanceof Player player)) return;

        AuraData data = ClientAuraState.get(player.getUUID());
        if (data == null || !data.chargingLightSphere) return;

        float ratio = data.lightSphereRadiusRatio();
        float t = player.tickCount + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float pulse = (float) Math.sin(t * 0.25f) * 0.04f;

        this.rightArm.xRot = (float) (-Math.PI + 0.10f) + pulse;
        this.rightArm.yRot = -0.10f;
        this.rightArm.zRot = -0.14f - ratio * 0.06f;

        this.leftArm.xRot = 0.28f - pulse * 0.5f;
        this.leftArm.yRot = 0.12f;
        this.leftArm.zRot = -0.32f - ratio * 0.08f;

        this.rightLeg.xRot = -0.14f;
        this.rightLeg.zRot = 0.08f;
        this.leftLeg.xRot = 0.14f;
        this.leftLeg.zRot = -0.08f;

        this.head.xRot = Math.min(this.head.xRot, -0.32f - ratio * 0.12f);
    }
}
