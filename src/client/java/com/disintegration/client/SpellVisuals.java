package com.disintegration.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static com.disintegration.DisintegrationMod.MOD_ID;

public final class SpellVisuals {
    private static final long TICK_NANOS = 50_000_000L;
    private static final float LIFETIME_TICKS = 96.0F;
    private static final int IMPACT_TICK = 56;
    private static final double PILLAR_HEIGHT = 48.0;
    private static final int RING_SEGMENTS = 48;
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    private static final Vec3 EAST = new Vec3(1.0, 0.0, 0.0);
    private static final Vec3 SOUTH = new Vec3(0.0, 0.0, 1.0);
    private static final Identifier SIGIL_TEXTURE = Identifier.fromNamespaceAndPath(MOD_ID, "textures/effect/magic_sigil.png");
    private static final Identifier BEAM_TEXTURE = Identifier.fromNamespaceAndPath(MOD_ID, "textures/effect/beam_flow.png");
    private static final Identifier SHARD_TEXTURE = Identifier.fromNamespaceAndPath(MOD_ID, "textures/effect/disintegration_shard.png");
    private static final RenderType SIGIL_RENDER_TYPE = RenderTypes.entityTranslucent(SIGIL_TEXTURE);
    private static final RenderType BEAM_RENDER_TYPE = RenderTypes.entityTranslucent(BEAM_TEXTURE);
    private static final RenderType SHARD_RENDER_TYPE = RenderTypes.entityTranslucent(SHARD_TEXTURE);
    private static final List<ActiveEffect> EFFECTS = new ArrayList<>();
    private static final Map<EntityRenderState, Integer> STATE_ENTITY_IDS = new WeakHashMap<>();

    private SpellVisuals() {
    }

    public static void begin(int castId, double impactX, double impactY, double impactZ, ClientLevel level) {
        if (level == null) {
            return;
        }
        EFFECTS.add(new ActiveEffect(
                level,
                castId,
                new Vec3(impactX, impactY, impactZ),
                System.nanoTime()
        ));
    }

    public static void impact(int castId, List<Integer> entityIds, ClientLevel level) {
        if (level == null) {
            return;
        }

        long now = System.nanoTime();
        for (ActiveEffect effect : EFFECTS) {
            if (effect.level != level || effect.castId != castId || effect.impacted) {
                continue;
            }
            effect.impacted = true;
            effect.impactNanos = now;
            for (int entityId : entityIds) {
                Entity entity = level.getEntity(entityId);
                if (entity instanceof LivingEntity living) {
                    effect.targets.add(new TargetVisual(living));
                } else {
                    effect.targets.add(new TargetVisual(entityId, effect.impactPosition, 0.42, 1.0, false));
                }
            }
            return;
        }
    }

    public static void rememberLivingState(EntityRenderState state, int entityId) {
        STATE_ENTITY_IDS.put(state, entityId);
    }

    public static float dissolveProgressForState(EntityRenderState state) {
        Integer entityId = STATE_ENTITY_IDS.get(state);
        ClientLevel currentLevel = Minecraft.getInstance().level;
        if (entityId == null || currentLevel == null) {
            return 0.0F;
        }

        long now = System.nanoTime();
        float progress = 0.0F;
        for (ActiveEffect effect : EFFECTS) {
            if (effect.level != currentLevel || !effect.impacted) {
                continue;
            }
            float age = effect.impactAgeTicks(now, 0.0F);
            for (TargetVisual target : effect.targets) {
                if (target.entityId != entityId) {
                    continue;
                }
                float dissolve = smoothstep(age / 32.0F);
                if (target.resilient) {
                    dissolve *= 0.62F;
                }
                float shimmer = (float) Math.sin(age * 1.7F + entityId * 0.73F)
                        * 0.035F * (1.0F - dissolve);
                progress = Math.max(progress, Math.max(0.0F, Math.min(1.0F, dissolve + shimmer)));
            }
        }
        return progress;
    }

