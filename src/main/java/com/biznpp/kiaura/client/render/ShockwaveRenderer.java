package com.biznpp.kiaura.client.render;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraColors;
import com.biznpp.kiaura.aura.AuraData;
import com.biznpp.kiaura.aura.AuraTier;
import com.biznpp.kiaura.client.AuraClientState;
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

import java.util.List;
import java.util.Optional;

/**
 * Renders punchy expanding 3D shockwave rings, colossal energy domes, skyward light pillars,
 * and the growing Light Sphere [I] rising cleanly above the player's raised right palm.
 */
public final class ShockwaveRenderer {
    private static final Identifier SHOCKWAVE_TEX = KiAuraMod.id("textures/effect/aura_shockwave.png");
    private static final Identifier FLAME_TEX = KiAuraMod.id("textures/effect/aura_flame_strip.png");
    private static final int FULL_BRIGHT = 0x00F000F0;

    private ShockwaveRenderer() {}

    public static void render(LevelRenderContext context) {
        PoseStack poseStack = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        if (poseStack == null || collector == null) return;

        Vec3 cam = context.levelState().cameraRenderState.pos;
        long now = System.currentTimeMillis();

        List<AuraClientState.ActiveShockwave> waves = AuraClientState.getActiveShockwaves();
        for (AuraClientState.ActiveShockwave wave : waves) {
            float t = wave.progress(now);
            float radius = Math.max(0.5f, wave.currentRadius(now));
            float fade = (1.0f - t) * (1.0f - t);
            int tierOrd = wave.tier() != null ? wave.tier().ordinal() : 0;
            boolean bigBlast = wave.bigBlast();
            boolean giantSolar = wave.maxRadius() >= 22.0f;
            boolean colossal = wave.maxRadius() >= 55.0f;
            int coreColor = wave.coreColor();
            int bodyColor = wave.bodyColor();
            int edgeColor = wave.edgeColor();
            int sparkColor = wave.sparkColor();

            poseStack.pushPose();
            poseStack.translate(wave.x() - cam.x, wave.y() - cam.y, wave.z() - cam.z);

            float domeExtra = colossal ? 10.5f : (giantSolar ? 3.5f : 0.0f);
            float innerDomeExtra = colossal ? 6.5f : (giantSolar ? 2.4f : 0.0f);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(SHOCKWAVE_TEX), (pose, ringVc) -> {
                Matrix4f m = pose.pose();
                drawDoubleRing(ringVc, m, radius, 0.16f, bodyColor, (bigBlast ? 0.88f : 0.78f) * fade);
                drawDoubleRing(ringVc, m, radius * 0.84f, 0.44f, coreColor, (bigBlast ? 0.62f : 0.50f) * fade);
                drawDoubleRing(ringVc, m, radius * 0.70f, radius * (bigBlast ? 0.18f : 0.11f), edgeColor, 0.56f * fade);
                drawDoubleRing(ringVc, m, radius * 1.08f, 0.24f, sparkColor, (bigBlast ? 0.54f : 0.36f) * fade);

                drawVerticalDomeRibbon(
                    ringVc, m, radius,
                    bigBlast ? (3.2f + tierOrd * 1.65f + domeExtra) : 2.15f,
                    bodyColor, (bigBlast ? 0.64f : 0.54f) * fade, colossal ? 36 : 28
                );
                if (bigBlast) {
                    drawVerticalDomeRibbon(
                        ringVc, m, radius * 0.64f,
                        2.3f + tierOrd * 1.15f + innerDomeExtra,
                        coreColor, 0.48f * fade, colossal ? 28 : 22
                    );
                }
            });

            if (bigBlast && (tierOrd >= AuraTier.DIAMOND.ordinal() || giantSolar) && t < 0.75f) {
                float pillarAlpha = (1.0f - t / 0.75f) * (colossal ? 0.82f : (giantSolar ? 0.72f : 0.58f));
                float pillarW = (1.4f + tierOrd * 0.7f + (colossal ? 5.2f : (giantSolar ? 2.2f : 0.0f))) * (1.0f - t * 0.40f);
                float pillarH = 34.0f + tierOrd * 20.0f + (colossal ? 75.0f : (giantSolar ? 36.0f : 0.0f));
                collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_TEX), (pose, beamVc) -> {
                    Matrix4f m = pose.pose();
                    drawPillar(beamVc, m, pillarW, pillarH, sparkColor, pillarAlpha);
                    drawPillar(beamVc, m, pillarW * 0.46f, pillarH * 0.90f, coreColor, pillarAlpha * 0.78f);
                });
            }

            poseStack.popPose();
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            for (Player p : mc.level.players()) {
                AuraData pData = AuraAttachments.get(p);
                if (!pData.lightSphereCharging()) continue;
                Optional<AuraTier> tierOpt = pData.tier();
                if (tierOpt.isEmpty()) continue;
                renderLightSphere(poseStack, collector, cam, p, tierOpt.get(), pData, partialTick);
            }
        }
    }

    private static void renderLightSphere(
        PoseStack poseStack,
        SubmitNodeCollector collector,
        Vec3 cam,
        Player player,
        AuraTier tier,
        AuraData data,
        float partialTick
    ) {
        float ticks = data.lightSphereTicks() + partialTick;
        float seconds = ticks / 20.0f;
        float sphereRadius = (float) Math.min(14.0, 0.45 + seconds * 0.85 + Math.pow(seconds, 1.38) * 0.16);
        float pulse = 1.0f + 0.03f * (float) Math.sin(ticks * 0.35f);
        float drawR = sphereRadius * pulse;

        AuraColors resolved = data.resolvedColors(tier);
        int coreColor = resolved.coreColor();
        int bodyColor = resolved.bodyColor();
        int edgeColor = resolved.edgeColor();
        int sparkColor = resolved.sparkColor();

        double yawRad = Math.toRadians(player.getYRot());
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);

        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();

        // Keep bottom of sphere strictly ABOVE Steve's raised right hand so it never covers him
        float palmGap = 0.65f + drawR * 0.08f;
        float handWeight = Math.max(0.0f, 1.0f - sphereRadius / 2.5f);
        double handX = px + rightX * 0.42;
        double handY = py + 2.38;
        double handZ = pz + rightZ * 0.42;

        double sx = px + rightX * 0.35 * handWeight;
        double sy = py + 2.50 + palmGap + drawR;
        double sz = pz + rightZ * 0.35 * handWeight;

        // Vertical energy conduit connecting Steve's raised palm to bottom of the sphere
        double conduitTopY = sy - drawR * 0.84;
        float beamLen = (float) Math.max(0.2, conduitTopY - handY);
        poseStack.pushPose();
        poseStack.translate(handX - cam.x, handY - cam.y, handZ - cam.z);
        float beamW = 0.10f + Math.min(0.42f, drawR * 0.04f);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_TEX), (pose, vc) -> {
            Matrix4f m = pose.pose();
            drawPillar(vc, m, beamW, beamLen, bodyColor, 0.56f);
            drawPillar(vc, m, beamW * 0.45f, beamLen, coreColor, 0.72f);
        });
        poseStack.popPose();

        // Translucent 3-layer glowing sphere (rich color, controlled alpha -> never washes out Steve)
        poseStack.pushPose();
        poseStack.translate(sx - cam.x, sy - cam.y, sz - cam.z);

        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_TEX), (pose, vc) -> {
            Matrix4f m = pose.pose();
            drawSphereShell(vc, m, drawR * 0.40f, coreColor, 0.84f, 12, 16);
            drawSphereShell(vc, m, drawR * 0.72f, bodyColor, 0.44f, 14, 20);
            drawSphereShell(vc, m, drawR, edgeColor, 0.24f, 14, 20);
        });

        // 3 tilted orbital energy rings swirling around the sphere
        float spin = ticks * 3.8f;

        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(28.0f));
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(SHOCKWAVE_TEX),
            (pose, vc) -> drawDoubleRing(vc, pose.pose(), drawR * 1.18f, 0.0f, sparkColor, 0.54f));
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(-34.0f));
        poseStack.mulPose(Axis.YP.rotationDegrees(-spin * 0.82f));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(SHOCKWAVE_TEX),
            (pose, vc) -> drawDoubleRing(vc, pose.pose(), drawR * 1.28f, 0.0f, bodyColor, 0.42f));
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(-62.0f));
        poseStack.mulPose(Axis.ZP.rotationDegrees(22.0f));
        poseStack.mulPose(Axis.YP.rotationDegrees(spin * 1.15f));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(SHOCKWAVE_TEX),
            (pose, vc) -> drawDoubleRing(vc, pose.pose(), drawR * 1.08f, 0.0f, coreColor, 0.48f));
        poseStack.popPose();

        poseStack.popPose();
    }

    private static void drawSphereShell(VertexConsumer vc, Matrix4f m, float radius, int rgb, float alpha, int latSegs, int lonSegs) {
        float r = AuraTier.red(rgb), g = AuraTier.green(rgb), b = AuraTier.blue(rgb);
        for (int lat = 0; lat < latSegs; lat++) {
            double phi0 = -Math.PI * 0.5 + (Math.PI * lat) / latSegs;
            double phi1 = -Math.PI * 0.5 + (Math.PI * (lat + 1)) / latSegs;
            float cosP0 = (float) Math.cos(phi0), sinP0 = (float) Math.sin(phi0);
            float cosP1 = (float) Math.cos(phi1), sinP1 = (float) Math.sin(phi1);

            for (int lon = 0; lon < lonSegs; lon++) {
                double th0 = (2.0 * Math.PI * lon) / lonSegs;
                double th1 = (2.0 * Math.PI * (lon + 1)) / lonSegs;
                float cosT0 = (float) Math.cos(th0), sinT0 = (float) Math.sin(th0);
                float cosT1 = (float) Math.cos(th1), sinT1 = (float) Math.sin(th1);

                float x00 = radius * cosP0 * cosT0, y00 = radius * sinP0, z00 = radius * cosP0 * sinT0;
                float x10 = radius * cosP1 * cosT0, y10 = radius * sinP1, z10 = radius * cosP1 * sinT0;
                float x11 = radius * cosP1 * cosT1, y11 = radius * sinP1, z11 = radius * cosP1 * sinT1;
                float x01 = radius * cosP0 * cosT1, y01 = radius * sinP0, z01 = radius * cosP0 * sinT1;

                // Sample solid middle region of FLAME_TEX so sphere has zero transparent seams
                vc.addVertex(m, x00, y00, z00).setColor(r, g, b, alpha).setUv(0.45f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(cosP0 * cosT0, sinP0, cosP0 * sinT0);
                vc.addVertex(m, x10, y10, z10).setColor(r, g, b, alpha).setUv(0.45f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(cosP1 * cosT0, sinP1, cosP1 * sinT0);
                vc.addVertex(m, x11, y11, z11).setColor(r, g, b, alpha).setUv(0.55f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(cosP1 * cosT1, sinP1, cosP1 * sinT1);
                vc.addVertex(m, x01, y01, z01).setColor(r, g, b, alpha).setUv(0.55f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(cosP0 * cosT1, sinP0, cosP0 * sinT1);
            }
        }
    }

    private static void drawDoubleRing(VertexConsumer vc, Matrix4f m, float rSize, float y, int rgb, float alpha) {
        float r = AuraTier.red(rgb), g = AuraTier.green(rgb), b = AuraTier.blue(rgb);
        // Top side
        vc.addVertex(m, -rSize, y, -rSize).setColor(r, g, b, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, -rSize, y, rSize).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, rSize, y, rSize).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, rSize, y, -rSize).setColor(r, g, b, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        // Underside so tilted orbital rings and ground waves are visible from below
        vc.addVertex(m, -rSize, y, -rSize).setColor(r, g, b, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, -1, 0);
        vc.addVertex(m, rSize, y, -rSize).setColor(r, g, b, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, -1, 0);
        vc.addVertex(m, rSize, y, rSize).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, -1, 0);
        vc.addVertex(m, -rSize, y, rSize).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, -1, 0);
    }

    private static void drawVerticalDomeRibbon(VertexConsumer vc, Matrix4f m, float radius, float height, int rgb, float alpha, int segments) {
        float r = AuraTier.red(rgb), g = AuraTier.green(rgb), b = AuraTier.blue(rgb);
        for (int i = 0; i < segments; i++) {
            double a0 = (2.0 * Math.PI * i) / segments;
            double a1 = (2.0 * Math.PI * (i + 1)) / segments;
            float x0 = (float) Math.cos(a0) * radius;
            float z0 = (float) Math.sin(a0) * radius;
            float x1 = (float) Math.cos(a1) * radius;
            float z1 = (float) Math.sin(a1) * radius;

            vc.addVertex(m, x0, 0.0f, z0).setColor(r, g, b, alpha).setUv(0.0f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
            vc.addVertex(m, x1, 0.0f, z1).setColor(r, g, b, alpha).setUv(1.0f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
            vc.addVertex(m, x1, height, z1).setColor(r, g, b, 0.0f).setUv(1.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
            vc.addVertex(m, x0, height, z0).setColor(r, g, b, 0.0f).setUv(0.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        }
    }

    private static void drawPillar(VertexConsumer vc, Matrix4f m, float halfW, float h, int rgb, float alpha) {
        float r = AuraTier.red(rgb), g = AuraTier.green(rgb), b = AuraTier.blue(rgb);
        vc.addVertex(m, -halfW, 0, 0).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, halfW, 0, 0).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, halfW, h, 0).setColor(r, g, b, 0.0f).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, -halfW, h, 0).setColor(r, g, b, 0.0f).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);

        vc.addVertex(m, 0, 0, -halfW).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(1, 0, 0);
        vc.addVertex(m, 0, 0, halfW).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(1, 0, 0);
        vc.addVertex(m, 0, h, halfW).setColor(r, g, b, 0.0f).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(1, 0, 0);
        vc.addVertex(m, 0, h, -halfW).setColor(r, g, b, 0.0f).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(1, 0, 0);
    }
}
