package com.xkball.tooltip.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.xkball.tooltip.TooltipRenderer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
import org.joml.Matrix4f;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiRenderer.class)
@NullMarked
abstract class GuiRendererMixin {
    @ModifyExpressionValue(method = "draw", at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4f;setTranslation(FFF)Lorg/joml/Matrix4f;"))
    private Matrix4f borderlessTooltip$origin(Matrix4f modelView) {
        return TooltipRenderer.applyOrigin(modelView);
    }

    @Inject(method = "enableScissor", at = @At("HEAD"), cancellable = true)
    private void borderlessTooltip$scissor(ScreenRectangle rectangle, RenderPass renderPass, CallbackInfo ci) {
        if (TooltipRenderer.applyRegionScissor(rectangle, renderPass)) ci.cancel();
    }

    @ModifyExpressionValue(method = "draw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;getWidth()I"))
    private int borderlessTooltip$width(int original) {
        return TooltipRenderer.widthOr(original);
    }

    @ModifyExpressionValue(method = "draw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;getHeight()I"))
    private int borderlessTooltip$height(int original) {
        return TooltipRenderer.heightOr(original);
    }

    @ModifyExpressionValue(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getMainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
    private RenderTarget borderlessTooltip$target(RenderTarget original) {
        return TooltipRenderer.renderTargetOr(original);
    }
}
