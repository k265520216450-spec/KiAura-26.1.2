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

/** Renders expanding [G] Shockwave & [I] Light Sphere detonation rings using aura_vortex_ring.png. */
public final class ShockwaveRenderer {
    private ShockwaveRenderer() {}

    public static void render(LevelRenderContext context) {
        PoseStack ps = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        if (ps == null || collector == null) return;

        Vec3 cam = context.levelState().cameraRenderState.pos;
        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        var ringType = RenderTypes.entityTranslucentEmissive(AuraRenderLayer.VORTEX_RING);

        for (ClientAuraState.ActiveShockwave sw : ClientAuraState.getShockwaves()) {
            float progress = Math.min(1.0f, (sw.ageTicks + partialTick) / sw.maxTicks);
            float ease = 1.0f - (1.0f - progress) * (1.0f - progress);
            float rad = Math.max(0.5f, sw.maxRadius * ease);
            int alpha = (int) (235 * (1.0f - progress));
            if (alpha <= 4) continue;

            ps.pushPose();
            ps.translate(sw.x - cam.x, sw.y - cam.y + 0.08, sw.z - cam.z);
            ps.mulPose(Axis.YP.rotationDegrees(progress * (sw.isLightSphere ? 260.0f : 140.0f)));
            collector.submitCustomGeometry(ps, ringType, (pose, vc) ->
                    drawFlatQuad(pose.pose(), vc, rad, sw.bodyRgb, alpha));

            if (sw.isLightSphere) {
                ps.mulPose(Axis.XP.rotationDegrees(90.0f));
                int subAlpha = (int) (alpha * 0.85f);
                collector.submitCustomGeometry(ps, ringType, (pose, vc) ->
                        drawFlatQuad(pose.pose(), vc, rad * 0.85f, sw.rimRgb, subAlpha));
            } else {
                ps.translate(0.0, 0.35 + progress * 0.8, 0.0);
                int subAlpha = (int) (alpha * 0.75f);
                collector.submitCustomGeometry(ps, ringType, (pose, vc) ->
                        drawFlatQuad(pose.pose(), vc, rad * 0.72f, sw.rimRgb, subAlpha));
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
}
