package com.xkball.tooltip;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuSurface;
import com.mojang.renderpearl.api.device.SurfaceException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.util.Util;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_Event;
import org.lwjgl.system.MemoryStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@NullMarked
public final class TooltipWindows {
    public static final ScopedValue<Boolean> TRANSPARENT_SURFACE = ScopedValue.newInstance();

    private static final List<Popup> POPUPS = new ArrayList<>();
    private static final long IDLE_TIMEOUT_MS = 5000;
    private static boolean unavailable;
    private static int used;

    private TooltipWindows() {}

    public static boolean enabled() {
        return !unavailable && BorderlessTooltip.BORDERLESS_TOOLTIPS.getAsBoolean() && Minecraft.getInstance().getWindow().isFocused();
    }

    public static @Nullable GuiRenderState capture(ScreenRectangle bounds) {
        var window = Minecraft.getInstance().getWindow();
        int scale = window.getGuiScale();
        int limit = RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize();
        if (bounds.width() > limit / scale || bounds.height() > limit / scale) return null;
        float units = scale / window.getPixelDensity();
        var placement = new ScreenRectangle(Math.round(bounds.left() * units), Math.round(bounds.top() * units),
                Math.max(1, Math.round(bounds.width() * units)), Math.max(1, Math.round(bounds.height() * units)));
        if (used == POPUPS.size()) {
            var popup = Popup.create(window, placement);
            if (popup == null) {
                unavailable = true;
                return null;
            }
            POPUPS.add(popup);
        }
        var popup = POPUPS.get(used);
        if (!popup.prepare(placement)) return null;
        used++;
        popup.bounds = bounds;
        popup.scale = scale;
        return popup.renderer.renderState();
    }

    public static void renderFrame() {
        for (int i = 0; i < used; i++) POPUPS.get(i).draw();
    }

    public static void afterSubmit() {
        for (int i = 0; i < used; i++) {
            var popup = POPUPS.get(i);
            if (popup.vulkan) popup.surface.present();
        }
        for (int i = POPUPS.size() - 1; i >= used; i--) {
            var popup = POPUPS.get(i);
            popup.hide();
            if (Util.getMillis() - popup.lastUsed >= IDLE_TIMEOUT_MS) POPUPS.remove(i).close();
        }
        used = 0;
    }

    public static boolean owns(SDL_Event event) {
        if (POPUPS.isEmpty()) return false;
        long handle = SDLEvents.SDL_GetWindowFromEvent(event);
        for (var popup : POPUPS) if (popup.handle == handle) return true;
        return false;
    }

    public static void close() {
        for (var popup : POPUPS) popup.close();
        POPUPS.clear();
        used = 0;
    }

    @NullMarked
    private static final class Popup implements AutoCloseable {
        private final long handle;
        private final boolean vulkan;
        private final GpuSurface surface;
        private final TooltipRenderer renderer;
        private final GpuSurface.PresentMode presentMode;
        private @Nullable TextureTarget texture;
        private ScreenRectangle bounds = ScreenRectangle.empty();
        private ScreenRectangle placement;
        private int scale;
        private long lastUsed;
        private boolean visible;
        private boolean configure = true;

        private Popup(long handle, ScreenRectangle placement, boolean vulkan, GpuSurface surface) {
            this.handle = handle;
            this.placement = placement;
            this.vulkan = vulkan;
            this.surface = surface;
            this.presentMode = GpuSurface.PresentMode.getSupportedVsyncMode(this.surface.supportedPresentModes(), false);
            this.renderer = TooltipRenderer.create();
        }

