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
import net.minecraft.world.phys.Vec3;

import static com.disintegration.DisintegrationMod.MOD_ID;

public final class SpellVisuals {
    private static final long TICK_NANOS = 50_000_000L;
    private static final float LIFETIME_TICKS = 92.0F;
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

    public static void begin(int casterId, int targetId, ClientLevel level) {
        if (level == null) {
            return;
        }

        Entity caster = level.getEntity(casterId);
        Entity target = level.getEntity(targetId);
        Vec3 origin = caster == null ? new Vec3(0.0, 0.0, 0.0) : caster.getEyePosition();
        Vec3 targetPosition = target == null
                ? new Vec3(origin.x, origin.y, origin.z + 2.0)
                : target.getEyePosition();
        boolean protectedTarget = target instanceof LivingEntity living && living.getMaxHealth() >= 200.0F;
        EFFECTS.add(new ActiveEffect(level, casterId, targetId, origin, targetPosition, protectedTarget, System.nanoTime()));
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
            if (effect.level != currentLevel || effect.targetId != entityId || effect.protectedTarget) {
                continue;
            }
            float age = effect.ageTicks(now);
            float dissolve = smoothstep((age - 42.0F) / 34.0F);
            float shimmer = (float) Math.sin(age * 1.7F + entityId * 0.73F) * 0.035F * dissolve * (1.0F - dissolve);
            progress = Math.max(progress, Math.max(0.0F, Math.min(1.0F, dissolve + shimmer)));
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

            Entity caster = level.getEntity(effect.casterId);
            if (caster != null) {
                effect.origin = caster.getEyePosition();
            }
            Entity target = level.getEntity(effect.targetId);
            if (target != null) {
                effect.targetPosition = target.getEyePosition();
                effect.protectedTarget = target instanceof LivingEntity living && living.getMaxHealth() >= 200.0F;
            }

            Vec3 origin = effect.origin;
            Vec3 targetPosition = effect.targetPosition;
            Vec3 delta = new Vec3(
                    targetPosition.x - origin.x,
                    targetPosition.y - origin.y,
                    targetPosition.z - origin.z
            );
            if (Math.abs(delta.x) + Math.abs(delta.y) + Math.abs(delta.z) < 0.001) {
                delta = new Vec3(0.0, 0.0, 1.0);
            }
            Vec3 axis = delta.normalize();
            Vec3 reference = Math.abs(axis.y) > 0.92 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
            Vec3 right = axis.cross(reference).normalize();
            Vec3 up = right.cross(axis).normalize();

            PoseStack poseStack = context.poseStack();
            poseStack.pushPose();
            poseStack.translate(-cameraPosition.x, -cameraPosition.y, -cameraPosition.z);
            SubmitNodeCollector collector = context.submitNodeCollector();
            collector.submitCustomGeometry(poseStack, SIGIL_RENDER_TYPE,
                    (pose, buffer) -> drawSigils(pose, buffer, origin, targetPosition, axis, right, up, age));
            collector.submitCustomGeometry(poseStack, BEAM_RENDER_TYPE,
                    (pose, buffer) -> drawBeam(pose, buffer, origin, targetPosition, axis, right, up, age));
            collector.submitCustomGeometry(poseStack, SHARD_RENDER_TYPE,
                    (pose, buffer) -> drawShards(pose, buffer, origin, targetPosition, axis, right, up, age));
            poseStack.popPose();
        }
    }

    private static void drawSigils(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 origin,
            Vec3 target,
            Vec3 axis,
            Vec3 right,
            Vec3 up,
            float age
    ) {
        float formation = 0.16F + 0.84F * smoothstep(age / 34.0F);
        float fade = 1.0F - smoothstep((age - 78.0F) / 12.0F);
        float pulse = 0.82F + 0.18F * (float) Math.sin(age * 0.34F);
        float strength = formation * fade * pulse;
        Vec3 sourceCenter = origin.add(axis.scale(0.72));
        Vec3 middleCenter = mix(sourceCenter, target, 0.5F);
        Vec3 targetCenter = target.add(axis.scale(0.028));

        drawSeal(pose, buffer, sourceCenter.add(axis.scale(0.022)), axis, right, up, 1.22F, age * 0.045F, strength, 255, 222, 146);
        drawSeal(pose, buffer, sourceCenter.add(axis.scale(0.014)), axis, right, up, 0.86F, age * -0.071F, strength * 0.82F, 248, 249, 255);
        drawSeal(pose, buffer, sourceCenter.add(axis.scale(0.006)), axis, right, up, 0.53F, age * 0.11F, strength * 0.72F, 193, 143, 255);

        drawSeal(pose, buffer, targetCenter.add(axis.scale(0.022)), axis, right, up, 1.03F, age * -0.038F, strength * 0.92F, 255, 232, 171);
        drawSeal(pose, buffer, targetCenter.add(axis.scale(0.014)), axis, right, up, 0.72F, age * 0.064F, strength * 0.78F, 250, 250, 255);
        drawSeal(pose, buffer, targetCenter.add(axis.scale(0.006)), axis, right, up, 0.44F, age * -0.095F, strength * 0.7F, 199, 155, 255);

        float middleStrength = strength * smoothstep((age - 9.0F) / 14.0F) * (1.0F - smoothstep((age - 68.0F) / 9.0F));
        drawSeal(pose, buffer, middleCenter.add(axis.scale(0.014)), axis, right, up, 0.88F, age * 0.055F, middleStrength * 0.78F, 255, 244, 210);

        float impact = smoothstep((age - 48.0F) / 4.0F) * (1.0F - smoothstep((age - 83.0F) / 8.0F));
        if (impact > 0.005F) {
            float rippleSize = 0.32F + Math.max(0.0F, age - 50.0F) * 0.022F;
            drawSeal(pose, buffer, targetCenter.add(axis.scale(0.035)), axis, right, up,
                    rippleSize, age * 0.13F, impact * 0.55F, 255, 248, 224);
            drawSeal(pose, buffer, targetCenter.add(axis.scale(0.045)), axis, right, up,
                    rippleSize * 0.62F, age * -0.17F, impact * 0.32F, 203, 152, 255);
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

    private static void drawBeam(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 origin,
            Vec3 target,
            Vec3 axis,
            Vec3 right,
            Vec3 up,
            float age
    ) {
        float appear = smoothstep((age - 36.0F) / 10.0F);
        float fade = 1.0F - smoothstep((age - 78.0F) / 12.0F);
        float strength = appear * fade * (0.84F + 0.16F * (float) Math.sin(age * 0.72F));
        if (strength <= 0.005F) {
            return;
        }

        Vec3 start = origin.add(axis.scale(0.76));
        Vec3 end = mix(start, target, smoothstep((age - 34.0F) / 8.0F));
        float spin = age * 0.09F;
        emitTube(buffer, pose, start, end, right, up, 0.76, spin, 170, 112, 248, toAlpha(strength * 0.27F));
        emitTube(buffer, pose, start, end, right, up, 0.46, -spin * 1.35F, 255, 205, 111, toAlpha(strength * 0.48F));
        emitTube(buffer, pose, start, end, right, up, 0.22, spin * 1.8F, 255, 249, 222, toAlpha(strength * 0.82F));
        emitTube(buffer, pose, start, end, right, up, 0.10, -spin * 2.1F, 255, 255, 255, toAlpha(strength * 0.72F));

        for (int i = 0; i < 4; i++) {
            float alongBeam = (age * 0.06F + i * 0.25F) % 1.0F;
            float pulse = strength * (0.24F + 0.24F * (0.5F + 0.5F * (float) Math.sin(age * 0.45F + i * 2.0F)));
            Vec3 pulseCenter = mix(start, end, alongBeam);
            emitQuad(buffer, pose, pulseCenter, axis, right, up, 0.12F, age * 0.21F + i,
                    255, 247, 220, toAlpha(pulse * 0.78F));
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
        int sides = 12;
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

    private static void drawShards(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 origin,
            Vec3 target,
            Vec3 axis,
            Vec3 right,
            Vec3 up,
            float age
    ) {
        float gathering = 1.0F - smoothstep((age - 27.0F) / 13.0F);
        int gatheringAlpha = toAlpha((0.28F + 0.48F * smoothstep(age / 25.0F)) * gathering);
        if (gatheringAlpha > 0) {
            for (int i = 0; i < 8; i++) {
                double angle = i * 0.7853981633974483 - age * 0.16;
                double radius = 1.0 - 0.72 * smoothstep(age / 38.0F) + (i % 3) * 0.12;
                Vec3 center = origin.add(axis.scale(0.48))
                        .add(right.scale(Math.cos(angle) * radius))
                        .add(up.scale(Math.sin(angle) * radius));
                emitQuad(buffer, pose, center, axis, right, up, 0.09F + (i % 2) * 0.025F,
                        age * 0.13F + i, 255, 235, 181, gatheringAlpha);
            }
        }

        float fragments = smoothstep((age - 42.0F) / 9.0F) * (1.0F - smoothstep((age - 88.0F) / 4.0F));
        if (fragments > 0.005F) {
            for (int i = 0; i < 24; i++) {
                double vertical = 1.0 - 2.0 * ((i + 0.5) / 24.0);
                double ringRadius = Math.sqrt(1.0 - vertical * vertical);
                double angle = i * 2.399963229728653 + age * 0.035;
                Vec3 direction = right.scale(Math.cos(angle) * ringRadius)
                        .add(up.scale(Math.sin(angle) * ringRadius))
                        .add(axis.scale(vertical))
                        .normalize();
                double outward = 0.12 + Math.max(0.0, age - 42.0F) * (0.014 + (i % 4) * 0.0025)
                        + 0.045 * Math.sin(age * 0.28 + i);
                Vec3 center = target.add(direction.scale(outward));
                double axisAlignment = direction.x * axis.x + direction.y * axis.y + direction.z * axis.z;
                Vec3 reference = Math.abs(axisAlignment) > 0.92 ? right : axis;
                Vec3 shardRight = direction.cross(reference).normalize();
                Vec3 shardUp = shardRight.cross(direction).normalize();
                int red = 255;
                int green;
                int blue;
                switch (i % 5) {
                    case 0 -> {
                        green = 253;
                        blue = 238;
                    }
                    case 1 -> {
                        green = 224;
                        blue = 142;
                    }
                    case 2 -> {
                        green = 243;
                        blue = 203;
                    }
                    case 3 -> {
                        green = 151;
                        blue = 255;
                    }
                    default -> {
                        green = 214;
                        blue = 112;
                    }
                }
                float size = 0.075F + (i % 4) * 0.018F;
                float opacity = fragments * (0.72F + (i % 3) * 0.09F);
                emitQuad(buffer, pose, center, direction, shardRight, shardUp, size,
                        age * 0.13F + i * 0.79F, red, green, blue, toAlpha(opacity));
            }
        }

        float burst = smoothstep((age - 74.0F) / 3.0F) * (1.0F - smoothstep((age - 86.0F) / 6.0F));
        int burstAlpha = toAlpha(burst * 0.58F);
        if (burstAlpha > 0) {
            emitQuad(buffer, pose, target.add(axis.scale(0.04)), axis, right, up,
                    0.18F + burst * 0.62F, age * 0.08F, 255, 250, 234, burstAlpha);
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
        double cosine = Math.cos(rotation);
        double sine = Math.sin(rotation);
        Vec3 rotatedRight = right.scale(cosine).add(up.scale(sine));
        Vec3 rotatedUp = up.scale(cosine).add(right.scale(-sine));
        Vec3 p0 = center.add(rotatedRight.scale(-halfSize)).add(rotatedUp.scale(-halfSize));
        Vec3 p1 = center.add(rotatedRight.scale(halfSize)).add(rotatedUp.scale(-halfSize));
        Vec3 p2 = center.add(rotatedRight.scale(halfSize)).add(rotatedUp.scale(halfSize));
        Vec3 p3 = center.add(rotatedRight.scale(-halfSize)).add(rotatedUp.scale(halfSize));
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

    private static Vec3 mix(Vec3 first, Vec3 second, float amount) {
        return new Vec3(
                first.x + (second.x - first.x) * amount,
                first.y + (second.y - first.y) * amount,
                first.z + (second.z - first.z) * amount
        );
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
        private final int casterId;
        private final int targetId;
        private final long startNanos;
        private Vec3 origin;
        private Vec3 targetPosition;
        private boolean protectedTarget;

        private ActiveEffect(
                ClientLevel level,
                int casterId,
                int targetId,
                Vec3 origin,
                Vec3 targetPosition,
                boolean protectedTarget,
                long startNanos
        ) {
            this.level = level;
            this.casterId = casterId;
            this.targetId = targetId;
            this.origin = origin;
            this.targetPosition = targetPosition;
            this.protectedTarget = protectedTarget;
            this.startNanos = startNanos;
        }

        private float ageTicks(long now) {
            return (now - this.startNanos) / (float) TICK_NANOS;
        }
    }
}