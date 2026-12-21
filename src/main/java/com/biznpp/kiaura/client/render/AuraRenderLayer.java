package com.biznpp.kiaura.client.render;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraColors;
import com.biznpp.kiaura.aura.AuraData;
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
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Optional;
import java.util.Random;

/**
 * Deeper, blazing Dragon Ball-style Ki Aura renderer with custom 4-layer AuraColors.
 * Clears view completely in first person and erupts with both Ki charge [F] and burst hold [G].
 */
public class AuraRenderLayer<S extends AvatarRenderState, M extends PlayerModel> extends RenderLayer<S, M> {
    private static final Identifier FLAME_TEX = KiAuraMod.id("textures/effect/aura_flame_strip.png");
    private static final Identifier GROUND_RING_TEX = KiAuraMod.id("textures/effect/aura_ground_ring.png");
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

        AuraData data = AuraAttachments.get(player);
        Optional<AuraTier> tierOpt = data.tier();
        if (tierOpt.isEmpty()) return;

        AuraTier tier = tierOpt.get();
        AuraColors resolved = data.resolvedColors(tier);
        boolean isDefaultPalette = (resolved.presetId() == AuraColors.PRESET_DEFAULT);

        boolean charging = data.charging();
        boolean swCharging = data.shockwaveCharging();
        boolean anyCharging = charging || swCharging;
        float chargeRatio = data.chargeRatio(tier);
        float swHoldRatio = swCharging ? data.shockwaveHoldRatio() : 0.0f;
        float activeRatio = Math.max(chargeRatio, swHoldRatio);