    public static void collectSubmits(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        ClientLevel level = client.level;
        if (level == null) {
            EFFECTS.clear();
            return;
        }

        long now = System.nanoTime();
        Vec3 cameraPosition = client.gameRenderer.mainCamera().position();
        Iterator<ActiveEffect> iterator = EFFECTS.iterator();
        while (iterator.hasNext()) {
            ActiveEffect effect = iterator.next();
            float age = effect.ageTicks(now);
            if (effect.level != level || age >= LIFETIME_TICKS) {
                iterator.remove();
                continue;
            }

            updateTargets(level, effect.targets);
            float impactAge = effect.impactAgeTicks(now, age);
            Vec3 center = effect.impactPosition;
            List<TargetVisual> targets = effect.targets;
            float visualAge = age;
            float visualImpactAge = impactAge;

            PoseStack poseStack = context.poseStack();
            poseStack.pushPose();
            poseStack.translate(-cameraPosition.x, -cameraPosition.y, -cameraPosition.z);
            SubmitNodeCollector collector = context.submitNodeCollector();
            collector.submitCustomGeometry(poseStack, SIGIL_RENDER_TYPE,
                    (pose, buffer) -> drawSigils(pose, buffer, center, visualAge, visualImpactAge));
            collector.submitCustomGeometry(poseStack, BEAM_RENDER_TYPE,
                    (pose, buffer) -> drawPillar(pose, buffer, center, visualAge, visualImpactAge));
            collector.submitCustomGeometry(poseStack, SHARD_RENDER_TYPE,
                    (pose, buffer) -> drawDissolution(pose, buffer, targets, visualImpactAge));
            poseStack.popPose();
        }
    }

    private static void updateTargets(ClientLevel level, List<TargetVisual> targets) {
        for (TargetVisual target : targets) {
            Entity entity = level.getEntity(target.entityId);
            if (entity instanceof LivingEntity living) {
                target.update(living);
            }
        }
    }

    private static void drawSigils(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 anchor,
            float age,
            float impactAge
    ) {
        float formation = smoothstep(age / 16.0F);
        float preFade = 1.0F - smoothstep((age - 82.0F) / 12.0F);
        float postImpactFade = impactAge < 0.0F ? 1.0F : 1.0F - smoothstep((impactAge - 20.0F) / 24.0F);
        float pulse = 0.91F + 0.09F * (float) Math.sin(age * 0.27F);
        float strength = formation * preFade * postImpactFade * pulse;
        if (strength <= 0.005F) {
            return;
        }

        float expansion = smoothstep(age / 38.0F);
        double overheadY = anchor.y + 30.0 + Math.sin(age * 0.055F) * 0.42;
        Vec3 overhead = new Vec3(anchor.x, overheadY, anchor.z);
        Vec3 upperLayer = new Vec3(anchor.x, overheadY + 0.35, anchor.z);
        Vec3 lowerLayer = new Vec3(anchor.x, overheadY - 0.35, anchor.z);
        Vec3 ground = new Vec3(anchor.x, anchor.y + 0.035, anchor.z);
        double outerRadius = 9.6 + expansion * 2.4;

        drawSeal(pose, buffer, overhead, UP, EAST, SOUTH, (float) outerRadius, age * 0.018F,
                strength * 0.9F, 255, 237, 190);
        drawSeal(pose, buffer, upperLayer, UP, EAST, SOUTH, (float) (outerRadius * 0.72), age * -0.031F,
                strength * 0.78F, 255, 255, 247);
        drawSeal(pose, buffer, lowerLayer, UP, EAST, SOUTH, (float) (outerRadius * 0.47), age * 0.047F,
                strength * 0.72F, 203, 157, 255);

        drawRing(pose, buffer, upperLayer, outerRadius, 0.075, strength, 255, 221, 139);
        drawRing(pose, buffer, overhead, outerRadius * 0.74, 0.065, strength * 0.9F, 255, 255, 241);
        drawRing(pose, buffer, lowerLayer, outerRadius * 0.49, 0.055, strength * 0.82F, 207, 162, 255);
        drawRunes(pose, buffer, overhead, outerRadius * 0.88, age, strength);

        float warningStrength = strength * (impactAge < 0.0F ? 0.92F : postImpactFade * 0.35F);
        double groundRadius = 4.8 + expansion * 1.65;
        drawSeal(pose, buffer, ground, UP, EAST, SOUTH, (float) groundRadius, age * -0.024F,
                warningStrength, 255, 236, 174);
        drawRing(pose, buffer, ground, groundRadius, 0.085, warningStrength, 255, 219, 131);
        drawRing(pose, buffer, ground.add(0.0, 0.012, 0.0), groundRadius * 0.62, 0.055,
                warningStrength * 0.84F, 248, 248, 255);
        drawRunes(pose, buffer, ground, groundRadius * 0.86, -age * 0.045F, warningStrength * 0.72F);

        if (impactAge >= 0.0F) {
            float flash = 1.0F - smoothstep(impactAge / 6.0F);
            float waveFade = 1.0F - smoothstep(impactAge / 30.0F);
            double waveRadius = 1.4 + impactAge * 0.34;
            drawSeal(pose, buffer, ground.add(0.0, 0.025, 0.0), UP, EAST, SOUTH,
                    2.2F + impactAge * 0.68F, age * 0.11F, flash * 0.88F, 255, 255, 248);
            drawRing(pose, buffer, ground.add(0.0, 0.028, 0.0), waveRadius, 0.14,
                    waveFade * 0.82F, 255, 238, 180);
            drawRing(pose, buffer, ground.add(0.0, 0.034, 0.0), waveRadius * 0.72, 0.075,
                    waveFade * 0.58F, 206, 157, 255);
        }
    }