        private static @Nullable Popup create(Window parent, ScreenRectangle placement) {
            long flags = SDLVideo.SDL_WINDOW_TOOLTIP | SDLVideo.SDL_WINDOW_NOT_FOCUSABLE | SDLVideo.SDL_WINDOW_TRANSPARENT | SDLVideo.SDL_WINDOW_HIGH_PIXEL_DENSITY | SDLVideo.SDL_WINDOW_HIDDEN;
            long graphicsFlags = SDLVideo.SDL_GetWindowFlags(parent.handle()) & (SDLVideo.SDL_WINDOW_VULKAN | SDLVideo.SDL_WINDOW_OPENGL);
            flags |= graphicsFlags;
            long handle = SDLVideo.SDL_CreatePopupWindow(parent.handle(), placement.left(), placement.top(), placement.width(), placement.height(), flags);
            if (handle == 0) {
                BorderlessTooltip.LOGGER.warn("Could not create tooltip window: {}", SDLError.SDL_GetError());
                return null;
            }
            GpuSurface surface;
            try {
                surface = RenderSystem.getDevice().createSurface(handle, parent::isIconified);
            } catch (RuntimeException failure) {
                SDLVideo.SDL_DestroyWindow(handle);
                BorderlessTooltip.LOGGER.warn("Could not create tooltip surface", failure);
                return null;
            }
            try {
                return new Popup(handle, placement, (graphicsFlags & SDLVideo.SDL_WINDOW_VULKAN) != 0, surface);
            } catch (RuntimeException | Error failure) {
                surface.close();
                SDLVideo.SDL_DestroyWindow(handle);
                throw failure;
            }
        }

        private boolean prepare(ScreenRectangle placement) {
            this.lastUsed = Util.getMillis();
            if (this.placement.width() != placement.width() || this.placement.height() != placement.height()) SDLVideo.SDL_SetWindowSize(this.handle, placement.width(), placement.height());
            if (!this.placement.position().equals(placement.position())) SDLVideo.SDL_SetWindowPosition(this.handle, placement.left(), placement.top());
            this.placement = placement;
            if (!this.visible) {
                SDLVideo.SDL_ShowWindow(this.handle);
                this.visible = true;
            }
            try (var stack = MemoryStack.stackPush()) {
                var w = stack.mallocInt(1);
                var h = stack.mallocInt(1);
                if (!SDLVideo.SDL_GetWindowSizeInPixels(this.handle, w, h)) return false;
                int width = w.get(0);
                int height = h.get(0);
                if (width == 0 || height == 0) return false;
                boolean resize = this.texture == null || this.texture.width != width || this.texture.height != height;
                if (resize || this.configure || this.surface.isSuboptimal()) {
                    ScopedValue.where(TRANSPARENT_SURFACE, true).call(() -> {
                        this.surface.configure(new GpuSurface.Configuration(width, height, this.presentMode));
                        return null;
                    });
                    if (this.texture == null) {
                        var main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
                        this.texture = new TextureTarget("Borderless Tooltip", width, height, GpuFormat.RGBA8_UNORM, Objects.requireNonNull(main.getDepthTexture()).getFormat());
                    } else if (resize) {
                        this.texture.resize(width, height);
                    }
                    this.configure = false;
                }
                this.surface.acquireNextTexture();
                return true;
            } catch (SurfaceException ex) {
                this.configure = true;
                BorderlessTooltip.LOGGER.debug("Tooltip surface requires reconfiguration", ex);
                return false;
            }
        }

        private void draw() {
            var target = Objects.requireNonNull(this.texture);
            this.renderer.render(target, this.scale, this.bounds);
            this.surface.blitFromTexture(RenderSystem.getDevice().createCommandEncoder(), Objects.requireNonNull(target.getColorTextureView()));
            if (!this.vulkan) this.surface.present();
        }

        private void hide() {
            if (this.visible) {
                SDLVideo.SDL_HideWindow(this.handle);
                this.visible = false;
            }
        }

        @Override
        public void close() {
            this.surface.close();
            this.renderer.close();
            if (this.texture != null) this.texture.destroyBuffers();
            SDLVideo.SDL_DestroyWindow(this.handle);
        }
    }
}
