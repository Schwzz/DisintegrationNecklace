package com.disintegration;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.PlayerTeam;

public final class SpellProtection {
    private static final TagKey<EntityType<?>> PROTECTED = TagKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(DisintegrationMod.MOD_ID, "spell_protected")
    );

    private SpellProtection() {
    }

    /** caster is null when offline; casterTeam is then the team remembered from the cast. */
    public static boolean isProtected(ServerPlayer caster, PlayerTeam casterTeam, LivingEntity candidate) {
        PlayerTeam team = caster != null ? caster.getTeam() : casterTeam;
        boolean teammate = team != null && team == candidate.getTeam() && !team.isAllowFriendlyFire();
        boolean owned = candidate instanceof OwnableEntity ownable && ownable.getOwnerReference() != null
                || candidate instanceof TamableAnimal animal && animal.isTame()
                || candidate instanceof AbstractHorse horse && horse.isTamed();
        boolean isPlayer = candidate instanceof Player;
        boolean mayHarm = caster != null && candidate instanceof Player player && caster.canHarmPlayer(player);
        return ProtectionRules.isProtected(candidate.is(PROTECTED), owned, teammate, isPlayer, mayHarm);
    }
}
