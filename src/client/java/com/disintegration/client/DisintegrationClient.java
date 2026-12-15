package com.disintegration.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import com.disintegration.SpellImpactPayload;
import com.disintegration.SpellStartPayload;

public final class DisintegrationClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(SpellStartPayload.TYPE, (payload, context) -> {
            ClientLevel level = context.client().level;
            if (level != null) {
                SpellVisuals.begin(payload.castId(), payload.startGameTime(), payload.impactX(), payload.impactY(), payload.impactZ(), level);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(SpellImpactPayload.TYPE, (payload, context) -> {
            ClientLevel level = context.client().level;
            if (level != null) {
                SpellVisuals.impact(payload.castId(), payload.entityIds(), level);
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(SpellVisuals::collectSubmits);
    }
}