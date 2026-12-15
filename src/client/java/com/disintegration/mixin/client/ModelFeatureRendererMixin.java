package com.disintegration.mixin.client;

import com.disintegration.client.DissolveVertexConsumer;
import com.disintegration.client.SpellVisuals;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.model.Model;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ModelFeatureRenderer.class)
public abstract class ModelFeatureRendererMixin {
    @Unique
    private static final ThreadLocal<DissolveVertexConsumer> disintegration$VERTEX_BUFFERS =
            ThreadLocal.withInitial(DissolveVertexConsumer::new);

    @WrapOperation(
            method = "prepareModel(Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$Submit;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/Model;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"
            )
    )
    private void disintegration$dissolveModelVertices(
            Model<?> model,
            PoseStack poseStack,
            VertexConsumer buffer,
            int lightCoords,
            int overlayCoords,
            int color,
            Operation<Void> original,
            @Local(argsOnly = true) ModelFeatureRenderer.Submit<?> submit
    ) {
        if (!(submit.state() instanceof LivingEntityRenderState state)) {
            original.call(model, poseStack, buffer, lightCoords, overlayCoords, color);
            return;
        }

        float progress = SpellVisuals.dissolveProgressForState(state);
        if (progress <= 0.0F) {
            original.call(model, poseStack, buffer, lightCoords, overlayCoords, color);
            return;
        }

        DissolveVertexConsumer dissolveBuffer = disintegration$VERTEX_BUFFERS.get();
        dissolveBuffer.begin(buffer, progress);
        boolean completed = false;
        try {
            original.call(model, poseStack, dissolveBuffer, lightCoords, overlayCoords, color);
            completed = true;
        } finally {
            dissolveBuffer.finish(completed);
        }
    }
}