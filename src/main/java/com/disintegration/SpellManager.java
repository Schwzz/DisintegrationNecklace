package com.disintegration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SpellManager {
    private static final int SPELL_DURATION_TICKS = 96;
    private static final int IMPACT_TICK = 56;
    private static final double IMPACT_RADIUS = 5.5;
    private static final double PILLAR_HEIGHT = 48.0;
    private static final double VISUAL_TRACKING_RADIUS = 12.5;
    private static final Map<ServerLevel, List<ActiveCast>> ACTIVE_CASTS = new WeakHashMap<>();
    private static int nextCastId = 1;

    private SpellManager() {
    }

    public static void initialize() {
        PayloadTypeRegistry.clientboundPlay().register(SpellImpactPayload.TYPE, SpellImpactPayload.CODEC);
        ServerTickEvents.END_LEVEL_TICK.register(SpellManager::tickLevel);
    }

    public static boolean start(ServerLevel level, Player caster, LivingEntity target) {
        List<ActiveCast> casts = ACTIVE_CASTS.computeIfAbsent(level, ignored -> new ArrayList<>());
        for (ActiveCast cast : casts) {
            if (cast.casterId == caster.getId()) {
                return false;
            }
        }

        AABB targetBounds = target.getBoundingBox();
        Vec3 targetCenter = targetBounds.getCenter();
        Vec3 impactPosition = new Vec3(targetCenter.x, targetBounds.minY, targetCenter.z);
        int castId = nextCastId++;
        ActiveCast cast = new ActiveCast(castId, caster.getId(), target, impactPosition);
        casts.add(cast);

        playSound(level, impactPosition, SoundEvents.BEACON_ACTIVATE, 0.92F, 0.66F);
        SpellStartPayload payload = new SpellStartPayload(
                castId,
                impactPosition.x,
                impactPosition.y,
                impactPosition.z
        );
        Set<ServerPlayer> viewers = viewersForStart(level, caster, target, impactPosition);
        for (ServerPlayer viewer : viewers) {
            ServerPlayNetworking.send(viewer, payload);
        }
        return true;
    }

    private static Set<ServerPlayer> viewersForStart(
            ServerLevel level,
            Player caster,
            LivingEntity target,
            Vec3 impactPosition
    ) {
        Set<ServerPlayer> viewers = new HashSet<>(PlayerLookup.tracking(caster));
        viewers.addAll(PlayerLookup.tracking(target));
        addAreaViewers(viewers, level, impactPosition, VISUAL_TRACKING_RADIUS);
        if (caster instanceof ServerPlayer serverCaster) {
            viewers.add(serverCaster);
        }
        return viewers;
    }

    private static Set<ServerPlayer> viewersForImpact(ServerLevel level, ActiveCast cast) {
        Set<ServerPlayer> viewers = new HashSet<>(PlayerLookup.tracking(cast.target));
        addAreaViewers(viewers, level, cast.impactPosition, IMPACT_RADIUS + 1.0);
        return viewers;
    }

    private static void addAreaViewers(
            Set<ServerPlayer> viewers,
            ServerLevel level,
            Vec3 center,
            double radius
    ) {
        viewers.addAll(PlayerLookup.tracking(
                level,
                BlockPos.containing(center.x - radius, center.y, center.z - radius)
        ));
        viewers.addAll(PlayerLookup.tracking(
                level,
                BlockPos.containing(center.x - radius, center.y, center.z + radius)
        ));
        viewers.addAll(PlayerLookup.tracking(
                level,
                BlockPos.containing(center.x + radius, center.y, center.z - radius)
        ));
        viewers.addAll(PlayerLookup.tracking(
                level,
                BlockPos.containing(center.x + radius, center.y, center.z + radius)
        ));
    }

    private static void tickLevel(ServerLevel level) {
        List<ActiveCast> casts = ACTIVE_CASTS.get(level);
        if (casts == null) {
            return;
        }

        Iterator<ActiveCast> iterator = casts.iterator();
        while (iterator.hasNext()) {
            ActiveCast cast = iterator.next();
            cast.age++;
            cast.tick(level);
            if (cast.age >= SPELL_DURATION_TICKS) {
                iterator.remove();
            }
        }

        if (casts.isEmpty()) {
            ACTIVE_CASTS.remove(level);
        }
    }

    private static void playSound(ServerLevel level, Vec3 position, SoundEvent sound, float volume, float pitch) {
        level.playSound(
                null,
                position.x,
                position.y,
                position.z,
                sound,
                SoundSource.PLAYERS,
                volume,
                pitch
        );
    }

    private static void impact(ServerLevel level, ActiveCast cast) {
        if (cast.impacted) {
            return;
        }
        cast.impacted = true;
        playSound(level, cast.impactPosition, SoundEvents.WARDEN_SONIC_BOOM, 1.1F, 0.58F);

        Vec3 center = cast.impactPosition;
        AABB searchArea = new AABB(
                center.x - IMPACT_RADIUS,
                center.y - 1.0,
                center.z - IMPACT_RADIUS,
                center.x + IMPACT_RADIUS,
                center.y + PILLAR_HEIGHT,
                center.z + IMPACT_RADIUS
        );
        List<LivingEntity> candidates = level.getEntitiesOfClass(
                LivingEntity.class,
                searchArea,
                candidate -> candidate.getId() != cast.casterId
                        && candidate.isAlive()
                        && !candidate.isDeadOrDying()
                        && !candidate.isSpectator()
        );
        List<Integer> affectedEntityIds = new ArrayList<>();
        for (LivingEntity candidate : candidates) {
            if (!intersectsImpactCylinder(candidate.getBoundingBox(), center)) {
                continue;
            }

            float maxHealth = candidate.getMaxHealth();
            float damage;
            if (maxHealth >= 200.0F) {
                damage = Math.min(Math.max(0.0F, candidate.getHealth() - 1.0F), maxHealth * 0.35F);
            } else {
                damage = maxHealth + 64.0F;
            }
            if (damage > 0.0F && candidate.hurtServer(level, level.damageSources().magic(), damage)) {
                affectedEntityIds.add(candidate.getId());
            }
        }

        SpellImpactPayload payload = new SpellImpactPayload(cast.castId, affectedEntityIds);
        for (ServerPlayer viewer : viewersForImpact(level, cast)) {
            ServerPlayNetworking.send(viewer, payload);
        }
    }

    private static boolean intersectsImpactCylinder(AABB bounds, Vec3 center) {
        if (bounds.maxY < center.y - 1.0 || bounds.minY > center.y + PILLAR_HEIGHT) {
            return false;
        }

        double closestX = Math.max(bounds.minX, Math.min(center.x, bounds.maxX));
        double closestZ = Math.max(bounds.minZ, Math.min(center.z, bounds.maxZ));
        double deltaX = closestX - center.x;
        double deltaZ = closestZ - center.z;
        return deltaX * deltaX + deltaZ * deltaZ <= IMPACT_RADIUS * IMPACT_RADIUS;
    }

    private static final class ActiveCast {
        private final int castId;
        private final int casterId;
        private final LivingEntity target;
        private final Vec3 impactPosition;
        private int age;
        private boolean impacted;

        private ActiveCast(int castId, int casterId, LivingEntity target, Vec3 impactPosition) {
            this.castId = castId;
            this.casterId = casterId;
            this.target = target;
            this.impactPosition = impactPosition;
        }

        private void tick(ServerLevel level) {
            switch (this.age) {
                case 12 -> playSound(level, this.impactPosition, SoundEvents.ENCHANTMENT_TABLE_USE, 0.62F, 0.64F);
                case 30 -> playSound(level, this.impactPosition, SoundEvents.WARDEN_SONIC_CHARGE, 0.72F, 0.72F);
                case 46 -> playSound(level, this.impactPosition, SoundEvents.END_PORTAL_SPAWN, 0.48F, 0.74F);
                case IMPACT_TICK -> impact(level, this);
                case 64 -> playSound(level, this.impactPosition, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.76F, 0.82F);
                case 86 -> playSound(level, this.impactPosition, SoundEvents.BEACON_DEACTIVATE, 0.72F, 0.92F);
                default -> {
                }
            }
        }
    }
}