    private static void drawPillar(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 anchor,
            float age,
            float impactAge
    ) {
        float descent = smoothstep((age - 42.0F) / 14.0F);
        float afterglow = impactAge < 0.0F ? 1.0F : 1.0F - smoothstep((impactAge - 24.0F) / 17.0F);
        float strength = descent * afterglow;
        if (strength <= 0.005F) {
            return;
        }

        double topY = anchor.y + PILLAR_HEIGHT;
        double bottomY = impactAge >= 0.0F
                ? anchor.y + 0.04
                : anchor.y + PILLAR_HEIGHT * (1.0 - descent);
        Vec3 top = new Vec3(anchor.x, topY, anchor.z);
        Vec3 bottom = new Vec3(anchor.x, bottomY, anchor.z);
        float rotation = age * 0.065F;

        emitTube(buffer, pose, top, bottom, EAST, SOUTH, 5.4, rotation,
                177, 119, 255, toAlpha(strength * 0.27F));
        emitTube(buffer, pose, top, bottom, EAST, SOUTH, 4.2, -rotation * 1.24F,
                255, 210, 112, toAlpha(strength * 0.38F));
        emitTube(buffer, pose, top, bottom, EAST, SOUTH, 3.05, rotation * 1.62F,
                255, 247, 216, toAlpha(strength * 0.5F));
        emitTube(buffer, pose, top, bottom, EAST, SOUTH, 1.72, -rotation * 1.94F,
                255, 255, 255, toAlpha(strength * 0.78F));
        emitTube(buffer, pose, top, bottom, EAST, SOUTH, 0.72, rotation * 2.3F,
                255, 255, 255, toAlpha(strength * 0.96F));

        drawDescendingStreaks(buffer, pose, anchor, topY, bottomY, age, strength);
        drawPillarPulses(pose, buffer, anchor, topY, bottomY, age, strength);
    }

    private static void drawDescendingStreaks(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            Vec3 anchor,
            double topY,
            double bottomY,
            float age,
            float strength
    ) {
        double height = topY - bottomY;
        if (height <= 0.1) {
            return;
        }

        for (int i = 0; i < 26; i++) {
            double angle = i * 2.399963229728653;
            float phase = (age * 0.105F + i * 0.173F) % 1.0F;
            double y = topY - height * phase;
            double radius = 1.65 + (i % 6) * 0.54;
            double cosine = Math.cos(angle);
            double sine = Math.sin(angle);
            Vec3 center = new Vec3(anchor.x + cosine * radius, y, anchor.z + sine * radius);
            Vec3 normal = new Vec3(cosine, 0.0, sine);
            Vec3 tangent = new Vec3(sine, 0.0, -cosine);
            int green = i % 3 == 0 ? 255 : 222;
            int blue = i % 4 == 0 ? 255 : 151;
            emitRect(buffer, pose, center, normal, tangent, UP,
                    0.045 + (i % 3) * 0.018, 0.32 + (i % 4) * 0.12,
                    age * 0.12F + i, 255, green, blue, toAlpha(strength * 0.88F));
        }
    }

