package com.disintegration;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

public final class ModItems {
    private static final ResourceKey<Item> NECKLACE_KEY = ResourceKey.create(
            Registries.ITEM,
            Identifier.fromNamespaceAndPath(DisintegrationMod.MOD_ID, "disintegration_necklace")
    );
    private static final ResourceKey<CreativeModeTab> TOOLS_AND_UTILITIES = ResourceKey.create(
            Registries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath("minecraft", "tools_and_utilities")
    );

    public static final Item DISINTEGRATION_NECKLACE = Registry.register(
            BuiltInRegistries.ITEM,
            NECKLACE_KEY,
            new DisintegrationNecklaceItem(new Item.Properties()
                    .setId(NECKLACE_KEY)
                    .stacksTo(1)
                    .rarity(Rarity.EPIC)
                    .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true))
    );

    private ModItems() {
    }

    public static void initialize() {
        CreativeModeTabEvents.modifyOutputEvent(TOOLS_AND_UTILITIES)
                .register(output -> output.prepend(DISINTEGRATION_NECKLACE));
    }
}