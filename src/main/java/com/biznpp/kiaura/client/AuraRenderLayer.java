package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraColors;
import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.KiAuraMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Renders body-hugging 4-layer Ki Aura around equipped players using clean-alpha textures:
 * - assets/kiaura/textures/effect/aura_swirl_ribbon.png (tight vertical swirling Ki flames)
 * - assets/kiaura/textures/effect/aura_vortex_ring.png  (rotating ground vortex + light sphere halo)
 */
public final class AuraRenderLayer {
    public static final Identifier SWIRL_RIBBON =
            Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "textures/effect/aura_swirl_ribbon.png");
    public static final Identifier VORTEX_RING =
            Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "textures/effect/aura_vortex_ring.png");

    private AuraRenderLayer() {}

    public static void renderWorldAuras(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        PoseStack poseStack = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        if (poseStack == null || collector == null) return;

        Vec3 cam = context.levelState().cameraRenderState.pos;
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);

        for (Player player : mc.level.players()) {
            AuraData data = ClientAuraState.get(player.getUUID());
            if (data == null || data.equippedTier == null) continue;

            // Keep first-person camera unobstructed unless charging heavily
            if (player == mc.player && mc.options.getCameraType().isFirstPerson() && !data.chargingKi && !data.chargingLightSphere) {
                continue;
            }

            double px = player.xo + (player.getX() - player.xo) * partialTick - cam.x;
            double py = player.yo + (player.getY() - player.yo) * partialTick - cam.y;
            double pz = player.zo + (player.getZ() - player.zo) * partialTick - cam.z;

            float time = player.tickCount + partialTick;
            float intensity = 0.55f + 0.45f * Math.max(data.kiCharge, Math.max(data.shockwaveCharge, data.lightSphereCharge));
            if (data.chargingKi) intensity = 1.0f;

            poseStack.pushPose();
            poseStack.translate(px, py, pz);

            // 1. Ground Vortex Ring (Rim layer)
            renderVortexRing(poseStack, collector, time, 1.35f + 0.55f * data.kiCharge, data.colors.rimRgb, (int) (170 * intensity));

            // 2. Inner Body-Hugging Swirl Cylinder (Body & Core layers — tight radius avoids blocking camera)
            renderSwirlShell(poseStack, collector, time * 1.4f, 0.58f, 1.95f, data.colors.bodyRgb, (int) (150 * intensity));
            renderSwirlShell(poseStack, collector, -time * 2.1f, 0.46f, 1.75f, data.colors.coreRgb, (int) (125 * intensity));

            // 3. Lightning Surge Crown when Ki active / high charge
            if (data.kiCharge > 0.15f || data.chargingShockwave) {
                renderSwirlShell(poseStack, collector, time * 3.8f, 0.72f, 2.15f, data.colors.lightningRgb, (int) (115 * intensity));
            }

            // 4. [I] Light Convergence Sphere floating above player head
            if (data.chargingLightSphere || data.lightSphereCharge > 0.05f) {
                float orbRadius = 0.25f + data.lightSphereCharge * 1.45f;
                poseStack.pushPose();
                poseStack.translate(0.0, 2.35 + orbRadius * 0.6, 0.0);
                renderVortexRing(poseStack, collector, time * 3.2f, orbRadius * 1.6f, data.colors.coreRgb, 230);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0f));
                renderVortexRing(poseStack, collector, -time * 2.8f, orbRadius * 1.4f, data.colors.lightningRgb, 210);
                poseStack.popPose();
            }

            poseStack.popPose();
        }
    }

    private static void renderVortexRing(PoseStack ps, SubmitNodeCollector collector,
                                         float time, float radius, int rgb, int alpha) {
        var type = RenderTypes.entityTranslucentEmissive(VORTEX_RING);
        int r = AuraColors.red(rgb), g = AuraColors.green(rgb), b = AuraColors.blue(rgb);

        ps.pushPose();
        ps.translate(0.0, 0.06, 0.0);
        ps.mulPose(Axis.YP.rotationDegrees(time * 4.5f));
        collector.submitCustomGeometry(ps, type, (pose, vc) -> {
            Matrix4f mat = pose.pose();
            vc.addVertex(mat, -radius, 0, -radius).setColor(r, g, b, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
            vc.addVertex(mat, -radius, 0,  radius).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
            vc.addVertex(mat,  radius, 0,  radius).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
            vc.addVertex(mat,  radius, 0, -radius).setColor(r, g, b, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        });
        ps.popPose();
    }

    private static void renderSwirlShell(PoseStack ps, SubmitNodeCollector collector,
                                         float time, float radius, float height, int rgb, int alpha) {
        var type = RenderTypes.entityTranslucentEmissive(SWIRL_RIBBON);
        int r = AuraColors.red(rgb), g = AuraColors.green(rgb), b = AuraColors.blue(rgb);
        int segments = 12;
        float uScroll = (time * 0.04f) % 1.0f;

        collector.submitCustomGeometry(ps, type, (pose, vc) -> {
            Matrix4f mat = pose.pose();
            for (int i = 0; i < segments; i++) {
                float a0 = (float) (i * 2.0 * Math.PI / segments);
                float a1 = (float) ((i + 1) * 2.0 * Math.PI / segments);
                float x0 = (float) Math.cos(a0) * radius;
                float z0 = (float) Math.sin(a0) * radius;
                float x1 = (float) Math.cos(a1) * radius;
                float z1 = (float) Math.sin(a1) * radius;
                float u0 = (float) i / segments + uScroll;
                float u1 = (float) (i + 1) / segments + uScroll;

                vc.addVertex(mat, x0, 0.0f,   z0).setColor(r, g, b, alpha).setUv(u0, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x0, 0, z0);
                vc.addVertex(mat, x1, 0.0f,   z1).setColor(r, g, b, alpha).setUv(u1, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x1, 0, z1);
                vc.addVertex(mat, x1, height, z1).setColor(r, g, b, 0).setUv(u1, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x1, 0, z1);
                vc.addVertex(mat, x0, height, z0).setColor(r, g, b, 0).setUv(u0, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x0, 0, z0);
            }
        });
    }
}
