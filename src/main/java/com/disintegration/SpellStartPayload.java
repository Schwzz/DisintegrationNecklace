package com.disintegration;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SpellStartPayload(int casterId, int targetId) implements CustomPacketPayload {
    public static final Type<SpellStartPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(DisintegrationMod.MOD_ID, "spell_start")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, SpellStartPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SpellStartPayload::casterId,
            ByteBufCodecs.VAR_INT, SpellStartPayload::targetId,
            SpellStartPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}