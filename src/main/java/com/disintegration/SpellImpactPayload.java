package com.disintegration;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SpellImpactPayload(int castId, List<Integer> entityIds) implements CustomPacketPayload {
    public static final Type<SpellImpactPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(DisintegrationMod.MOD_ID, "spell_impact")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, SpellImpactPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SpellImpactPayload::castId,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), SpellImpactPayload::entityIds,
            SpellImpactPayload::new
    );

    public SpellImpactPayload {
        entityIds = List.copyOf(entityIds);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}