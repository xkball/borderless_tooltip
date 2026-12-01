package com.xkball.tooltip.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.xkball.tooltip.TooltipRenderer;
import com.xkball.tooltip.TooltipWindows;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.neoforged.neoforge.client.gui.PictureInPictureRendererRegistration;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Objects;

@Mixin(GameRenderer.class)
@NullMarked
abstract class GameRendererMixin implements TooltipRenderer.Factory {
    @Shadow @Final private FeatureRenderDispatcher featureRenderDispatcher;
    @Shadow @Final private FogRenderer fogRenderer;
    @Shadow @Final private SubmitNodeStorage submitNodeStorage;
    @Unique private @Nullable List<PictureInPictureRendererRegistration<?>> borderlessTooltip$pipRegistrations;

    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/client/ClientHooks;gatherPictureInPictureRenderers(Ljava/util/List;)Ljava/util/List;"))
    private List<PictureInPictureRendererRegistration<?>> borderlessTooltip$captureRegistrations(List<PictureInPictureRendererRegistration<?>> registrations) {
        this.borderlessTooltip$pipRegistrations = registrations;
        return registrations;
    }

    @Override
    public TooltipRenderer borderlessTooltip$createTooltipRenderer() {
        return new TooltipRenderer(Minecraft.getInstance().renderBuffers().bufferSource(), this.submitNodeStorage, this.featureRenderDispatcher, Objects.requireNonNull(this.borderlessTooltip$pipRegistrations), this.fogRenderer.getBuffer(FogRenderer.FogMode.NONE));
    }

    @ModifyExpressionValue(method = "processBlurEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getMainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
    private RenderTarget borderlessTooltip$blurTarget(RenderTarget original) {
        return TooltipRenderer.renderTargetOr(original);
    }

    @ModifyExpressionValue(method = "lightmap", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/client/renderer/GameRenderer;useUiLightmap:Z"))
    private boolean borderlessTooltip$useUiLightmap(boolean original) {
        return original || TooltipRenderer.isRendering();
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void borderlessTooltip$closeWindows(CallbackInfo ci) {
        TooltipWindows.close();
    }
}
