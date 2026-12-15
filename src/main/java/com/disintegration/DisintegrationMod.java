package com.disintegration;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

public final class DisintegrationMod implements ModInitializer {
    public static final String MOD_ID = "disintegration";
    private static final ResourceKey<LootTable> WITHER_DEATH_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath("minecraft", "entities/wither")
    );

    @Override
    public void onInitialize() {
        ModItems.initialize();
        PayloadTypeRegistry.clientboundPlay().register(SpellStartPayload.TYPE, SpellStartPayload.CODEC);
        SpellManager.initialize();

        LootTableEvents.MODIFY_DROPS.register((holder, context, drops) -> {
            // Only the Wither's own death table: not blocks it breaks, not other tables that mention it.
            if (holder.is(WITHER_DEATH_LOOT)
                    && context.getOptional(LootContextParams.THIS_ENTITY) instanceof LivingEntity wither
                    && wither.getType() == EntityTypes.WITHER
                    && wither.isDeadOrDying()
                    && context.getOptional(LootContextParams.DAMAGE_SOURCE) != null) {
                drops.add(new ItemStack(ModItems.DISINTEGRATION_NECKLACE));
            }
        });
    }
}