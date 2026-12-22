package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraColors;
import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.AuraTier;
import com.biznpp.kiaura.KiAuraMod;
import com.mojang.blaze3d.vertex.PoseStack;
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

            AuraTier tier = data.equippedTier;
            boolean isLocalFirstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();
            if (isLocalFirstPerson && !data.chargingKi && !data.chargingLightSphere && !data.chargingShockwave) {
                continue;
            }

            double px = player.xo + (player.getX() - player.xo) * partialTick - cam.x;
            double py = player.yo + (player.getY() - player.yo) * partialTick - cam.y;
            double pz = player.zo + (player.getZ() - player.zo) * partialTick - cam.z;

            float time = player.tickCount + partialTick;
            float chargeBoost = Math.max(data.kiCharge, Math.max(data.shockwaveCharge, data.lightSphereCharge));
            float intensity = data.chargingKi ? 1.0f : (0.58f + 0.42f * chargeBoost);

            poseStack.pushPose();
            poseStack.translate(px, py, pz);

            // 1. Vòng xoáy Ki dưới chân (Rim layer)
            float ringRadius = 1.25f + tier.ordinal() * 0.14f + 0.65f * data.kiCharge;
            renderVortexRing(poseStack, collector, time * 1.1f, 0.06f, ringRadius, data.colors.rimRgb, (int) (175 * intensity));

            // 1b. Viền rào chắn đẩy quái (từ bậc Sắt trở lên)
            if (tier.hasInherited(AuraTier.IRON) && data.barrierEnabled) {
                renderVortexRing(poseStack, collector, -time * 0.6f, 0.10f, (float) tier.barrierRadius,
                        data.colors.bodyRgb, (int) (65 * intensity));
            }

            // 2. Các lớp hào quang xoáy ôm sát thân theo cấp bậc
            int layers = Math.max(1, tier.flameLayers);
            float baseHeight = tier.flameHeight + 0.35f * data.kiCharge;
            if (!isLocalFirstPerson) {
                renderSwirlShell(poseStack, collector, -time * 2.1f, 0.48f, baseHeight * 0.90f,
                        data.colors.coreRgb, (int) (135 * intensity));
                for (int i = 0; i < layers; i++) {
                    float layerR = 0.58f + i * 0.16f + (data.chargingKi ? 0.12f : 0.0f);
                    float layerH = baseHeight * (1.0f + i * 0.08f);
                    float speed = (i % 2 == 0 ? 1.5f : -1.8f) * (1.0f + i * 0.25f);
                    int rgb = (i == layers - 1) ? data.colors.rimRgb : data.colors.bodyRgb;
                    int alpha = (int) (Math.max(70, 155 - i * 18) * intensity);
                    renderSwirlShell(poseStack, collector, time * speed, layerR, layerH, rgb, alpha);
                }
            }

            // 3. Tia sét Ki quanh người (từ bậc Đồng trở lên hoặc khi gồng [F]/[G])
            int arcs = tier.lightningArcs + (data.chargingKi || data.chargingShockwave ? 2 : 0);
            if (arcs > 0 && !isLocalFirstPerson) {
                renderLightningArcs(poseStack, collector, time, arcs, 0.82f + tier.ordinal() * 0.08f,
                        baseHeight * 0.95f, data.colors.lightningRgb, (int) (210 * intensity));
            }

            // 4. [I] Quả cầu Mặt Trời mini 3D phình to dần khi giữ tụ
            if (data.chargingLightSphere) {
                float holdTicksSmooth = data.lightSphereHoldTicks + partialTick;
                float orbRadius = tier.computeLightSphereOrbRadius(holdTicksSmooth);
                float liftY = 2.6f + orbRadius * 1.15f;

                poseStack.pushPose();
                poseStack.translate(0.0, liftY, 0.0);

                // 3 lớp vỏ cầu 3D: lõi trắng -> thân màu -> viền sáng ngoài
                renderSphere(poseStack, collector, orbRadius * 0.58f, data.colors.coreRgb, 235);
                renderSphere(poseStack, collector, orbRadius * 0.88f, data.colors.bodyRgb, 165);
                renderSphere(poseStack, collector, orbRadius * 1.08f, data.colors.rimRgb, 95);

                // 2 vòng quỹ đạo năng lượng chéo nhau
                poseStack.pushPose();
                poseStack.mulPose(Axis.XP.rotationDegrees(25.0f));
                renderVortexRing(poseStack, collector, time * 3.4f, 0.0f, orbRadius * 1.65f, data.colors.coreRgb, 220);
                poseStack.popPose();

                poseStack.pushPose();
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0f));
                poseStack.mulPose(Axis.ZP.rotationDegrees(time * 2.2f));
                renderVortexRing(poseStack, collector, -time * 2.9f, 0.0f, orbRadius * 1.48f, data.colors.lightningRgb, 200);
                poseStack.popPose();

                poseStack.popPose();
            }

            poseStack.popPose();
        }
    }

    private static void renderVortexRing(PoseStack ps, SubmitNodeCollector collector,
                                         float time, float yOffset, float radius, int rgb, int alpha) {
        var type = RenderTypes.entityTranslucentEmissive(VORTEX_RING);
        int r = AuraColors.red(rgb), g = AuraColors.green(rgb), b = AuraColors.blue(rgb);

        ps.pushPose();
        ps.translate(0.0, yOffset, 0.0);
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

    private static void renderLightningArcs(PoseStack ps, SubmitNodeCollector collector,
                                            float time, int arcCount, float radius, float height, int rgb, int alpha) {
        var type = RenderTypes.entityTranslucentEmissive(SWIRL_RIBBON);
        int r = AuraColors.red(rgb), g = AuraColors.green(rgb), b = AuraColors.blue(rgb);
        int frame = (int) (time * 0.7f);

        collector.submitCustomGeometry(ps, type, (pose, vc) -> {
            Matrix4f mat = pose.pose();
            for (int a = 0; a < arcCount; a++) {
                float seed = (frame * 13.7f + a * 7.3f);
                float baseAng = (float) (a * 2.0 * Math.PI / arcCount + Math.sin(seed) * 0.45);
                float w = 0.055f;
                int segs = 4;
                for (int s = 0; s < segs; s++) {
                    float t0 = (float) s / segs;
                    float t1 = (float) (s + 1) / segs;
                    float ang0 = baseAng + (float) Math.sin(seed + s * 2.1) * 0.25f;
                    float ang1 = baseAng + (float) Math.sin(seed + (s + 1) * 2.1) * 0.25f;
                    float x0 = (float) Math.cos(ang0) * radius;
                    float z0 = (float) Math.sin(ang0) * radius;
                    float x1 = (float) Math.cos(ang1) * radius;
                    float z1 = (float) Math.sin(ang1) * radius;
                    float y0 = 0.15f + t0 * height;
                    float y1 = 0.15f + t1 * height;
                    float px = (float) -Math.sin(ang0) * w;
                    float pz = (float) Math.cos(ang0) * w;

                    vc.addVertex(mat, x0 - px, y0, z0 - pz).setColor(r, g, b, alpha).setUv(0.4f, t0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
                    vc.addVertex(mat, x0 + px, y0, z0 + pz).setColor(r, g, b, alpha).setUv(0.6f, t0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
                    vc.addVertex(mat, x1 + px, y1, z1 + pz).setColor(r, g, b, alpha).setUv(0.6f, t1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
                    vc.addVertex(mat, x1 - px, y1, z1 - pz).setColor(r, g, b, alpha).setUv(0.4f, t1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
                }
            }
        });
    }

    private static void renderSphere(PoseStack ps, SubmitNodeCollector collector,
                                     float radius, int rgb, int alpha) {
        var type = RenderTypes.entityTranslucentEmissive(VORTEX_RING);
        int r = AuraColors.red(rgb), g = AuraColors.green(rgb), b = AuraColors.blue(rgb);
        int latSegs = 10;
        int lonSegs = 14;

        collector.submitCustomGeometry(ps, type, (pose, vc) -> {
            Matrix4f mat = pose.pose();
            for (int i = 0; i < latSegs; i++) {
                double theta0 = Math.PI * i / latSegs;
                double theta1 = Math.PI * (i + 1) / latSegs;
                float sin0 = (float) Math.sin(theta0), cos0 = (float) Math.cos(theta0);
                float sin1 = (float) Math.sin(theta1), cos1 = (float) Math.cos(theta1);
                float v0 = (float) i / latSegs;
                float v1 = (float) (i + 1) / latSegs;

                for (int j = 0; j < lonSegs; j++) {
                    double phi0 = 2.0 * Math.PI * j / lonSegs;
                    double phi1 = 2.0 * Math.PI * (j + 1) / lonSegs;
                    float cosP0 = (float) Math.cos(phi0), sinP0 = (float) Math.sin(phi0);
                    float cosP1 = (float) Math.cos(phi1), sinP1 = (float) Math.sin(phi1);
                    float u0 = (float) j / lonSegs;
                    float u1 = (float) (j + 1) / lonSegs;

                    float x00 = sin0 * cosP0, y00 = cos0, z00 = sin0 * sinP0;
                    float x01 = sin0 * cosP1, y01 = cos0, z01 = sin0 * sinP1;
                    float x11 = sin1 * cosP1, y11 = cos1, z11 = sin1 * sinP1;
                    float x10 = sin1 * cosP0, y10 = cos1, z10 = sin1 * sinP0;

                    vc.addVertex(mat, x00 * radius, y00 * radius, z00 * radius).setColor(r, g, b, alpha).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x00, y00, z00);
                    vc.addVertex(mat, x01 * radius, y01 * radius, z01 * radius).setColor(r, g, b, alpha).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x01, y01, z01);
                    vc.addVertex(mat, x11 * radius, y11 * radius, z11 * radius).setColor(r, g, b, alpha).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x11, y11, z11);
                    vc.addVertex(mat, x10 * radius, y10 * radius, z10 * radius).setColor(r, g, b, alpha).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x10, y10, z10);
                }
            }
        });
    }
}
