package com.xkball.tooltip;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.GpuSurface;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.SurfaceException;
import org.jspecify.annotations.NullMarked;

import java.util.Objects;

@NullMarked
public final class VulkanPopupSurface implements PopupSurface {
    public static final ScopedValue<Boolean> TRANSPARENT = ScopedValue.newInstance();
    private final GpuSurface surface;
    private final GpuSurface.PresentMode mode;
    private boolean reconfigure = true;
    private int width;
    private int height;

    VulkanPopupSurface(long window) {
        this.surface = RenderSystem.getDevice().createSurface(window);
        this.mode = GpuSurface.PresentMode.getSupportedVsyncMode(this.surface.supportedPresentModes(), false);
    }

    @Override
    public boolean acquire(int width, int height) {
        try {
            if (this.reconfigure || this.width != width || this.height != height || this.surface.isSuboptimal()) {
                ScopedValue.where(TRANSPARENT, true).call(() -> {
                    this.surface.configure(new GpuSurface.Configuration(width, height, this.mode));
                    return null;
                });
                this.width = width;
                this.height = height;
                this.reconfigure = false;
            }
            this.surface.acquireNextTexture();
            return true;
        } catch (SurfaceException failure) {
            this.reconfigure = true;
            BorderlessTooltip.LOGGER.debug("Could not acquire the tooltip surface", failure);
            return false;
        }
    }

    @Override
    public void blit(TextureTarget target) {
        this.surface.blitFromTexture(RenderSystem.getDevice().createCommandEncoder(), Objects.requireNonNull(target.getColorTextureView()));
    }

    @Override
    public void afterSubmit() {
        this.surface.present();
    }

    @Override
    public void close() {
        this.surface.close();
    }
}