    private static void drawPillarPulses(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 anchor,
            double topY,
            double bottomY,
            float age,
            float strength
    ) {
        double height = topY - bottomY;
        if (height <= 0.1) {
            return;
        }

        for (int i = 0; i < 5; i++) {
            float phase = (age * 0.052F + i * 0.2F) % 1.0F;
            double y = topY - height * phase;
            Vec3 pulseCenter = new Vec3(anchor.x, y, anchor.z);
            float opacity = strength * (0.28F + 0.22F * (float) Math.sin(age * 0.31F + i));
            drawRing(pose, buffer, pulseCenter, 2.25 + (i % 2) * 0.45, 0.11,
                    opacity, 255, 242, 196);
        }
    }

    private static void drawDissolution(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            List<TargetVisual> targets,
            float impactAge
    ) {
        if (impactAge < 0.0F || targets.isEmpty()) {
            return;
        }

        float rise = smoothstep(impactAge / 30.0F);
        float fade = 1.0F - smoothstep((impactAge - 26.0F) / 12.0F);
        for (TargetVisual target : targets) {
            float strength = fade * (target.resilient ? 0.68F : 1.0F);
            if (strength <= 0.005F) {
                continue;
            }

            for (int i = 0; i < 16; i++) {
                double angle = i * 2.399963229728653 + impactAge * (0.045 + (i % 3) * 0.008);
                double radius = target.radius * (0.56 + (i % 4) * 0.13) + rise * 0.58;
                double vertical = ((i % 5) / 4.0) * target.height + rise * (0.45 + (i % 3) * 0.16);
                double cosine = Math.cos(angle);
                double sine = Math.sin(angle);
                Vec3 center = new Vec3(
                        target.center.x + cosine * radius,
                        target.center.y - target.height * 0.35 + vertical,
                        target.center.z + sine * radius
                );
                Vec3 normal = new Vec3(cosine, 0.0, sine);
                Vec3 tangent = new Vec3(sine, 0.0, -cosine);
                int green;
                int blue;
                switch (i % 4) {
                    case 0 -> {
                        green = 255;
                        blue = 245;
                    }
                    case 1 -> {
                        green = 211;
                        blue = 112;
                    }
                    case 2 -> {
                        green = 153;
                        blue = 255;
                    }
                    default -> {
                        green = 238;
                        blue = 194;
                    }
                }
                emitRect(buffer, pose, center, normal, tangent, UP,
                        0.09 + (i % 3) * 0.035, 0.22 + (i % 4) * 0.08,
                        impactAge * 0.13F + i * 0.71F,
                        255, green, blue, toAlpha(strength * (0.78F + (i % 3) * 0.07F)));
            }

            float burst = 1.0F - smoothstep(impactAge / 7.0F);
            if (burst > 0.005F) {
                emitQuad(buffer, pose, target.center, UP, EAST, SOUTH,
                        (float) (target.radius + impactAge * 0.12F), impactAge * 0.06F,
                        255, 255, 247, toAlpha(burst * 0.68F));
            }
        }
    }

