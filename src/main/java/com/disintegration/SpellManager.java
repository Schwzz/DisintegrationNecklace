package com.disintegration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class SpellManager {
    private static final int SPELL_DURATION_TICKS = 92;
    private static final Map<ServerLevel, List<ActiveCast>> ACTIVE_CASTS = new WeakHashMap<>();

    private SpellManager() {
    }

    public static void initialize() {
        ServerTickEvents.END_LEVEL_TICK.register(SpellManager::tickLevel);
    }

    public static boolean start(ServerLevel level, Player caster, LivingEntity target) {
        List<ActiveCast> casts = ACTIVE_CASTS.computeIfAbsent(level, ignored -> new ArrayList<>());
        for (ActiveCast cast : casts) {
            if (cast.casterId == caster.getId()) {
                return false;
            }
        }

        ActiveCast cast = new ActiveCast(caster.getId(), target);
        casts.add(cast);
        playSound(level, target, SoundEvents.AMETHYST_BLOCK_CHIME, 0.85F, 0.68F);

        SpellStartPayload payload = new SpellStartPayload(caster.getId(), target.getId());
        Set<ServerPlayer> viewers = new HashSet<>(PlayerLookup.tracking(caster));
        viewers.addAll(PlayerLookup.tracking(target));
        if (caster instanceof ServerPlayer serverCaster) {
            viewers.add(serverCaster);
        }
        for (ServerPlayer viewer : viewers) {
            ServerPlayNetworking.send(viewer, payload);
        }
        return true;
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

    private static void playSound(ServerLevel level, LivingEntity target, SoundEvent sound, float volume, float pitch) {
        if (target.level() != level) {
            return;
        }
        Vec3 position = target.position();
        level.playSound(null, position.x, position.y, position.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static void applyDamage(ServerLevel level, LivingEntity target, float fraction, boolean finalStrike) {
        if (target.level() != level || !target.isAlive() || target.isDeadOrDying()) {
            return;
        }

        float maxHealth = target.getMaxHealth();
        float damage;
        if (maxHealth >= 200.0F) {
            damage = Math.min(Math.max(0.0F, target.getHealth() - 1.0F), maxHealth * fraction);
            if (damage <= 0.0F) {
                return;
            }
        } else if (finalStrike) {
            damage = maxHealth + 64.0F;
        } else {
            damage = Math.max(2.0F, maxHealth * fraction);
        }

        target.hurtServer(level, level.damageSources().magic(), damage);
    }

    private static final class ActiveCast {
        private final int casterId;
        private final LivingEntity target;
        private int age;

        private ActiveCast(int casterId, LivingEntity target) {
            this.casterId = casterId;
            this.target = target;
        }

        private void tick(ServerLevel level) {
            switch (age) {
                case 8 -> playSound(level, target, SoundEvents.BEACON_ACTIVATE, 0.72F, 0.66F);
                case 20 -> playSound(level, target, SoundEvents.ENCHANTMENT_TABLE_USE, 0.5F, 0.58F);
                case 31 -> playSound(level, target, SoundEvents.EVOKER_PREPARE_ATTACK, 0.75F, 0.62F);
                case 39 -> playSound(level, target, SoundEvents.WARDEN_SONIC_CHARGE, 0.5F, 0.8F);
                case 45 -> playSound(level, target, SoundEvents.EVOKER_CAST_SPELL, 1.0F, 0.62F);
                case 50 -> {
                    playSound(level, target, SoundEvents.END_PORTAL_SPAWN, 0.42F, 0.88F);
                    playSound(level, target, SoundEvents.WARDEN_SONIC_BOOM, 0.58F, 0.86F);
                }
                case 54 -> applyDamage(level, target, 0.12F, false);
                case 65 -> {
                    playSound(level, target, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.48F, 0.92F);
                    applyDamage(level, target, 0.16F, false);
                }
                case 76 -> applyDamage(level, target, 0.2F, true);
                case 86 -> playSound(level, target, SoundEvents.BEACON_DEACTIVATE, 0.72F, 0.9F);
                default -> {
                }
            }
        }
    }
}