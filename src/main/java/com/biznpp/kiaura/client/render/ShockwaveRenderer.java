package com.biznpp.kiaura.client.render;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraTier;
import com.biznpp.kiaura.client.AuraClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Renders expanding 3D shockwave rings, energy domes, and skyward light pillars
 * using custom 4-layer AuraColors (small [F]/[G] charge pulses skip the skyward pillar).
 */
public final class ShockwaveRenderer {
    private static final Identifier SHOCKWAVE_TEX = KiAuraMod.id("textures/effect/aura_shockwave.png");
    private static final Identifier FLAME_TEX = KiAuraMod.id("textures/effect/aura_flame_strip.png");
    private static final int FULL_BRIGHT = 0x00F000F0;

    private ShockwaveRenderer() {}

    public static void render(LevelRenderContext context) {
        List<AuraClientState.ActiveShockwave> waves = AuraClientState.getActiveShockwaves();
        if (waves.isEmpty()) return;

        PoseStack poseStack = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        if (poseStack == null || collector == null) return;

        Vec3 cam = context.levelState().cameraRenderState.pos;
        long now = System.currentTimeMillis();

        for (AuraClientState.ActiveShockwave wave : waves) {
            float t = wave.progress(now);
            float radius = Math.max(0.5f, wave.currentRadius(now));
            float fade = (1.0f - t) * (1.0f - t);
            int tierOrd = wave.tier() != null ? wave.tier().ordinal() : 0;
            boolean bigBlast = wave.bigBlast();
            int coreColor = wave.coreColor();
            int bodyColor = wave.bodyColor();
            int edgeColor = wave.edgeColor();
            int sparkColor = wave.sparkColor();

            poseStack.pushPose();
            poseStack.translate(wave.x() - cam.x, wave.y() - cam.y, wave.z() - cam.z);

            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(SHOCKWAVE_TEX), (pose, ringVc) -> {
                Matrix4f m = pose.pose();
                drawHorizontalRing(ringVc, m, radius, 0.15f, bodyColor, 0.85f * fade);
                drawHorizontalRing(ringVc, m, radius * 0.85f, 0.45f, coreColor, 0.62f * fade);
                drawHorizontalRing(ringVc, m, radius * 0.72f, radius * 0.16f, edgeColor, 0.55f * fade);
                if (bigBlast) {
                    drawHorizontalRing(ringVc, m, radius * 1.06f, 0.28f, sparkColor, 0.52f * fade);
                }
                drawVerticalDomeRibbon(
                    ringVc, m, radius,
                    bigBlast ? (2.4f + tierOrd * 1.45f) : 1.6f,
                    bodyColor, 0.58f * fade, 24
                );
                if (bigBlast) {
                    drawVerticalDomeRibbon(
                        ringVc, m, radius * 0.62f,
                        1.8f + tierOrd * 0.95f,
                        coreColor, 0.48f * fade, 20
                    );
                }
            });

            if (bigBlast && tierOrd >= AuraTier.DIAMOND.ordinal() && t < 0.65f) {
                float pillarAlpha = (1.0f - t / 0.65f) * 0.65f;
                float pillarW = (1.2f + tierOrd * 0.65f) * (1.0f - t * 0.45f);
                float pillarH = 28.0f + tierOrd * 18.0f;
                collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_TEX), (pose, beamVc) -> {
                    Matrix4f m = pose.pose();
                    drawPillar(beamVc, m, pillarW, pillarH, sparkColor, pillarAlpha);
                    drawPillar(beamVc, m, pillarW * 0.48f, pillarH * 0.85f, coreColor, pillarAlpha * 0.82f);
                });
            }

            poseStack.popPose();
        }
    }

    private static void drawHorizontalRing(VertexConsumer vc, Matrix4f m, float rSize, float y, int rgb, float alpha) {
        float r = AuraTier.red(rgb), g = AuraTier.green(rgb), b = AuraTier.blue(rgb);
        vc.addVertex(m, -rSize, y, -rSize).setColor(r, g, b, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, -rSize, y, rSize).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, rSize, y, rSize).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, rSize, y, -rSize).setColor(r, g, b, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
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