        float time = (player.tickCount + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false))
            * (0.08f + activeRatio * 0.09f + (anyCharging ? 0.04f : 0.0f));

        boolean isFirstPersonSelf = (player == mc.player && mc.options.getCameraType().isFirstPerson());
        if (isFirstPersonSelf) {
            if (player.getXRot() > 45.0f) {
                poseStack.pushPose();
                poseStack.translate(0.0f, 1.48f, 0.0f);
                renderGroundRing(poseStack, nodeCollector, tier, resolved, isDefaultPalette, time, 0.14f, activeRatio, swCharging);
                poseStack.popPose();
            }
            return;
        }

        Vec3 vel = player.getDeltaMovement();
        boolean isFastFlying = player.getAbilities().flying && (vel.x * vel.x + vel.z * vel.z > 0.04 || player.isSprinting());

        poseStack.pushPose();
        poseStack.translate(0.0f, 1.48f, 0.0f);

        renderGroundRing(poseStack, nodeCollector, tier, resolved, isDefaultPalette, time, 1.0f, activeRatio, swCharging);

        if (isFastFlying) {
            poseStack.pushPose();
            poseStack.translate(0.0f, -0.65f, 0.0f);
            poseStack.mulPose(Axis.XP.rotationDegrees(-24.0f));
            poseStack.translate(0.0f, 0.65f, 0.0f);
        }

        renderKiFlames(poseStack, nodeCollector, tier, resolved, isDefaultPalette, time, 1.0f, activeRatio, anyCharging);

        if (tier.lightningArcs > 0 || activeRatio >= 0.35f || swCharging) {
            renderLightningArcs(poseStack, nodeCollector, tier, resolved, player.tickCount, 1.0f, activeRatio, anyCharging);
        }

        if (isFastFlying) {
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private void renderGroundRing(
        PoseStack poseStack,
        SubmitNodeCollector nodeCollector,
        AuraTier tier,
        AuraColors resolved,
        boolean isDefaultPalette,
        float time,
        float alphaScale,
        float activeRatio,
        boolean swCharging
    ) {
        float pulse = 1.0f + (0.08f + activeRatio * 0.12f) * (float) Math.sin(time * 2.8f);
        float radius = (0.95f + tier.ordinal() * 0.25f + activeRatio * 0.85f) * pulse;
        int outerTint = isDefaultPalette
            ? AuraTier.lerpColor(tier.outerColor, tier.deepColor, activeRatio * 0.7f)
            : resolved.edgeColor();

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(time * (28.0f + tier.ordinal() * 14.0f + activeRatio * 35.0f)));
        nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GROUND_RING_TEX),
            (pose, vc) -> drawFlatDisc(vc, pose.pose(), radius, -0.02f, outerTint, (0.44f + activeRatio * 0.2f) * alphaScale));
        poseStack.popPose();

        if (tier.ordinal() >= AuraTier.GOLD.ordinal() || activeRatio > 0.35f || swCharging) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-time * (42.0f + tier.ordinal() * 12.0f)));
            nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GROUND_RING_TEX),
                (pose, vc) -> drawFlatDisc(vc, pose.pose(), radius * 0.68f, 0.02f, resolved.bodyColor(), (0.36f + activeRatio * 0.16f) * alphaScale));
            poseStack.popPose();
        }

        if (swCharging) {
            float coreRad = radius * (0.42f + 0.14f * (float) Math.sin(time * 8.0f));
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 65.0f));
            nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GROUND_RING_TEX),
                (pose, vc) -> drawFlatDisc(vc, pose.pose(), coreRad, -0.05f, resolved.coreColor(), (0.52f + activeRatio * 0.28f) * alphaScale));
            poseStack.popPose();
        }
    }

    private void renderKiFlames(
        PoseStack poseStack,
        SubmitNodeCollector nodeCollector,
        AuraTier tier,
        AuraColors resolved,
        boolean isDefaultPalette,
        float time,
        float alphaScale,
        float activeRatio,
        boolean anyCharging
    ) {
        float heightScale = 1.0f + activeRatio * 1.15f + (anyCharging ? 0.25f : 0.0f);
        float widthScale = 1.0f + activeRatio * 0.45f;
        float radScale = 1.0f + activeRatio * 0.55f;
        int outerEerieColor = isDefaultPalette
            ? AuraTier.lerpColor(tier.outerColor, tier.deepColor, activeRatio * 0.72f)
            : resolved.edgeColor();
        int flameLayers = isDefaultPalette ? tier.flameLayers : Math.max(3, tier.flameLayers);

        for (int layer = 0; layer < flameLayers; layer++) {
            float layerFrac = (float) layer / Math.max(1, flameLayers - 1);
            int color;
            if (layer == 0) {
                color = resolved.coreColor();
            } else if (layer == flameLayers - 1) {
                color = outerEerieColor;
            } else {
                color = resolved.bodyColor();
            }
            float ringRad = (0.42f + layerFrac * (0.36f + tier.ordinal() * 0.14f)) * radScale;
            float height = tier.flameHeight * (0.95f + 0.24f * layerFrac) * heightScale;
            float alpha = (0.86f - layerFrac * 0.22f) * alphaScale;
            int ribbons = 6 + layer * 2 + tier.ordinal() + (anyCharging ? 2 : 0) + (int) (activeRatio * 2);

            poseStack.pushPose();
            float spinDir = (layer % 2 == 0) ? 1.0f : -1.0f;
            poseStack.mulPose(Axis.YP.rotationDegrees(time * spinDir * (24.0f + layer * 14.0f + activeRatio * 26.0f)));

            for (int i = 0; i < ribbons; i++) {
                float angleDeg = (360.0f / ribbons) * i;
                float wave = 0.16f * (float) Math.sin(time * 5.8f + i * 1.37f + layer * 2.1f);
                float h = height * (0.84f + 0.28f * (float) Math.sin(time * 7.0f + i * 2.1f));
                float w = (0.36f + 0.11f * layerFrac + tier.ordinal() * 0.055f) * widthScale;

                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(angleDeg));
                poseStack.translate(0.0f, 0.0f, ringRad + wave * 0.3f);
                poseStack.mulPose(Axis.XP.rotationDegrees(-12.0f - wave * 30.0f));
                nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_TEX),
                    (pose, vc) -> drawFlameQuad(vc, pose.pose(), w, h, color, alpha));
                poseStack.popPose();
            }
            poseStack.popPose();
        }
    }

    private void renderLightningArcs(
        PoseStack poseStack,
        SubmitNodeCollector nodeCollector,
        AuraTier tier,
        AuraColors resolved,
        int tickCount,
        float alphaScale,
        float activeRatio,
        boolean anyCharging
    ) {
        int arcs = tier.lightningArcs + (int) (activeRatio * 5) + (anyCharging ? 2 : 0);
        if (arcs <= 0) return;

        nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_TEX), (pose, vc) -> {
            Random rng = new Random((tickCount / 2L) * 31337L + tier.ordinal() * 997L);
            Matrix4f mat = pose.pose();

            for (int a = 0; a < arcs; a++) {
                float baseAngle = rng.nextFloat() * (float) (Math.PI * 2.0);
                float r = 0.55f + rng.nextFloat() * (0.45f + tier.ordinal() * 0.18f + activeRatio * 0.65f);
                float px = (float) Math.cos(baseAngle) * r;
                float pz = (float) Math.sin(baseAngle) * r;
                float py = -0.1f - rng.nextFloat() * 0.45f;

                int segments = 5;
                for (int s = 0; s < segments; s++) {
                    float nx = px + (rng.nextFloat() - 0.5f) * (0.55f + activeRatio * 0.35f);
                    float ny = py - (0.34f + activeRatio * 0.25f) - rng.nextFloat() * 0.28f;
                    float nz = pz + (rng.nextFloat() - 0.5f) * (0.55f + activeRatio * 0.35f);
                    drawBoltSegment(vc, mat, px, py, pz, nx, ny, nz, 0.036f + activeRatio * 0.015f, resolved.sparkColor(), 0.90f * alphaScale);
                    drawBoltSegment(vc, mat, px, py, pz, nx, ny, nz, 0.016f, resolved.coreColor(), 0.95f * alphaScale);
                    px = nx; py = ny; pz = nz;
                }
            }
        });
    }

    private void drawFlameQuad(VertexConsumer vc, Matrix4f m, float halfW, float h, int rgb, float alpha) {
        float r = AuraTier.red(rgb), g = AuraTier.green(rgb), b = AuraTier.blue(rgb);
        vc.addVertex(m, -halfW, 0.0f, 0.0f).setColor(r, g, b, alpha).setUv(0.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, halfW, 0.0f, 0.0f).setColor(r, g, b, alpha).setUv(1.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, halfW, -h, 0.0f).setColor(r, g, b, alpha * 0.24f).setUv(1.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, -halfW, -h, 0.0f).setColor(r, g, b, alpha * 0.24f).setUv(0.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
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
