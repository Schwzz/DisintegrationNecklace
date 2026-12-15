package com.disintegration.mixin.client;

import com.disintegration.client.SpellVisuals;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Shadow
    public abstract Identifier getTextureLocation(LivingEntityRenderState state);

    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL")
    )
    private void disintegration$rememberEntityId(
            LivingEntity entity,
            LivingEntityRenderState state,
            float partialTicks,
            CallbackInfo callbackInfo
    ) {
        SpellVisuals.rememberLivingState(state, entity.getId());
        if (SpellVisuals.dissolveProgressForState(state) > 0.0F) {
            state.deathTime = 0.0F;
        }
    }

    @ModifyReturnValue(
            method = "getRenderType(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;ZZZ)Lnet/minecraft/client/renderer/rendertype/RenderType;",
            at = @At("RETURN")
    )
    private RenderType disintegration$useTranslucentDissolveType(
            RenderType original,
            @Local(argsOnly = true) LivingEntityRenderState state
    ) {
        if (original == null || SpellVisuals.dissolveProgressForState(state) <= 0.0F) {
            return original;
        }
        return RenderTypes.entityTranslucent(this.getTextureLocation(state));
    }
}