    private static void drawRunes(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 center,
            double radius,
            float rotation,
            float opacity
    ) {
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI * 2.0 / 24.0 + rotation;
            double cosine = Math.cos(angle);
            double sine = Math.sin(angle);
            Vec3 markCenter = new Vec3(center.x + cosine * radius, center.y + 0.018, center.z + sine * radius);
            Vec3 radial = new Vec3(cosine, 0.0, sine);
            Vec3 tangent = new Vec3(sine, 0.0, -cosine);
            int green = i % 3 == 0 ? 255 : 220;
            int blue = i % 4 == 0 ? 255 : 146;
            emitRect(buffer, pose, markCenter, UP, tangent, radial,
                    0.075 + (i % 3) * 0.018, 0.24 + (i % 2) * 0.09,
                    (float) angle, 255, green, blue, toAlpha(opacity * 0.88F));
        }
    }

    private static void drawRing(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 center,
            double radius,
            double thickness,
            float opacity,
            int red,
            int green,
            int blue
    ) {
        int alpha = toAlpha(opacity);
        if (alpha <= 0 || radius <= thickness) {
            return;
        }

        double innerRadius = radius - thickness;
        for (int i = 0; i < RING_SEGMENTS; i++) {
            double angle0 = Math.PI * 2.0 * i / RING_SEGMENTS;
            double angle1 = Math.PI * 2.0 * (i + 1) / RING_SEGMENTS;
            Vec3 outer0 = new Vec3(center.x + Math.cos(angle0) * radius, center.y, center.z + Math.sin(angle0) * radius);
            Vec3 outer1 = new Vec3(center.x + Math.cos(angle1) * radius, center.y, center.z + Math.sin(angle1) * radius);
            Vec3 inner0 = new Vec3(center.x + Math.cos(angle0) * innerRadius, center.y, center.z + Math.sin(angle0) * innerRadius);
            Vec3 inner1 = new Vec3(center.x + Math.cos(angle1) * innerRadius, center.y, center.z + Math.sin(angle1) * innerRadius);

            emitVertex(buffer, pose, outer0, UP, 0.0F, 0.0F, red, green, blue, alpha);
            emitVertex(buffer, pose, inner0, UP, 0.0F, 1.0F, red, green, blue, alpha);
            emitVertex(buffer, pose, inner1, UP, 1.0F, 1.0F, red, green, blue, alpha);
            emitVertex(buffer, pose, outer1, UP, 1.0F, 0.0F, red, green, blue, alpha);
        }
    }

    private static void drawSeal(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 center,
            Vec3 normal,
            Vec3 right,
            Vec3 up,
            float halfSize,
            float rotation,
            float opacity,
            int red,
            int green,
            int blue
    ) {
        int alpha = toAlpha(opacity);
        if (alpha > 0) {
            emitQuad(buffer, pose, center, normal, right, up, halfSize, rotation, red, green, blue, alpha);
        }
    }

    private static void emitTube(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            Vec3 start,
            Vec3 end,
            Vec3 right,
            Vec3 up,
            double radius,
            float rotation,
            int red,
            int green,
            int blue,
            int alpha
    ) {
        if (alpha <= 0) {
            return;
        }

        int sides = 16;
        for (int i = 0; i < sides; i++) {
            float u0 = i / (float) sides;
            float u1 = (i + 1) / (float) sides;
            double angle0 = Math.PI * 2.0 * u0 + rotation;
            double angle1 = Math.PI * 2.0 * u1 + rotation;
            Vec3 normal0 = right.scale(Math.cos(angle0)).add(up.scale(Math.sin(angle0))).normalize();
            Vec3 normal1 = right.scale(Math.cos(angle1)).add(up.scale(Math.sin(angle1))).normalize();
            Vec3 start0 = start.add(normal0.scale(radius));
            Vec3 start1 = start.add(normal1.scale(radius));
            Vec3 end1 = end.add(normal1.scale(radius));
            Vec3 end0 = end.add(normal0.scale(radius));

            emitVertex(buffer, pose, start0, normal0, u0, 1.0F, red, green, blue, alpha);
            emitVertex(buffer, pose, start1, normal1, u1, 1.0F, red, green, blue, alpha);
            emitVertex(buffer, pose, end1, normal1, u1, 0.0F, red, green, blue, alpha);
            emitVertex(buffer, pose, end0, normal0, u0, 0.0F, red, green, blue, alpha);
        }
    }

    private static void emitQuad(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            Vec3 center,
            Vec3 normal,
            Vec3 right,
            Vec3 up,
            float halfSize,
            float rotation,
            int red,
            int green,
            int blue,
            int alpha
    ) {
        emitRect(buffer, pose, center, normal, right, up, halfSize, halfSize, rotation, red, green, blue, alpha);
    }

    private static void emitRect(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            Vec3 center,
            Vec3 normal,
            Vec3 right,
            Vec3 up,
            double halfWidth,
            double halfHeight,
            float rotation,
            int red,
            int green,
            int blue,
            int alpha
    ) {
        if (alpha <= 0) {
            return;
        }

        double cosine = Math.cos(rotation);
        double sine = Math.sin(rotation);
        Vec3 rotatedRight = right.scale(cosine).add(up.scale(sine));
        Vec3 rotatedUp = up.scale(cosine).add(right.scale(-sine));
        Vec3 p0 = center.add(rotatedRight.scale(-halfWidth)).add(rotatedUp.scale(-halfHeight));
        Vec3 p1 = center.add(rotatedRight.scale(halfWidth)).add(rotatedUp.scale(-halfHeight));
        Vec3 p2 = center.add(rotatedRight.scale(halfWidth)).add(rotatedUp.scale(halfHeight));
        Vec3 p3 = center.add(rotatedRight.scale(-halfWidth)).add(rotatedUp.scale(halfHeight));
        emitVertex(buffer, pose, p0, normal, 0.0F, 1.0F, red, green, blue, alpha);
        emitVertex(buffer, pose, p1, normal, 1.0F, 1.0F, red, green, blue, alpha);
        emitVertex(buffer, pose, p2, normal, 1.0F, 0.0F, red, green, blue, alpha);
        emitVertex(buffer, pose, p3, normal, 0.0F, 0.0F, red, green, blue, alpha);
    }

    private static void emitVertex(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            Vec3 position,
            Vec3 normal,
            float u,
            float v,
            int red,
            int green,
            int blue,
            int alpha
    ) {
        buffer.addVertex(pose, (float) position.x, (float) position.y, (float) position.z)
                .setColor(red, green, blue, alpha)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

    private static float smoothstep(float value) {
        float clamped = Math.max(0.0F, Math.min(1.0F, value));
        return clamped * clamped * (3.0F - 2.0F * clamped);
    }

    private static int toAlpha(float value) {
        return Math.max(0, Math.min(255, Math.round(value * 255.0F)));
    }

    private static final class ActiveEffect {
        private final ClientLevel level;
        private final int castId;
        private final Vec3 impactPosition;
        private final long startNanos;
        private final List<TargetVisual> targets = new ArrayList<>();
        private long impactNanos;
        private boolean impacted;

        private ActiveEffect(ClientLevel level, int castId, Vec3 impactPosition, long startNanos) {
            this.level = level;
            this.castId = castId;
            this.impactPosition = impactPosition;
            this.startNanos = startNanos;
        }

        private float ageTicks(long now) {
            return (now - this.startNanos) / (float) TICK_NANOS;
        }

        private float impactAgeTicks(long now, float spellAge) {
            return this.impacted
                    ? (now - this.impactNanos) / (float) TICK_NANOS
                    : spellAge - IMPACT_TICK;
        }
    }

    private static final class TargetVisual {
        private final int entityId;
        private Vec3 center;
        private double radius;
        private double height;
        private boolean resilient;

        private TargetVisual(LivingEntity entity) {
            this(entity.getId(), entity.getBoundingBox().getCenter(), entityRadius(entity.getBoundingBox()),
                    entity.getBoundingBox().maxY - entity.getBoundingBox().minY,
                    entity.getMaxHealth() >= 200.0F);
        }

        private TargetVisual(int entityId, Vec3 center, double radius, double height, boolean resilient) {
            this.entityId = entityId;
            this.center = center;
            this.radius = radius;
            this.height = height;
            this.resilient = resilient;
        }

        private void update(LivingEntity entity) {
            AABB bounds = entity.getBoundingBox();
            this.center = bounds.getCenter();
            this.radius = entityRadius(bounds);
            this.height = Math.max(0.25, bounds.maxY - bounds.minY);
            this.resilient = entity.getMaxHealth() >= 200.0F;
        }

        private static double entityRadius(AABB bounds) {
            return Math.max(0.35, Math.max(bounds.maxX - bounds.minX, bounds.maxZ - bounds.minZ) * 0.42);
        }
    }
}