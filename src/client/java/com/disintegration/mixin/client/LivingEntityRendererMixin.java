package com.disintegration.mixin.client;

import com.disintegration.client.SpellVisuals;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void disintegration$rememberEntityId(
            LivingEntity entity,
            LivingEntityRenderState state,
            float partialTicks,
            CallbackInfo callbackInfo
    ) {
        SpellVisuals.rememberLivingState(state, entity.getId());
    }
}