package com.disintegration;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

public final class DisintegrationMod implements ModInitializer {
    public static final String MOD_ID = "disintegration";

    @Override
    public void onInitialize() {
        ModItems.initialize();
        PayloadTypeRegistry.clientboundPlay().register(SpellStartPayload.TYPE, SpellStartPayload.CODEC);
        SpellManager.initialize();

        LootTableEvents.MODIFY_DROPS.register((holder, context, drops) -> {
            Entity source = context.getOptional(LootContextParams.THIS_ENTITY);
            // Block drops also set THIS_ENTITY (the breaker); only deaths have a damage source.
            if (source != null && source.getType() == EntityTypes.WITHER
                    && context.getOptional(LootContextParams.DAMAGE_SOURCE) != null) {
                drops.add(new ItemStack(ModItems.DISINTEGRATION_NECKLACE));
            }
        });
    }
}