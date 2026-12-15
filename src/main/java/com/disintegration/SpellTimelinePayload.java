package com.disintegration;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SpellTimelinePayload(int castId, int ageTicks, double impactX, double impactY, double impactZ) implements CustomPacketPayload {
    public static final Type<SpellTimelinePayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(DisintegrationMod.MOD_ID, "spell_timeline")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, SpellTimelinePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SpellTimelinePayload::castId,
            ByteBufCodecs.VAR_INT, SpellTimelinePayload::ageTicks,
            ByteBufCodecs.DOUBLE, SpellTimelinePayload::impactX,
            ByteBufCodecs.DOUBLE, SpellTimelinePayload::impactY,
            ByteBufCodecs.DOUBLE, SpellTimelinePayload::impactZ,
            SpellTimelinePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}