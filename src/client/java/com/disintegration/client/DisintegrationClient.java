package com.disintegration.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import com.disintegration.SpellStartPayload;

public final class DisintegrationClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(SpellStartPayload.TYPE, (payload, context) ->
                SpellVisuals.begin(payload.casterId(), payload.targetId(), context.client().level));
        LevelRenderEvents.COLLECT_SUBMITS.register(SpellVisuals::collectSubmits);
    }
}