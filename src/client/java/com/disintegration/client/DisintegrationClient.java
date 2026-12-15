package com.disintegration.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import com.disintegration.SpellImpactPayload;
import com.disintegration.SpellStartPayload;
import com.disintegration.SpellTimelinePayload;

public final class DisintegrationClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(SpellStartPayload.TYPE, (payload, context) -> {
            ClientLevel level = context.client().level;
            if (level != null) {
                SpellVisuals.synchronize(payload.castId(), payload.ageTicks(), payload.impactX(), payload.impactY(), payload.impactZ(), level);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(SpellTimelinePayload.TYPE, (payload, context) -> {
            ClientLevel level = context.client().level;
            if (level != null) {
                SpellVisuals.synchronize(payload.castId(), payload.ageTicks(), payload.impactX(), payload.impactY(), payload.impactZ(), level);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(SpellImpactPayload.TYPE, (payload, context) -> {
            ClientLevel level = context.client().level;
            if (level != null) {
                SpellVisuals.impact(
                        payload.castId(),
                        payload.ageTicks(),
                        payload.impactX(),
                        payload.impactY(),
                        payload.impactZ(),
                        payload.entityIds(),
                        level
                );
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(SpellVisuals::collectSubmits);
    }
}