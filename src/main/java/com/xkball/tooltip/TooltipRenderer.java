package com.xkball.tooltip;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.neoforged.neoforge.client.gui.PictureInPictureRendererRegistration;
import org.joml.Matrix4f;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

@NullMarked
public final class TooltipRenderer implements AutoCloseable {
    private static @Nullable Output output;
    private final GuiRenderState state = new GuiRenderState();
    private final GuiRenderer renderer;
    private final GlobalSettingsUniform globals = new GlobalSettingsUniform();
    private final GpuBufferSlice noFog;

    public TooltipRenderer(MultiBufferSource.BufferSource buffers, SubmitNodeCollector nodes, FeatureRenderDispatcher features, List<PictureInPictureRendererRegistration<?>> registrations, GpuBufferSlice noFog) {
        this.renderer = new GuiRenderer(this.state, buffers, nodes, features, registrations);
        this.noFog = noFog;
    }

    static TooltipRenderer create() {
        return ((Factory) Minecraft.getInstance().gameRenderer).borderlessTooltip$createTooltipRenderer();
    }

    GuiRenderState renderState() {
        return this.state;
    }

    void render(TextureTarget target, int guiScale, ScreenRectangle region) {
        var previous = output;
        output = new Output(target, region, guiScale);
        try {
            this.draw(target);
        } finally {
            output = previous;
        }
    }

    public static Matrix4f applyOrigin(Matrix4f modelView) {
        if (output == null) return modelView;
        modelView.translate(-output.region.left(), -output.region.top(), 0);
        return modelView;
    }

    public static boolean applyRegionScissor(ScreenRectangle rectangle, RenderPass pass) {
        if (output == null) return false;
        var clipped = output.region.intersection(rectangle);
        if (clipped == null) pass.enableScissor(0, 0, 0, 0);
        else {
            float sx = (float) output.target.width / output.region.width();
            float sy = (float) output.target.height / output.region.height();
            int left = Math.round((clipped.left() - output.region.left()) * sx);
            int right = Math.round((clipped.right() - output.region.left()) * sx);
            int top = Math.round((clipped.top() - output.region.top()) * sy);
            int bottom = Math.round((clipped.bottom() - output.region.top()) * sy);
            pass.enableScissor(left, output.target.height - bottom, right - left, bottom - top);
        }
        return true;
    }

    @SuppressWarnings("DataFlowIssue")
    private void draw(TextureTarget target) {
        RenderSystem.assertOnRenderThread();
        var minecraft = Minecraft.getInstance();
        var projection = RenderSystem.getProjectionMatrixBuffer();
        var projectionType = RenderSystem.getProjectionType();
        var fog = RenderSystem.getShaderFog();
        var lights = RenderSystem.getShaderLights();
        var globals = RenderSystem.getGlobalSettingsUniform();
        var scissor = RenderSystem.getScissorStateForRenderTypeDraws();
        var clip = scissor.enabled() ? new ScreenRectangle(scissor.x(), scissor.y(), scissor.width(), scissor.height()) : null;
        try {
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(Objects.requireNonNull(target.getColorTexture()), GuiRenderer.CLEAR_COLOR, Objects.requireNonNull(target.getDepthTexture()), 1.0);
            this.globals.update(target.width, target.height, minecraft.options.glintStrength().get(),
                    minecraft.level == null ? 0L : minecraft.level.getGameTime(), minecraft.getDeltaTracker(),
                    minecraft.options.getMenuBackgroundBlurriness(), minecraft.gameRenderer.getMainCamera(), minecraft.options.textureFiltering().get() == TextureFilteringMethod.RGSS);
            RenderSystem.setShaderFog(this.noFog);
            minecraft.gameRenderer.getLighting().setupFor(Lighting.Entry.ITEMS_3D);
            RenderSystem.disableScissorForRenderTypeDraws();
            this.renderer.render(this.noFog);
            this.renderer.incrementFrameNumber();
        } finally {
            RenderSystem.setProjectionMatrix(projection, projectionType);
            RenderSystem.setShaderFog(fog);
            RenderSystem.setShaderLights(lights);
            RenderSystem.setGlobalSettingsUniform(globals);
            if (clip == null) scissor.disable();
            else scissor.enable(clip.left(), clip.top(), clip.width(), clip.height());
        }
    }

    public static RenderTarget renderTargetOr(RenderTarget original) {
        return output != null ? output.target : original;
    }

    public static int widthOr(int original) {
        return output == null ? original : output.region.width() * output.guiScale;
    }

    public static int heightOr(int original) {
        return output == null ? original : output.region.height() * output.guiScale;
    }

    @Override
    public void close() {
        this.renderer.close();
        this.globals.close();
    }

    @NullMarked
    public interface Factory {
        GuiRenderState borderlessTooltip$mainGuiState();

        TooltipRenderer borderlessTooltip$createTooltipRenderer();
    }

    private record Output(TextureTarget target, ScreenRectangle region, int guiScale) {}
}
