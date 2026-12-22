package com.biznpp.kiaura.mixin;

import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraData;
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

/**
 * Hero pose while holding [I]: raises right arm straight skyward, braces left arm, widens stance.
 */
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

        AuraData data = AuraAttachments.get(player);
        if (!data.lightSphereCharging()) return;

        float ratio = data.lightSphereRatio();
        float t = player.tickCount + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float pulse = (float) Math.sin(t * 0.25f) * 0.04f;

        // Right arm raised straight upward toward the sky, angled slightly outward (-X)
        this.rightArm.xRot = (float) (-Math.PI + 0.10f) + pulse;
        this.rightArm.yRot = -0.10f;
        this.rightArm.zRot = -0.14f - ratio * 0.06f;

        // Left arm braced outward/back for balance (+X)
        this.leftArm.xRot = 0.28f - pulse * 0.5f;
        this.leftArm.yRot = 0.12f;
        this.leftArm.zRot = -0.32f - ratio * 0.08f;

        // Wide grounded stance
        this.rightLeg.xRot = -0.14f;
        this.rightLeg.zRot = 0.08f;
        this.leftLeg.xRot = 0.14f;
        this.leftLeg.zRot = -0.08f;

        // Tilt head slightly upward toward the sphere
        this.head.xRot = Math.min(this.head.xRot, -0.32f - ratio * 0.12f);
    }
}
