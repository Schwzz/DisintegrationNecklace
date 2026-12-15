package com.disintegration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SpellManager {
    private static final int SPELL_DURATION_TICKS = 82;
    private static final int IMPACT_TICK = 50;
    private static final double IMPACT_RADIUS = 5.5;
    private static final double PILLAR_HEIGHT = 48.0;
    private static final double VISUAL_TRACKING_RADIUS = 12.5;
    private static final double VISUAL_TRACKING_RADIUS_SQUARED = VISUAL_TRACKING_RADIUS * VISUAL_TRACKING_RADIUS;
    private static final Map<ServerLevel, List<ActiveCast>> ACTIVE_CASTS = new WeakHashMap<>();
    private static int nextCastId = 1;
    private static final ResourceKey<DamageType> SPELL_DAMAGE = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            Identifier.fromNamespaceAndPath(DisintegrationMod.MOD_ID, "disintegration")
    );

    private SpellManager() {
    }

    public static void initialize() {
        PayloadTypeRegistry.clientboundPlay().register(SpellImpactPayload.TYPE, SpellImpactPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SpellTimelinePayload.TYPE, SpellTimelinePayload.CODEC);
        ServerTickEvents.END_LEVEL_TICK.register(SpellManager::tickLevel);
    }

    public static boolean start(ServerLevel level, Player caster, LivingEntity target) {
        List<ActiveCast> casts = ACTIVE_CASTS.computeIfAbsent(level, ignored -> new ArrayList<>());
        for (ActiveCast cast : casts) {
            if (cast.casterId.equals(caster.getUUID())) {
                return false;
            }
        }

        AABB targetBounds = target.getBoundingBox();
        Vec3 targetCenter = targetBounds.getCenter();
        Vec3 impactPosition = new Vec3(targetCenter.x, targetBounds.minY, targetCenter.z);
        int castId = nextCastId++;
        ActiveCast cast = new ActiveCast(castId, caster.getUUID(), caster.getTeam(), impactPosition);
        casts.add(cast);

        Set<ServerPlayer> viewers = viewersForStart(level, caster, target, impactPosition);
        for (ServerPlayer viewer : viewers) {
            UUID viewerId = viewer.getUUID();
            cast.viewerIds.add(viewerId);
            cast.currentViewerIds.add(viewerId);
            sendStart(viewer, cast);
        }
        return true;
    }

    private static Set<ServerPlayer> viewersForStart(
            ServerLevel level,
            Player caster,
            LivingEntity target,
            Vec3 impactPosition
    ) {
        Set<ServerPlayer> viewers = new HashSet<>();
        for (ServerPlayer viewer : PlayerLookup.level(level)) {
            if (viewer.distanceToSqr(impactPosition) <= VISUAL_TRACKING_RADIUS_SQUARED) {
                viewers.add(viewer);
            }
        }
        viewers.addAll(PlayerLookup.tracking(caster));
        viewers.addAll(PlayerLookup.tracking(target));
        if (caster instanceof ServerPlayer serverCaster) {
            viewers.add(serverCaster);
        }
        return viewers;
    }

    private static Set<ServerPlayer> viewersForCast(ServerLevel level, ActiveCast cast) {
        Set<ServerPlayer> viewers = new HashSet<>();
        for (ServerPlayer viewer : PlayerLookup.level(level)) {
            if (cast.viewerIds.contains(viewer.getUUID())
                    || viewer.distanceToSqr(cast.impactPosition) <= VISUAL_TRACKING_RADIUS_SQUARED) {
                viewers.add(viewer);
            }
        }
        return viewers;
    }

    private static Set<ServerPlayer> refreshViewers(ServerLevel level, ActiveCast cast) {
        Set<ServerPlayer> viewers = viewersForCast(level, cast);
        Set<UUID> currentViewerIds = new HashSet<>();
        for (ServerPlayer viewer : viewers) {
            UUID viewerId = viewer.getUUID();
            if (cast.viewerIds.add(viewerId) || !cast.currentViewerIds.contains(viewerId)) {
                sendStart(viewer, cast);
                if (cast.impacted) {
                    sendImpact(viewer, cast);
                }
            }
            currentViewerIds.add(viewerId);
        }
        cast.currentViewerIds.clear();
        cast.currentViewerIds.addAll(currentViewerIds);
        return viewers;
    }

    private static void sendStart(ServerPlayer viewer, ActiveCast cast) {
        Vec3 position = cast.impactPosition;
        ServerPlayNetworking.send(viewer, new SpellStartPayload(
                cast.castId,
                cast.age,
                position.x,
                position.y,
                position.z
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
            Set<ServerPlayer> viewers = refreshViewers(level, cast);
            cast.tick(level, viewers);
            Vec3 position = cast.impactPosition;
            SpellTimelinePayload timeline = new SpellTimelinePayload(
                    cast.castId,
                    cast.age,
                    position.x,
                    position.y,
                    position.z
            );
            for (ServerPlayer viewer : viewers) {
                ServerPlayNetworking.send(viewer, timeline);
            }
            if (cast.age >= SPELL_DURATION_TICKS) {
                iterator.remove();
            }
        }

        if (casts.isEmpty()) {
            ACTIVE_CASTS.remove(level);
        }
    }

    private static void impact(ServerLevel level, ActiveCast cast, Set<ServerPlayer> viewers) {
        if (cast.impacted) {
            return;
        }
        cast.impacted = true;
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
                candidate -> !candidate.getUUID().equals(cast.casterId)
                        && candidate.isAlive()
                        && !candidate.isDeadOrDying()
                        && !candidate.isSpectator()
        );
        ServerPlayer caster = level.getServer().getPlayerList().getPlayer(cast.casterId);
        Holder<DamageType> damageType = level.registryAccess()
                .lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(SPELL_DAMAGE);
        DamageSource source = caster != null
                ? new DamageSource(damageType, caster, caster)
                : new DamageSource(damageType);
        List<Integer> affectedEntityIds = new ArrayList<>();
        for (LivingEntity candidate : candidates) {
            // Also spares all players when the caster is offline and PvP cannot be checked.
            if (SpellProtection.isProtected(caster, cast.casterTeam, candidate)) {
                continue;
            }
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
            if (damage > 0.0F && candidate.hurtServer(level, source, damage)) {
                affectedEntityIds.add(candidate.getId());
            }
        }

        cast.affectedEntityIds = List.copyOf(affectedEntityIds);
        for (ServerPlayer viewer : viewers) {
            sendImpact(viewer, cast);
        }
    }

    private static void sendImpact(ServerPlayer viewer, ActiveCast cast) {
        Vec3 center = cast.impactPosition;
        SpellImpactPayload payload = new SpellImpactPayload(
                cast.castId,
                cast.age,
                center.x,
                center.y,
                center.z,
                cast.affectedEntityIds
        );
        ServerPlayNetworking.send(viewer, payload);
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
        private final UUID casterId;
        private final PlayerTeam casterTeam;
        private final Vec3 impactPosition;
        private final Set<UUID> viewerIds = new HashSet<>();
        private final Set<UUID> currentViewerIds = new HashSet<>();
        private List<Integer> affectedEntityIds = List.of();
        private int age;
        private boolean impacted;

        private ActiveCast(int castId, UUID casterId, PlayerTeam casterTeam, Vec3 impactPosition) {
            this.castId = castId;
            this.casterId = casterId;
            this.casterTeam = casterTeam;
            this.impactPosition = impactPosition;
        }

        private void tick(ServerLevel level, Set<ServerPlayer> viewers) {
            if (this.age == IMPACT_TICK) {
                impact(level, this, viewers);
            }
        }
    }
}