package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraColors;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Vẽ sóng xung kích [G], mái vòm nổ Mặt Trời mini [I] và cột sáng Combo. */
public final class ShockwaveRenderer {
    private ShockwaveRenderer() {}

    public static void render(LevelRenderContext context) {
        PoseStack ps = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        if (ps == null || collector == null) return;

        Vec3 cam = context.levelState().cameraRenderState.pos;
        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        var ringType = RenderTypes.entityTranslucentEmissive(AuraRenderLayer.VORTEX_RING);
        var ribbonType = RenderTypes.entityTranslucentEmissive(AuraRenderLayer.SWIRL_RIBBON);

        for (ClientAuraState.ActiveShockwave sw : ClientAuraState.getShockwaves()) {
            float progress = sw.progress(partialTick);
            float inv = 1.0f - progress;
            float ease = 1.0f - inv * inv * inv; // Bung nhanh lúc đầu, chậm dần về cuối
            float rad = Math.max(0.6f, sw.maxRadius * ease);
            int alpha = (int) (235 * (1.0f - progress * progress));
            if (alpha <= 4) continue;

            ps.pushPose();
            ps.translate(sw.x - cam.x, sw.y - cam.y + 0.08, sw.z - cam.z);

            // 1. Vòng sóng chính trên mặt đất
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(progress * (sw.isLightSphere ? 220.0f : 140.0f)));
            collector.submitCustomGeometry(ps, ringType, (pose, vc) ->
                    drawFlatQuad(pose.pose(), vc, rad, sw.bodyRgb, alpha));
            ps.popPose();

            if (sw.isLightSphere) {
                // 2. Mái vòm năng lượng 3D lan rộng tới đúng bán kính nổ
                int domeAlpha = (int) (alpha * 0.52f);
                if (domeAlpha > 4) {
                    collector.submitCustomGeometry(ps, ringType, (pose, vc) ->
                            drawDome(pose.pose(), vc, rad * 0.92f, sw.bodyRgb, domeAlpha));
                }

                // 3. Hai vòng xung kích chéo nhau quay ngược chiều
                ps.pushPose();
                ps.mulPose(Axis.XP.rotationDegrees(90.0f));
                ps.mulPose(Axis.ZP.rotationDegrees(-progress * 180.0f));
                int crossAlpha = (int) (alpha * 0.80f);
                collector.submitCustomGeometry(ps, ringType, (pose, vc) ->
                        drawFlatQuad(pose.pose(), vc, rad * 0.84f, sw.rimRgb, crossAlpha));
                ps.popPose();

                ps.pushPose();
                ps.translate(0.0, 0.6 + progress * 2.2, 0.0);
                ps.mulPose(Axis.YP.rotationDegrees(-progress * 260.0f));
                int outerAlpha = (int) (alpha * 0.72f);
                collector.submitCustomGeometry(ps, ringType, (pose, vc) ->
                        drawFlatQuad(pose.pose(), vc, rad * 0.65f, sw.rimRgb, outerAlpha));
                ps.popPose();
            } else {
                // Vòng sóng phụ xếp tầng cho chiêu [G]
                ps.pushPose();
                ps.translate(0.0, 0.35 + progress * 1.1, 0.0);
                ps.mulPose(Axis.YP.rotationDegrees(-progress * 190.0f));
                int subAlpha = (int) (alpha * 0.78f);
                collector.submitCustomGeometry(ps, ringType, (pose, vc) ->
                        drawFlatQuad(pose.pose(), vc, rad * 0.74f, sw.rimRgb, subAlpha));
                ps.popPose();
            }

            // 4. Cột năng lượng thẳng đứng nếu là pha nổ Combo
            if (sw.isCombo) {
                float pillarR = Math.max(0.8f, rad * 0.16f * (1.0f - progress * 0.6f));
                float pillarH = Math.min(64.0f, 14.0f + sw.maxRadius * 0.65f);
                int pillarAlpha = (int) (alpha * 0.82f);
                collector.submitCustomGeometry(ps, ribbonType, (pose, vc) ->
                        drawPillar(pose.pose(), vc, pillarR, pillarH, sw.rimRgb, pillarAlpha));
            }

            ps.popPose();
        }
    }

    private static void drawFlatQuad(Matrix4f mat, VertexConsumer vc, float r, int rgb, int a) {
        int red = AuraColors.red(rgb), grn = AuraColors.green(rgb), blu = AuraColors.blue(rgb);
        vc.addVertex(mat, -r, 0, -r).setColor(red, grn, blu, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        vc.addVertex(mat, -r, 0,  r).setColor(red, grn, blu, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        vc.addVertex(mat,  r, 0,  r).setColor(red, grn, blu, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        vc.addVertex(mat,  r, 0, -r).setColor(red, grn, blu, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
    }

    private static void drawDome(Matrix4f mat, VertexConsumer vc, float radius, int rgb, int alpha) {
        int r = AuraColors.red(rgb), g = AuraColors.green(rgb), b = AuraColors.blue(rgb);
        int latSegs = 6;
        int lonSegs = 14;

        for (int i = 0; i < latSegs; i++) {
            double theta0 = (Math.PI * 0.5) * i / latSegs;
            double theta1 = (Math.PI * 0.5) * (i + 1) / latSegs;
            float sin0 = (float) Math.sin(theta0), cos0 = (float) Math.cos(theta0);
            float sin1 = (float) Math.sin(theta1), cos1 = (float) Math.cos(theta1);
            float v0 = (float) i / latSegs;
            float v1 = (float) (i + 1) / latSegs;
            int a0 = (int) (alpha * (1.0f - v0 * 0.7f));
            int a1 = (int) (alpha * (1.0f - v1 * 0.7f));

            for (int j = 0; j < lonSegs; j++) {
                double phi0 = 2.0 * Math.PI * j / lonSegs;
                double phi1 = 2.0 * Math.PI * (j + 1) / lonSegs;
                float cosP0 = (float) Math.cos(phi0), sinP0 = (float) Math.sin(phi0);
                float cosP1 = (float) Math.cos(phi1), sinP1 = (float) Math.sin(phi1);
                float u0 = (float) j / lonSegs;
                float u1 = (float) (j + 1) / lonSegs;

                float x00 = cos0 * cosP0, y00 = sin0, z00 = cos0 * sinP0;
                float x01 = cos0 * cosP1, y01 = sin0, z01 = cos0 * sinP1;
                float x11 = cos1 * cosP1, y11 = sin1, z11 = cos1 * sinP1;
                float x10 = cos1 * cosP0, y10 = sin1, z10 = cos1 * sinP0;

                vc.addVertex(mat, x00 * radius, y00 * radius, z00 * radius).setColor(r, g, b, a0).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x00, y00, z00);
                vc.addVertex(mat, x01 * radius, y01 * radius, z01 * radius).setColor(r, g, b, a0).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x01, y01, z01);
                vc.addVertex(mat, x11 * radius, y11 * radius, z11 * radius).setColor(r, g, b, a1).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x11, y11, z11);
                vc.addVertex(mat, x10 * radius, y10 * radius, z10 * radius).setColor(r, g, b, a1).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x10, y10, z10);
            }
        }
    }

    private static void drawPillar(Matrix4f mat, VertexConsumer vc, float radius, float height, int rgb, int alpha) {
        int r = AuraColors.red(rgb), g = AuraColors.green(rgb), b = AuraColors.blue(rgb);
        int segs = 10;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / segs);
            float a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
            float x0 = (float) Math.cos(a0) * radius;
            float z0 = (float) Math.sin(a0) * radius;
            float x1 = (float) Math.cos(a1) * radius;
            float z1 = (float) Math.sin(a1) * radius;
            float u0 = (float) i / segs;
            float u1 = (float) (i + 1) / segs;

            vc.addVertex(mat, x0, 0.0f,   z0).setColor(r, g, b, alpha).setUv(u0, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x0, 0, z0);
            vc.addVertex(mat, x1, 0.0f,   z1).setColor(r, g, b, alpha).setUv(u1, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x1, 0, z1);
            vc.addVertex(mat, x1, height, z1).setColor(r, g, b, 0).setUv(u1, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x1, 0, z1);
            vc.addVertex(mat, x0, height, z0).setColor(r, g, b, 0).setUv(u0, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x0, 0, z0);
        }
    }
}
