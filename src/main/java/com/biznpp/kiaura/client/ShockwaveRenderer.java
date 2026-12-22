package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraColors;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

/** Renders expanding [G] Shockwave & [I] Light Sphere detonation rings using aura_vortex_ring.png. */
public final class ShockwaveRenderer {
    private ShockwaveRenderer() {}

    public static void render(PoseStack ps, MultiBufferSource buffers,
                              double camX, double camY, double camZ, float partialTick) {
        RenderType ringType = RenderType.entityTranslucent(AuraRenderLayer.VORTEX_RING);
        VertexConsumer vc = buffers.getBuffer(ringType);

        for (ClientAuraState.ActiveShockwave sw : ClientAuraState.getShockwaves()) {
            float progress = Math.min(1.0f, (sw.ageTicks + partialTick) / sw.maxTicks);
            float ease = 1.0f - (1.0f - progress) * (1.0f - progress);
            float rad = Math.max(0.5f, sw.maxRadius * ease);
            int alpha = (int) (235 * (1.0f - progress));
            if (alpha <= 4) continue;

            ps.pushPose();
            ps.translate(sw.x - camX, sw.y - camY + 0.08, sw.z - camZ);
            ps.mulPose(Axis.YP.rotationDegrees(progress * (sw.isLightSphere ? 260.0f : 140.0f)));
            drawFlatQuad(ps.last().pose(), vc, rad, sw.bodyRgb, alpha);

            if (sw.isLightSphere) {
                ps.mulPose(Axis.XP.rotationDegrees(90.0f));
                drawFlatQuad(ps.last().pose(), vc, rad * 0.85f, sw.rimRgb, (int) (alpha * 0.85f));
            } else {
                ps.translate(0.0, 0.35 + progress * 0.8, 0.0);
                drawFlatQuad(ps.last().pose(), vc, rad * 0.72f, sw.rimRgb, (int) (alpha * 0.75f));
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
