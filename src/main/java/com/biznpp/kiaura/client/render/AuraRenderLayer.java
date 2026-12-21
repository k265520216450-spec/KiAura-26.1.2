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
 * Refined low-glare body-hugging Ki Aura renderer.
 * Stays sleek and close to Steve's silhouette while idle, and flares dramatically
 * with blazing rings and Ki flames only when charging [F], bursting [G], or converging [I].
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
        boolean lsCharging = data.lightSphereCharging();
        boolean anyCharging = charging || swCharging || lsCharging;

        float chargeRatio = data.chargeRatio(tier);
        float swHoldRatio = swCharging ? data.shockwaveHoldRatio() : 0.0f;
        float lsRatio = lsCharging ? data.lightSphereRatio() : 0.0f;
        float activeRatio = Math.max(chargeRatio, Math.max(swHoldRatio, lsRatio));
        float flareFactor = anyCharging ? Math.max(0.55f, activeRatio) : Math.max(0.0f, (chargeRatio - 0.12f) / 0.88f);

        float time = (player.tickCount + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false))
            * (0.07f + activeRatio * 0.08f + (anyCharging ? 0.04f : 0.0f));

        boolean isFirstPersonSelf = (player == mc.player && mc.options.getCameraType().isFirstPerson());
        if (isFirstPersonSelf) {
            if (player.getXRot() > 45.0f) {
                poseStack.pushPose();
                poseStack.translate(0.0f, 1.48f, 0.0f);
                renderGroundRing(poseStack, nodeCollector, tier, resolved, isDefaultPalette, time, 0.12f, flareFactor, swCharging || lsCharging);
                poseStack.popPose();
            }
            return;
        }

        Vec3 vel = player.getDeltaMovement();
        boolean isFastFlying = player.getAbilities().flying && (vel.x * vel.x + vel.z * vel.z > 0.04 || player.isSprinting());

        poseStack.pushPose();
        poseStack.translate(0.0f, 1.48f, 0.0f);

        renderGroundRing(poseStack, nodeCollector, tier, resolved, isDefaultPalette, time, 1.0f, flareFactor, swCharging || lsCharging);

        if (isFastFlying) {
            poseStack.pushPose();
            poseStack.translate(0.0f, -0.65f, 0.0f);
            poseStack.mulPose(Axis.XP.rotationDegrees(-24.0f));
            poseStack.translate(0.0f, 0.65f, 0.0f);
        }

        // Sleek body-hugging low-glare contour sheath (always visible, never puffy)
        renderBodyHuggingSheath(poseStack, nodeCollector, tier, resolved, isDefaultPalette, time, flareFactor, lsCharging);

        // Surging outer flame ribbons appear primarily when charging [F]/[G]/[I] or high Ki buffer
        if (flareFactor > 0.05f) {
            renderKiFlames(poseStack, nodeCollector, tier, resolved, isDefaultPalette, time, flareFactor, anyCharging);
        } else {
            renderSubtleIdleWisps(poseStack, nodeCollector, tier, resolved, isDefaultPalette, time);
        }

        if (tier.lightningArcs > 0 || flareFactor >= 0.30f || swCharging || lsCharging) {
            renderLightningArcs(poseStack, nodeCollector, tier, resolved, player.tickCount, 1.0f, flareFactor, anyCharging);
        }

        if (isFastFlying) {
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private void renderBodyHuggingSheath(
        PoseStack poseStack,
        SubmitNodeCollector nodeCollector,
        AuraTier tier,
        AuraColors resolved,
        boolean isDefaultPalette,
        float time,
        float flareFactor,
        boolean lsCharging
    ) {
        float shimmer = 0.012f * (float) Math.sin(time * 5.2f);
        float padInner = 0.042f + shimmer;
        float padOuter = 0.088f + flareFactor * 0.032f + shimmer * 1.4f;

        int innerColor = resolved.bodyColor();
        int outerColor = isDefaultPalette
            ? AuraTier.lerpColor(tier.outerColor, tier.deepColor, 0.35f + flareFactor * 0.45f)
            : resolved.edgeColor();

        float alphaInner = 0.24f + flareFactor * 0.14f;
        float alphaOuter = 0.16f + flareFactor * 0.12f;

        nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_TEX), (pose, vc) -> {
            Matrix4f m = pose.pose();
            // Legs contour (y = -0.73 .. 0.01)
            drawAuraBox(vc, m, -0.25f - padInner, 0.25f + padInner, -0.74f, 0.01f, -0.125f - padInner, 0.125f + padInner, innerColor, alphaInner);
            drawAuraBox(vc, m, -0.25f - padOuter, 0.25f + padOuter, -0.75f, 0.02f, -0.125f - padOuter, 0.125f + padOuter, outerColor, alphaOuter);

            // Torso contour (y = -1.48 .. -0.73)
            drawAuraBox(vc, m, -0.25f - padInner, 0.25f + padInner, -1.48f, -0.72f, -0.125f - padInner, 0.125f + padInner, innerColor, alphaInner);
            drawAuraBox(vc, m, -0.25f - padOuter, 0.25f + padOuter, -1.50f, -0.70f, -0.125f - padOuter, 0.125f + padOuter, outerColor, alphaOuter);

            // Head contour (y = -1.98 .. -1.48)
            drawAuraBox(vc, m, -0.25f - padInner, 0.25f + padInner, -1.98f - padInner, -1.48f, -0.25f - padInner, 0.25f + padInner, innerColor, alphaInner * 0.90f);
            drawAuraBox(vc, m, -0.25f - padOuter, 0.25f + padOuter, -1.98f - padOuter, -1.46f, -0.25f - padOuter, 0.25f + padOuter, outerColor, alphaOuter * 0.85f);

            // Skip lowered arm sheaths while [I] raises the right arm skyward so Steve's pose stays crisp
            if (!lsCharging) {
                drawAuraBox(vc, m, -0.50f - padInner, -0.25f, -1.48f - padInner, -0.73f + padInner, -0.125f - padInner, 0.125f + padInner, innerColor, alphaInner * 0.88f);
                drawAuraBox(vc, m, 0.25f, 0.50f + padInner, -1.48f - padInner, -0.73f + padInner, -0.125f - padInner, 0.125f + padInner, innerColor, alphaInner * 0.88f);
            }
        });
    }

    private void renderSubtleIdleWisps(
        PoseStack poseStack,
        SubmitNodeCollector nodeCollector,
        AuraTier tier,
        AuraColors resolved,
        boolean isDefaultPalette,
        float time
    ) {
        int outerTint = isDefaultPalette
            ? AuraTier.lerpColor(tier.outerColor, tier.deepColor, 0.35f)
            : resolved.edgeColor();
        int ribbons = 5 + tier.ordinal();
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(time * 22.0f));
        for (int i = 0; i < ribbons; i++) {
            float angleDeg = (360.0f / ribbons) * i;
            float wave = 0.08f * (float) Math.sin(time * 5.0f + i * 1.6f);
            float h = 1.65f + tier.ordinal() * 0.14f + 0.18f * (float) Math.sin(time * 6.2f + i * 2.3f);
            float w = 0.21f + tier.ordinal() * 0.025f;
            int col = (i % 2 == 0) ? resolved.bodyColor() : outerTint;

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(angleDeg));
            poseStack.translate(0.0f, 0.0f, 0.36f + wave * 0.25f);
            poseStack.mulPose(Axis.XP.rotationDegrees(-6.0f - wave * 18.0f));
            nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_TEX),
                (pose, vc) -> drawFlameQuad(vc, pose.pose(), w, h, col, 0.28f));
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
        float flareFactor,
        boolean burstHold
    ) {
        float pulse = 1.0f + (0.05f + flareFactor * 0.10f) * (float) Math.sin(time * 2.8f);
        float radius = (0.62f + tier.ordinal() * 0.08f + flareFactor * (0.62f + tier.ordinal() * 0.16f)) * pulse;
        int outerTint = isDefaultPalette
            ? AuraTier.lerpColor(tier.outerColor, tier.deepColor, 0.38f + flareFactor * 0.45f)
            : resolved.edgeColor();

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(time * (24.0f + tier.ordinal() * 10.0f + flareFactor * 36.0f)));
        nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GROUND_RING_TEX),
            (pose, vc) -> drawFlatDisc(vc, pose.pose(), radius, -0.02f, outerTint, (0.34f + flareFactor * 0.24f) * alphaScale));
        poseStack.popPose();

        if (flareFactor > 0.18f || burstHold) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-time * (44.0f + tier.ordinal() * 14.0f)));
            nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GROUND_RING_TEX),
                (pose, vc) -> drawFlatDisc(vc, pose.pose(), radius * 1.28f, 0.02f, resolved.bodyColor(), (0.28f + flareFactor * 0.26f) * alphaScale));
            poseStack.popPose();
        }

        if (burstHold) {
            float coreRad = radius * (0.58f + 0.12f * (float) Math.sin(time * 8.0f));
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 68.0f));
            nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GROUND_RING_TEX),
                (pose, vc) -> drawFlatDisc(vc, pose.pose(), coreRad, -0.05f, resolved.coreColor(), (0.42f + flareFactor * 0.22f) * alphaScale));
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
        float flareFactor,
        boolean anyCharging
    ) {
        float heightScale = 0.78f + flareFactor * 0.95f + (anyCharging ? 0.22f : 0.0f);
        float widthScale = 0.85f + flareFactor * 0.38f;
        float radScale = 0.78f + flareFactor * 0.48f;
        int outerEerieColor = isDefaultPalette
            ? AuraTier.lerpColor(tier.outerColor, tier.deepColor, 0.35f + flareFactor * 0.45f)
            : resolved.edgeColor();
        int flameLayers = Math.max(3, Math.min(4, tier.flameLayers));

        for (int layer = 0; layer < flameLayers; layer++) {
            float layerFrac = (float) layer / Math.max(1, flameLayers - 1);
            int color = (layer == 0) ? resolved.coreColor()
                : (layer == flameLayers - 1 ? outerEerieColor : resolved.bodyColor());
            float ringRad = (0.36f + layerFrac * (0.28f + tier.ordinal() * 0.10f)) * radScale;
            float height = tier.flameHeight * (0.78f + 0.22f * layerFrac) * heightScale;
            float alpha = (0.48f - layerFrac * 0.12f) * (0.55f + flareFactor * 0.55f);
            int ribbons = 6 + layer * 2 + tier.ordinal() + (anyCharging ? 2 : 0);

            poseStack.pushPose();
            float spinDir = (layer % 2 == 0) ? 1.0f : -1.0f;
            poseStack.mulPose(Axis.YP.rotationDegrees(time * spinDir * (26.0f + layer * 14.0f + flareFactor * 24.0f)));

            for (int i = 0; i < ribbons; i++) {
                float angleDeg = (360.0f / ribbons) * i;
                float wave = 0.15f * (float) Math.sin(time * 6.0f + i * 1.37f + layer * 2.1f);
                float h = height * (0.84f + 0.26f * (float) Math.sin(time * 7.2f + i * 2.1f));
                float w = (0.28f + 0.09f * layerFrac + tier.ordinal() * 0.04f) * widthScale;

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

    private void renderLightningArcs(
        PoseStack poseStack,
        SubmitNodeCollector nodeCollector,
        AuraTier tier,
        AuraColors resolved,
        int tickCount,
        float alphaScale,
        float flareFactor,
        boolean anyCharging
    ) {
        int arcs = anyCharging
            ? (tier.lightningArcs + 2 + (int) (flareFactor * 4))
            : Math.min(2, tier.lightningArcs);
        if (arcs <= 0) return;

        float arcAlpha = anyCharging ? (0.72f * alphaScale) : (0.42f * alphaScale);
        nodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_TEX), (pose, vc) -> {
            Random rng = new Random((tickCount / 2L) * 31337L + tier.ordinal() * 997L);
            Matrix4f mat = pose.pose();

            for (int a = 0; a < arcs; a++) {
                float baseAngle = rng.nextFloat() * (float) (Math.PI * 2.0);
                float r = anyCharging
                    ? (0.48f + rng.nextFloat() * (0.42f + tier.ordinal() * 0.14f + flareFactor * 0.55f))
                    : (0.38f + rng.nextFloat() * 0.18f);
                float px = (float) Math.cos(baseAngle) * r;
                float pz = (float) Math.sin(baseAngle) * r;
                float py = -0.1f - rng.nextFloat() * 0.45f;

                int segments = 5;
                for (int s = 0; s < segments; s++) {
                    float nx = px + (rng.nextFloat() - 0.5f) * (anyCharging ? 0.52f : 0.28f);
                    float ny = py - (0.30f + flareFactor * 0.20f) - rng.nextFloat() * 0.24f;
                    float nz = pz + (rng.nextFloat() - 0.5f) * (anyCharging ? 0.52f : 0.28f);
                    drawBoltSegment(vc, mat, px, py, pz, nx, ny, nz, 0.028f + flareFactor * 0.012f, resolved.sparkColor(), arcAlpha);
                    drawBoltSegment(vc, mat, px, py, pz, nx, ny, nz, 0.012f, resolved.coreColor(), arcAlpha * 0.90f);
                    px = nx; py = ny; pz = nz;
                }
            }
        });
    }

    private void drawAuraBox(
        VertexConsumer vc, Matrix4f m,
        float x0, float x1, float yTop, float yBot, float z0, float z1,
        int rgb, float a
    ) {
        float r = AuraTier.red(rgb), g = AuraTier.green(rgb), b = AuraTier.blue(rgb);
        // Front (+Z)
        vc.addVertex(m, x0, yTop, z1).setColor(r, g, b, a).setUv(0.45f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, x1, yTop, z1).setColor(r, g, b, a).setUv(0.55f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, x1, yBot, z1).setColor(r, g, b, a * 0.72f).setUv(0.55f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, x0, yBot, z1).setColor(r, g, b, a * 0.72f).setUv(0.45f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        // Back (-Z)
        vc.addVertex(m, x1, yTop, z0).setColor(r, g, b, a).setUv(0.45f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, -1);
        vc.addVertex(m, x0, yTop, z0).setColor(r, g, b, a).setUv(0.55f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, -1);
        vc.addVertex(m, x0, yBot, z0).setColor(r, g, b, a * 0.72f).setUv(0.55f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, -1);
        vc.addVertex(m, x1, yBot, z0).setColor(r, g, b, a * 0.72f).setUv(0.45f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, -1);
        // Right (+X)
        vc.addVertex(m, x1, yTop, z1).setColor(r, g, b, a).setUv(0.45f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(1, 0, 0);
        vc.addVertex(m, x1, yTop, z0).setColor(r, g, b, a).setUv(0.55f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(1, 0, 0);
        vc.addVertex(m, x1, yBot, z0).setColor(r, g, b, a * 0.72f).setUv(0.55f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(1, 0, 0);
        vc.addVertex(m, x1, yBot, z1).setColor(r, g, b, a * 0.72f).setUv(0.45f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(1, 0, 0);
        // Left (-X)
        vc.addVertex(m, x0, yTop, z0).setColor(r, g, b, a).setUv(0.45f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(-1, 0, 0);
        vc.addVertex(m, x0, yTop, z1).setColor(r, g, b, a).setUv(0.55f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(-1, 0, 0);
        vc.addVertex(m, x0, yBot, z1).setColor(r, g, b, a * 0.72f).setUv(0.55f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(-1, 0, 0);
        vc.addVertex(m, x0, yBot, z0).setColor(r, g, b, a * 0.72f).setUv(0.45f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(-1, 0, 0);
        // Top (-Y in model space)
        vc.addVertex(m, x0, yTop, z0).setColor(r, g, b, a).setUv(0.45f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, -1, 0);
        vc.addVertex(m, x1, yTop, z0).setColor(r, g, b, a).setUv(0.55f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, -1, 0);
        vc.addVertex(m, x1, yTop, z1).setColor(r, g, b, a).setUv(0.55f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, -1, 0);
        vc.addVertex(m, x0, yTop, z1).setColor(r, g, b, a).setUv(0.45f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, -1, 0);
    }

    private void drawFlameQuad(VertexConsumer vc, Matrix4f m, float halfW, float h, int rgb, float alpha) {
        float r = AuraTier.red(rgb), g = AuraTier.green(rgb), b = AuraTier.blue(rgb);
        vc.addVertex(m, -halfW, 0.0f, 0.0f).setColor(r, g, b, alpha).setUv(0.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, halfW, 0.0f, 0.0f).setColor(r, g, b, alpha).setUv(1.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, halfW, -h, 0.0f).setColor(r, g, b, alpha * 0.18f).setUv(1.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
        vc.addVertex(m, -halfW, -h, 0.0f).setColor(r, g, b, alpha * 0.18f).setUv(0.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(0, 0, 1);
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
