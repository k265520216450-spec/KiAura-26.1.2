package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraColors;
import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.AuraTier;
import com.biznpp.kiaura.KiAuraMod;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Random;

public final class AuraRenderLayer {
    public static final Identifier FLAME_STRIP =
            Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "textures/effect/aura_flame_strip.png");
    public static final Identifier GROUND_RING =
            Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "textures/effect/aura_ground_ring.png");
    public static final Identifier SHOCKWAVE_RING =
            Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "textures/effect/aura_shockwave.png");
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
            AuraColors colors = AuraColors.forTier(tier.ordinal());

            boolean isCharging = data.chargingKi || data.chargingShockwave || data.chargingLightSphere;
            boolean isLocalFirstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();
            if (isLocalFirstPerson && !isCharging) {
                continue;
            }

            double wx = player.xo + (player.getX() - player.xo) * partialTick;
            double wy = player.yo + (player.getY() - player.yo) * partialTick;
            double wz = player.zo + (player.getZ() - player.zo) * partialTick;

            float time = player.tickCount + partialTick;
            float chargeBoost = Math.max(data.kiCharge, Math.max(data.shockwaveCharge, data.lightSphereCharge));

            poseStack.pushPose();
            poseStack.translate(wx - cam.x, wy - cam.y, wz - cam.z);

            if (!isCharging) {
                // === TRẠNG THÁI CHƯA GỒNG (IDLE): gọn, bó sát người, KHÔNG lan tỏa ===
                float idleRing = 0.85f + tier.ordinal() * 0.05f;
                renderFlatRing(poseStack, collector, GROUND_RING, time * 0.8f, 0.05f, idleRing, colors.rimRgb, 115);

                if (tier.hasInherited(AuraTier.IRON) && data.barrierEnabled) {
                    renderFlatRing(poseStack, collector, SHOCKWAVE_RING, -time * 0.5f, 0.07f,
                            (float) tier.barrierRadius, colors.bodyRgb, 48);
                }

                if (!isLocalFirstPerson) {
                    // 2 lớp Aura lửa ôm khít thân
                    renderFlameShell(poseStack, collector, -time * 1.4f, 0.44f, 1.92f, colors.coreRgb, 110);
                    renderFlameShell(poseStack, collector, time * 1.1f, 0.54f, 2.04f, colors.bodyRgb, 140);

                    // Bậc Đồng trở lên có tia điện nhỏ sát thân
                    if (tier.lightningArcs > 0) {
                        int idleArcs = Math.min(2, tier.lightningArcs);
                        renderLightningArcs(poseStack, collector, player.tickCount, tier.ordinal(),
                                idleArcs, 0.48f, 1.85f, 0.026f, colors.lightningRgb, colors.coreRgb, 180, false);
                    }
                }
            } else {
                // === TRẠNG THÁI ĐANG GỒNG [F] / [G] / [I]: bung mạnh + sấm sét chớp nháy ===
                float intensity = Math.min(1.0f, 0.72f + 0.28f * chargeBoost);
                float flareRing = 1.65f + tier.ordinal() * 0.22f + chargeBoost * 1.35f;
                renderFlatRing(poseStack, collector, GROUND_RING, time * 3.2f, 0.06f, flareRing, colors.rimRgb, (int) (215 * intensity));
                renderFlatRing(poseStack, collector, SHOCKWAVE_RING, -time * 4.5f, 0.14f, flareRing * 1.25f, colors.bodyRgb, (int) (175 * intensity));

                if (tier.hasInherited(AuraTier.IRON) && data.barrierEnabled) {
                    renderFlatRing(poseStack, collector, SHOCKWAVE_RING, -time * 0.8f, 0.09f,
                            (float) tier.barrierRadius, colors.rimRgb, 85);
                }

                if (!isLocalFirstPerson) {
                    int layers = Math.max(2, tier.flameLayers);
                    float baseH = Math.max(2.2f, tier.flameHeight) + 0.65f * chargeBoost;
                    renderFlameShell(poseStack, collector, -time * 2.8f, 0.52f, baseH * 0.92f, colors.coreRgb, (int) (165 * intensity));
                    for (int i = 0; i < layers; i++) {
                        float layerR = 0.66f + i * 0.22f + chargeBoost * 0.28f;
                        float layerH = baseH * (1.0f + i * 0.12f);
                        float speed = (i % 2 == 0 ? 2.4f : -2.9f) * (1.0f + i * 0.22f);
                        int rgb = (i == layers - 1) ? colors.rimRgb : colors.bodyRgb;
                        int alpha = (int) (Math.max(85, 175 - i * 20) * intensity);
                        renderFlameShell(poseStack, collector, time * speed, layerR, layerH, rgb, alpha);
                    }

                    // Sấm sét Ki 3D dày, sáng rõ chớp nháy liên tục theo màu bậc
                    int flareArcs = 4 + tier.lightningArcs + (int) (chargeBoost * 4);
                    renderLightningArcs(poseStack, collector, player.tickCount, tier.ordinal(),
                            flareArcs, 0.78f + tier.ordinal() * 0.10f + chargeBoost * 0.45f,
                            baseH * 1.05f, 0.044f + chargeBoost * 0.018f,
                            colors.lightningRgb, colors.coreRgb, 235, true);
                }
            }

            // === [I] Quả cầu Mặt Trời mini trên tay phải giơ cao + tia ngắm ===
            if (data.chargingLightSphere) {
                float holdTicksSmooth = data.lightSphereHoldTicks + partialTick;
                float orbRadius = tier.computeLightSphereOrbRadius(holdTicksSmooth);
                float pulse = 1.0f + 0.03f * (float) Math.sin(time * 0.35f);
                float drawR = orbRadius * pulse;

                double yawRad = Math.toRadians(player.getYRot());
                double rightX = -Math.cos(yawRad);
                double rightZ = -Math.sin(yawRad);

                float handWeight = Math.max(0.0f, 1.0f - orbRadius / 2.5f);
                double handX = rightX * 0.42;
                double handY = 2.38;
                double handZ = rightZ * 0.42;

                float palmGap = 0.65f + drawR * 0.08f;
                double sx = rightX * 0.35 * handWeight;
                double sy = 2.50 + palmGap + drawR;
                double sz = rightZ * 0.35 * handWeight;

                // Cột năng lượng nối tay phải -> đáy quả cầu
                float beamLen = (float) Math.max(0.2, (sy - drawR * 0.84) - handY);
                float beamW = 0.10f + Math.min(0.42f, drawR * 0.04f);
                poseStack.pushPose();
                poseStack.translate(handX, handY, handZ);
                collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_STRIP), (pose, vc) -> {
                    Matrix4f m = pose.pose();
                    drawSolidPillar(vc, m, beamW, beamLen, colors.bodyRgb, 155);
                    drawSolidPillar(vc, m, beamW * 0.46f, beamLen, colors.coreRgb, 210);
                });
                poseStack.popPose();

                // Quả cầu Mặt Trời 3 lớp vỏ đặc mượt (KHÔNG lỗ rỗng!)
                poseStack.pushPose();
                poseStack.translate(sx, sy, sz);

                collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_STRIP), (pose, vc) -> {
                    Matrix4f m = pose.pose();
                    drawSolidSphereShell(vc, m, drawR * 0.42f, colors.coreRgb, 240, 14, 20);
                    drawSolidSphereShell(vc, m, drawR * 0.72f, colors.bodyRgb, 145, 16, 22);
                    drawSolidSphereShell(vc, m, drawR, colors.rimRgb, 82, 16, 22);
                });

                // 3 vòng quỹ đạo 2 mặt nghiêng chéo xoay liên tục
                float spin = time * 4.2f;
                renderOrbitalRing(poseStack, collector, 28.0f, 0.0f, spin, drawR * 1.18f, colors.lightningRgb, 185);
                renderOrbitalRing(poseStack, collector, 0.0f, -34.0f, -spin * 0.82f, drawR * 1.30f, colors.bodyRgb, 145);
                renderOrbitalRing(poseStack, collector, -62.0f, 22.0f, spin * 1.15f, drawR * 1.08f, colors.coreRgb, 165);

                // Sét điện quang quấn quanh quả cầu
                renderSphereLightning(poseStack, collector, player.tickCount, drawR * 1.02f, colors.lightningRgb, colors.coreRgb);

                poseStack.popPose();

                // Tia ngắm mờ cho biết chính xác hướng quả cầu sẽ bay khi thả [I]
                if (player == mc.player) {
                    Vec3 look = player.getLookAngle().normalize();
                    Vec3 worldStart = new Vec3(wx + sx, wy + sy, wz + sz);
                    Vec3 worldEnd = worldStart.add(look.scale(40.0));
                    BlockHitResult hit = mc.level.clip(new ClipContext(
                            worldStart, worldEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                    Vec3 hitPos = hit.getType() != HitResult.Type.MISS ? hit.getLocation() : worldEnd;
                    Vec3 localEnd = new Vec3(hitPos.x - wx, hitPos.y - wy, hitPos.z - wz);

                    collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FLAME_STRIP), (pose, vc) -> {
                        Matrix4f m = pose.pose();
                        drawBoltSegmentCrossed(vc, m,
                                (float) sx, (float) sy, (float) sz,
                                (float) localEnd.x, (float) localEnd.y, (float) localEnd.z,
                                0.08f, colors.bodyRgb, 85);
                        drawBoltSegmentCrossed(vc, m,
                                (float) sx, (float) sy, (float) sz,
                                (float) localEnd.x, (float) localEnd.y, (float) localEnd.z,
                                0.03f, colors.coreRgb, 140);
                    });
                }
            }

            poseStack.popPose();
        }
    }

    private static void renderFlatRing(PoseStack ps, SubmitNodeCollector collector, Identifier tex,
                                       float rotAngle, float yOffset, float radius, int rgb, int alpha) {
        var type = RenderTypes.entityTranslucentEmissive(tex);
        int r = AuraColors.red(rgb), g = AuraColors.green(rgb), b = AuraColors.blue(rgb);
        ps.pushPose();
        ps.translate(0.0, yOffset, 0.0);
        ps.mulPose(Axis.YP.rotationDegrees(rotAngle * 4.0f));
        collector.submitCustomGeometry(ps, type, (pose, vc) ->
                drawDoubleQuad(pose.pose(), vc, radius, 0.0f, r, g, b, alpha));
        ps.popPose();
    }

    private static void renderOrbitalRing(PoseStack ps, SubmitNodeCollector collector,
                                          float tiltX, float tiltZ, float spinY,
                                          float radius, int rgb, int alpha) {
        var type = RenderTypes.entityTranslucentEmissive(SHOCKWAVE_RING);
        int r = AuraColors.red(rgb), g = AuraColors.green(rgb), b = AuraColors.blue(rgb);
        ps.pushPose();
        if (tiltX != 0.0f) ps.mulPose(Axis.XP.rotationDegrees(tiltX));
        if (tiltZ != 0.0f) ps.mulPose(Axis.ZP.rotationDegrees(tiltZ));
        ps.mulPose(Axis.YP.rotationDegrees(spinY));
        collector.submitCustomGeometry(ps, type, (pose, vc) ->
                drawDoubleQuad(pose.pose(), vc, radius, 0.0f, r, g, b, alpha));
        ps.popPose();
    }

    private static void renderFlameShell(PoseStack ps, SubmitNodeCollector collector,
                                         float time, float radius, float height, int rgb, int alpha) {
        var type = RenderTypes.entityTranslucentEmissive(FLAME_STRIP);
        int r = AuraColors.red(rgb), g = AuraColors.green(rgb), b = AuraColors.blue(rgb);
        int segments = 12;
        float uScroll = (time * 0.05f) % 1.0f;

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

                // Mặt ngoài
                vc.addVertex(mat, x0, 0.0f,   z0).setColor(r, g, b, alpha).setUv(u0, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x0, 0, z0);
                vc.addVertex(mat, x1, 0.0f,   z1).setColor(r, g, b, alpha).setUv(u1, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x1, 0, z1);
                vc.addVertex(mat, x1, height, z1).setColor(r, g, b, 0).setUv(u1, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x1, 0, z1);
                vc.addVertex(mat, x0, height, z0).setColor(r, g, b, 0).setUv(u0, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x0, 0, z0);
                // Mặt trong (để quay góc nào cũng thấy)
                vc.addVertex(mat, x1, 0.0f,   z1).setColor(r, g, b, alpha).setUv(u1, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(-x1, 0, -z1);
                vc.addVertex(mat, x0, 0.0f,   z0).setColor(r, g, b, alpha).setUv(u0, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(-x0, 0, -z0);
                vc.addVertex(mat, x0, height, z0).setColor(r, g, b, 0).setUv(u0, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(-x0, 0, -z0);
                vc.addVertex(mat, x1, height, z1).setColor(r, g, b, 0).setUv(u1, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(-x1, 0, -z1);
            }
        });
    }

    private static void renderLightningArcs(PoseStack ps, SubmitNodeCollector collector,
                                            int tickCount, int tierOrd, int arcCount,
                                            float radius, float height, float width,
                                            int sparkRgb, int coreRgb, int alpha, boolean flared) {
        var type = RenderTypes.entityTranslucentEmissive(FLAME_STRIP);
        Random rng = new Random((tickCount / 2L) * 31337L + tierOrd * 997L);

        collector.submitCustomGeometry(ps, type, (pose, vc) -> {
            Matrix4f mat = pose.pose();
            for (int a = 0; a < arcCount; a++) {
                float baseAng = rng.nextFloat() * (float) (Math.PI * 2.0);
                float r = flared ? (0.48f + rng.nextFloat() * radius) : (0.40f + rng.nextFloat() * 0.22f);
                float px = (float) Math.cos(baseAng) * r;
                float pz = (float) Math.sin(baseAng) * r;
                float py = 0.08f + rng.nextFloat() * 0.35f;

                int segs = flared ? 6 : 4;
                float stepY = (height - py) / segs;
                for (int s = 0; s < segs; s++) {
                    float jitter = flared ? 0.52f : 0.24f;
                    float nx = px + (rng.nextFloat() - 0.5f) * jitter;
                    float ny = py + stepY + (rng.nextFloat() - 0.5f) * 0.14f;
                    float nz = pz + (rng.nextFloat() - 0.5f) * jitter;
                    drawBoltSegmentCrossed(vc, mat, px, py, pz, nx, ny, nz, width, sparkRgb, alpha);
                    drawBoltSegmentCrossed(vc, mat, px, py, pz, nx, ny, nz, width * 0.45f, coreRgb, Math.min(255, alpha + 20));
                    px = nx; py = ny; pz = nz;
                }
            }
        });
    }

    private static void renderSphereLightning(PoseStack ps, SubmitNodeCollector collector,
                                              int tickCount, float radius, int sparkRgb, int coreRgb) {
        var type = RenderTypes.entityTranslucentEmissive(FLAME_STRIP);
        Random rng = new Random((tickCount / 2L) * 7919L + 42L);
        int arcs = 5;
        float w = Math.max(0.045f, radius * 0.025f);

        collector.submitCustomGeometry(ps, type, (pose, vc) -> {
            Matrix4f mat = pose.pose();
            for (int a = 0; a < arcs; a++) {
                float theta = (rng.nextFloat() - 0.5f) * (float) Math.PI;
                float phi = rng.nextFloat() * (float) (Math.PI * 2.0);
                float px = (float) (Math.cos(theta) * Math.cos(phi)) * radius;
                float py = (float) Math.sin(theta) * radius;
                float pz = (float) (Math.cos(theta) * Math.sin(phi)) * radius;
                for (int s = 0; s < 4; s++) {
                    float nx = px + (rng.nextFloat() - 0.5f) * radius * 0.55f;
                    float ny = py + (rng.nextFloat() - 0.5f) * radius * 0.55f;
                    float nz = pz + (rng.nextFloat() - 0.5f) * radius * 0.55f;
                    drawBoltSegmentCrossed(vc, mat, px, py, pz, nx, ny, nz, w, sparkRgb, 230);
                    drawBoltSegmentCrossed(vc, mat, px, py, pz, nx, ny, nz, w * 0.45f, coreRgb, 255);
                    px = nx; py = ny; pz = nz;
                }
            }
        });
    }

    public static void drawDoubleQuad(Matrix4f mat, VertexConsumer vc, float rSize, float y,
                                      int r, int g, int b, int a) {
        vc.addVertex(mat, -rSize, y, -rSize).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        vc.addVertex(mat, -rSize, y,  rSize).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        vc.addVertex(mat,  rSize, y,  rSize).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        vc.addVertex(mat,  rSize, y, -rSize).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        // Mặt dưới để không bị biến mất khi nhìn từ dưới lên
        vc.addVertex(mat, -rSize, y, -rSize).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, -1, 0);
        vc.addVertex(mat,  rSize, y, -rSize).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, -1, 0);
        vc.addVertex(mat,  rSize, y,  rSize).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, -1, 0);
        vc.addVertex(mat, -rSize, y,  rSize).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, -1, 0);
    }

    public static void drawSolidPillar(VertexConsumer vc, Matrix4f m, float radius, float height, int rgb, int alpha) {
        int r = AuraColors.red(rgb), g = AuraColors.green(rgb), b = AuraColors.blue(rgb);
        int segs = 10;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / segs);
            float a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
            float x0 = (float) Math.cos(a0) * radius;
            float z0 = (float) Math.sin(a0) * radius;
            float x1 = (float) Math.cos(a1) * radius;
            float z1 = (float) Math.sin(a1) * radius;

            vc.addVertex(m, x0, 0.0f,   z0).setColor(r, g, b, alpha).setUv(0.45f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x0, 0, z0);
            vc.addVertex(m, x1, 0.0f,   z1).setColor(r, g, b, alpha).setUv(0.55f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x1, 0, z1);
            vc.addVertex(m, x1, height, z1).setColor(r, g, b, 0).setUv(0.55f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x1, 0, z1);
            vc.addVertex(m, x0, height, z0).setColor(r, g, b, 0).setUv(0.45f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(x0, 0, z0);
        }
    }

    public static void drawSolidSphereShell(VertexConsumer vc, Matrix4f m, float radius, int rgb, int alpha,
                                            int latSegs, int lonSegs) {
        int r = AuraColors.red(rgb), g = AuraColors.green(rgb), b = AuraColors.blue(rgb);
        for (int lat = 0; lat < latSegs; lat++) {
            double phi0 = Math.PI * ((double) lat / latSegs - 0.5);
            double phi1 = Math.PI * ((double) (lat + 1) / latSegs - 0.5);
            float cosP0 = (float) Math.cos(phi0), sinP0 = (float) Math.sin(phi0);
            float cosP1 = (float) Math.cos(phi1), sinP1 = (float) Math.sin(phi1);

            for (int lon = 0; lon < lonSegs; lon++) {
                double th0 = 2.0 * Math.PI * lon / lonSegs;
                double th1 = 2.0 * Math.PI * (lon + 1) / lonSegs;
                float cosT0 = (float) Math.cos(th0), sinT0 = (float) Math.sin(th0);
                float cosT1 = (float) Math.cos(th1), sinT1 = (float) Math.sin(th1);

                float x00 = cosP0 * cosT0 * radius, y00 = sinP0 * radius, z00 = cosP0 * sinT0 * radius;
                float x10 = cosP1 * cosT0 * radius, y10 = sinP1 * radius, z10 = cosP1 * sinT0 * radius;
                float x11 = cosP1 * cosT1 * radius, y11 = sinP1 * radius, z11 = cosP1 * sinT1 * radius;
                float x01 = cosP0 * cosT1 * radius, y01 = sinP0 * radius, z01 = cosP0 * sinT1 * radius;

                // Lấy mẫu vùng trắng đặc (0.45..0.55, 0.50..0.60) của aura_flame_strip.png -> cầu mịn, KHÔNG thủng!
                vc.addVertex(m, x00, y00, z00).setColor(r, g, b, alpha).setUv(0.45f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(cosP0 * cosT0, sinP0, cosP0 * sinT0);
                vc.addVertex(m, x10, y10, z10).setColor(r, g, b, alpha).setUv(0.45f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(cosP1 * cosT0, sinP1, cosP1 * sinT0);
                vc.addVertex(m, x11, y11, z11).setColor(r, g, b, alpha).setUv(0.55f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(cosP1 * cosT1, sinP1, cosP1 * sinT1);
                vc.addVertex(m, x01, y01, z01).setColor(r, g, b, alpha).setUv(0.55f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(cosP0 * cosT1, sinP0, cosP0 * sinT1);
            }
        }
    }

    public static void drawBoltSegmentCrossed(VertexConsumer vc, Matrix4f m,
                                              float x1, float y1, float z1,
                                              float x2, float y2, float z2,
                                              float w, int rgb, int alpha) {
        float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4f) return;
        dx /= len; dy /= len; dz /= len;

        // 2 trục vuông góc để sét 3D dày, nhìn rõ từ mọi hướng
        float refX = Math.abs(dy) < 0.9f ? 0.0f : 1.0f;
        float refY = Math.abs(dy) < 0.9f ? 1.0f : 0.0f;
        float ux = dy * 0.0f - dz * refY;
        float uy = dz * refX - dx * 0.0f;
        float uz = dx * refY - dy * refX;
        float uLen = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
        if (uLen < 1e-4f) return;
        ux = (ux / uLen) * w; uy = (uy / uLen) * w; uz = (uz / uLen) * w;

        float vx = (dy * uz - dz * uy);
        float vy = (dz * ux - dx * uz);
        float vz = (dx * uy - dy * ux);

        int r = AuraColors.red(rgb), g = AuraColors.green(rgb), b = AuraColors.blue(rgb);
        emitQuadBothSides(vc, m, x1, y1, z1, x2, y2, z2, ux, uy, uz, r, g, b, alpha);
        emitQuadBothSides(vc, m, x1, y1, z1, x2, y2, z2, vx, vy, vz, r, g, b, alpha);
    }

    private static void emitQuadBothSides(VertexConsumer vc, Matrix4f m,
                                          float x1, float y1, float z1,
                                          float x2, float y2, float z2,
                                          float ox, float oy, float oz,
                                          int r, int g, int b, int a) {
        vc.addVertex(m, x1 - ox, y1 - oy, z1 - oz).setColor(r, g, b, a).setUv(0.45f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        vc.addVertex(m, x1 + ox, y1 + oy, z1 + oz).setColor(r, g, b, a).setUv(0.55f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        vc.addVertex(m, x2 + ox, y2 + oy, z2 + oz).setColor(r, g, b, a).setUv(0.55f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        vc.addVertex(m, x2 - ox, y2 - oy, z2 - oz).setColor(r, g, b, a).setUv(0.45f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);

        vc.addVertex(m, x1 + ox, y1 + oy, z1 + oz).setColor(r, g, b, a).setUv(0.55f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, -1, 0);
        vc.addVertex(m, x1 - ox, y1 - oy, z1 - oz).setColor(r, g, b, a).setUv(0.45f, 0.50f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, -1, 0);
        vc.addVertex(m, x2 - ox, y2 - oy, z2 - oz).setColor(r, g, b, a).setUv(0.45f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, -1, 0);
        vc.addVertex(m, x2 + ox, y2 + oy, z2 + oz).setColor(r, g, b, a).setUv(0.55f, 0.60f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, -1, 0);
    }
}
