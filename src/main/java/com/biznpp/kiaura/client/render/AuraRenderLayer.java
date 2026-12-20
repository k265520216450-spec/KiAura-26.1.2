package com.biznpp.kiaura.client.render;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraTier;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;

import java.util.Optional;
import java.util.Random;

/**
 * Multi-layer Dragon Ball Goku-style Ki Aura renderer:
 * 1) Multi-layer surging upward flame ribbons around the body (additive/emissive glow)
 * 2) Rotating ground energy ring pulsing underneath the player's feet
 * 3) Arcane tilted rune circles orbiting Gold/Diamond/Netherite users
 * 4) Procedural crackling lightning arcs for Diamond & Netherite
 */
public class AuraRenderLayer<S extends AvatarRenderState, M extends PlayerModel> extends RenderLayer<S, M> {
    private static final Identifier FLAME_TEX = KiAuraMod.id("textures/effect/aura_flame_strip.png");
    private static final Identifier GROUND_RING_TEX = KiAuraMod.id("textures/effect/aura_ground_ring.png");
    private static final Identifier RUNE_TEX = KiAuraMod.id("textures/effect/aura_rune_circle.png");
    private static final int FULL_BRIGHT = 0x00F000F0;

    public AuraRenderLayer(RenderLayerParent<S, M> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector nodeCollector, int packedLight, S state, float yRot, float xRot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Entity entity = mc.level.getEntity(state.id);
        if (!(entity instanceof AbstractClientPlayer player)) return;

        Optional<AuraTier> tierOpt = AuraAttachments.get(player).tier();
        if (tierOpt.isEmpty()) return;

        AuraTier tier = tierOpt.get();
        boolean isFirstPersonSelf = (player == mc.player && mc.options.getCameraType().isFirstPerson());
        float opacityScale = isFirstPersonSelf ? 0.16f : 1.0f;

        float time = (player.tickCount + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)) * 0.08f;

        // Player model coords have y=0 near head/shoulders and y=1.5 at feet
        poseStack.pushPose();
        poseStack.translate(0.0f, 1.48f, 0.0f);

        // Layer 1: Vong nang luong duoi chan xoay nhip tho
        renderGroundRing(poseStack, nodeCollector, tier, time, opacityScale);

        // Layer 2: Ngon lua khi cong Songoku boc len xoan oc quanh than
        renderKiFlames(poseStack, nodeCollector, tier, time, opacityScale);

        // Layer 3: Vong co tu xoay nghieng cho cap cao (Gold/Diamond/Netherite)
        if (tier.runeCircles > 0) {
            renderRuneCircles(poseStack, nodeCollector, tier, time, opacityScale);
        }

        // Layer 4: Tia set giat quanh nguoi cho Diamond & Netherite
        if (tier.lightningArcs > 0 && !isFirstPersonSelf) {
            renderLightningArcs(poseStack, nodeCollector, tier, player.tickCount, opacityScale);
        }

