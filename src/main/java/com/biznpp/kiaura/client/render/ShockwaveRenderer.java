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
 * when any player triggers [G] Shockwave Burst.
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
            AuraTier tier = wave.tier();

            poseStack.pushPose();
            poseStack.translate(wave.x() - cam.x, wave.y() - cam.y, wave.z() - cam.z);

            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(SHOCKWAVE_TEX), (pose, ringVc) -> {
                Matrix4f m = pose.pose();
                // 1. Vong song xung kich chinh (horizontal ring 12/22/35/50 blocks!)
                drawHorizontalRing(ringVc, m, radius, 0.15f, tier.midColor, 0.95f * fade);
                drawHorizontalRing(ringVc, m, radius * 0.85f, 0.45f, tier.coreColor, 0.72f * fade);

                // 2. Vong song thu 2 nho len thanh vom 3D ban cau
                drawHorizontalRing(ringVc, m, radius * 0.72f, radius * 0.16f, tier.outerColor, 0.55f * fade);
                drawVerticalDomeRibbon(ringVc, m, radius, 2.2f + tier.ordinal() * 1.4f, tier.midColor, 0.62f * fade, 24);
            });

            // 3. Cot sang ban thang len troi cho Diamond & Netherite
            if (tier.ordinal() >= AuraTier.DIAMOND.ordinal() && t < 0.65f) {
                float pillarAlpha = (1.0f - t / 0.65f) * 0.7f;
                float pillarW = (1.2f + tier.ordinal() * 0.65f) * (1.0f - t * 0.45f);
                collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_TEX), (pose, beamVc) ->
                    drawPillar(beamVc, pose.pose(), pillarW, 28.0f + tier.ordinal() * 18.0f, tier.accentColor, pillarAlpha)
                );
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
        // Crossed quads so beam looks volumetric from all angles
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