        poseStack.popPose();
    }

    private void renderGroundRing(PoseStack poseStack, SubmitNodeCollector nodeCollector, AuraTier tier, float time, float alphaScale) {
        float pulse = 1.0f + 0.08f * (float) Math.sin(time * 2.4f);
        float radius = (1.15f + tier.ordinal() * 0.34f) * pulse;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(time * (28.0f + tier.ordinal() * 14.0f)));
        nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GROUND_RING_TEX),
            (pose, vc) -> drawFlatDisc(vc, pose.pose(), radius, -0.02f, tier.midColor, 0.78f * alphaScale));
        poseStack.popPose();

        if (tier.ordinal() >= AuraTier.GOLD.ordinal()) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-time * (42.0f + tier.ordinal() * 12.0f)));
            nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GROUND_RING_TEX),
                (pose, vc) -> drawFlatDisc(vc, pose.pose(), radius * 0.72f, 0.04f, tier.coreColor, 0.62f * alphaScale));
            poseStack.popPose();
        }
    }

    private void renderKiFlames(PoseStack poseStack, SubmitNodeCollector nodeCollector, AuraTier tier, float time, float alphaScale) {
        for (int layer = 0; layer < tier.flameLayers; layer++) {
            float layerFrac = (float) layer / Math.max(1, tier.flameLayers - 1);
            int color = layer == 0 ? tier.coreColor : (layer < tier.flameLayers - 1 ? tier.midColor : tier.outerColor);
            float ringRad = 0.42f + layerFrac * (0.36f + tier.ordinal() * 0.14f);
            float height = tier.flameHeight * (0.90f + 0.22f * layerFrac);
            float alpha = (0.72f - layerFrac * 0.26f) * alphaScale;
            int ribbons = 6 + layer * 2 + tier.ordinal();

            poseStack.pushPose();
            float spinDir = (layer % 2 == 0) ? 1.0f : -1.0f;
            poseStack.mulPose(Axis.YP.rotationDegrees(time * spinDir * (22.0f + layer * 13.0f)));

            for (int i = 0; i < ribbons; i++) {
                float angleDeg = (360.0f / ribbons) * i;
                float wave = 0.14f * (float) Math.sin(time * 5.2f + i * 1.37f + layer * 2.1f);
                float h = height * (0.85f + 0.25f * (float) Math.sin(time * 6.5f + i * 2.1f));
                float w = (0.34f + 0.10f * layerFrac + tier.ordinal() * 0.05f);

                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(angleDeg));
                poseStack.translate(0.0f, 0.0f, ringRad + wave * 0.28f);
                poseStack.mulPose(Axis.XP.rotationDegrees(-10.0f - wave * 28.0f));
                nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_TEX),
                    (pose, vc) -> drawFlameQuad(vc, pose.pose(), w, h, color, alpha));
                poseStack.popPose();
            }
            poseStack.popPose();
        }
    }

    private void renderRuneCircles(PoseStack poseStack, SubmitNodeCollector nodeCollector, AuraTier tier, float time, float alphaScale) {
        for (int i = 0; i < tier.runeCircles; i++) {
            int runeColor = i == 0 ? tier.accentColor : tier.midColor;
            float radius = 1.05f + i * 0.32f + tier.ordinal() * 0.12f;
            poseStack.pushPose();
            poseStack.translate(0.0f, -0.75f - i * 0.28f, 0.0f);
            float tilt = i == 0 ? 22.0f : -34.0f;
            poseStack.mulPose(Axis.XP.rotationDegrees(tilt));
            poseStack.mulPose(Axis.ZP.rotationDegrees(i == 0 ? 15.0f : -20.0f));
            poseStack.mulPose(Axis.YP.rotationDegrees(time * (i == 0 ? 55.0f : -68.0f)));
            nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(RUNE_TEX),
                (pose, vc) -> drawFlatDisc(vc, pose.pose(), radius, 0.0f, runeColor, 0.65f * alphaScale));
            poseStack.popPose();
        }
    }

    private void renderLightningArcs(PoseStack poseStack, SubmitNodeCollector nodeCollector, AuraTier tier, int tickCount, float alphaScale) {
        nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_TEX), (pose, vc) -> {
            // Reseed every 2 ticks for authentic crackling Super Saiyan 2 spark flicker
            Random rng = new Random((tickCount / 2L) * 31337L + tier.ordinal() * 997L);
            Matrix4f mat = pose.pose();

            for (int a = 0; a < tier.lightningArcs; a++) {
                float baseAngle = rng.nextFloat() * (float) (Math.PI * 2.0);
                float r = 0.55f + rng.nextFloat() * (0.45f + tier.ordinal() * 0.18f);
                float px = (float) Math.cos(baseAngle) * r;
                float pz = (float) Math.sin(baseAngle) * r;
                float py = -0.1f - rng.nextFloat() * 0.4f;

                int segments = 5;
                for (int s = 0; s < segments; s++) {
                    float nx = px + (rng.nextFloat() - 0.5f) * 0.55f;
                    float ny = py - 0.32f - rng.nextFloat() * 0.25f;
                    float nz = pz + (rng.nextFloat() - 0.5f) * 0.55f;
                    drawBoltSegment(vc, mat, px, py, pz, nx, ny, nz, 0.032f, tier.accentColor, 0.92f * alphaScale);
                    drawBoltSegment(vc, mat, px, py, pz, nx, ny, nz, 0.015f, 0xFFFFFF, 0.98f * alphaScale);
                    px = nx; py = ny; pz = nz;
                }
            }
        });
    }

    private void drawFlameQuad(VertexConsumer vc, Matrix4f m, float halfW, float h, int rgb, float alpha) {
        float r = AuraTier.red(rgb), g = AuraTier.green(rgb), b = AuraTier.blue(rgb);
        // Flip Y upward because PlayerModel Y axis points downward
        vc.addVertex(m, -halfW, 0.0f, 0.0f).setColor(r, g, b, alpha).setUv(0.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, halfW, 0.0f, 0.0f).setColor(r, g, b, alpha).setUv(1.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, halfW, -h, 0.0f).setColor(r, g, b, alpha * 0.4f).setUv(1.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, -halfW, -h, 0.0f).setColor(r, g, b, alpha * 0.4f).setUv(0.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
    }

    private void drawFlatDisc(VertexConsumer vc, Matrix4f m, float rSize, float yOffset, int rgb, float alpha) {
        float r = AuraTier.red(rgb), g = AuraTier.green(rgb), b = AuraTier.blue(rgb);
        vc.addVertex(m, -rSize, yOffset, -rSize).setColor(r, g, b, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, -rSize, yOffset, rSize).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, rSize, yOffset, rSize).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(m, rSize, yOffset, -rSize).setColor(r, g, b, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 1, 0);
    }

    private void drawBoltSegment(VertexConsumer vc, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, float w, int rgb, float a) {
        float r = AuraTier.red(rgb), g = AuraTier.green(rgb), b = AuraTier.blue(rgb);
        vc.addVertex(m, x1 - w, y1, z1).setColor(r, g, b, a).setUv(0.45f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, x1 + w, y1, z1).setColor(r, g, b, a).setUv(0.55f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, x2 + w, y2, z2).setColor(r, g, b, a).setUv(0.55f, 0.6f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, x2 - w, y2, z2).setColor(r, g, b, a).setUv(0.45f, 0.6f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
    }
}
