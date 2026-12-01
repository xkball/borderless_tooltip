package com.xkball.tooltip;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.util.Util;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@NullMarked
public final class TooltipWindows {
    private static final List<Popup> POPUPS = new ArrayList<>();
    private static final long IDLE_TIMEOUT_MS = 5000;
    private static boolean unavailable;
    private static int used;

    private TooltipWindows() {}

    public static boolean enabled() {
        return !unavailable && BorderlessTooltip.BORDERLESS_TOOLTIPS.getAsBoolean() && Minecraft.getInstance().getWindow().isFocused() && GLFW.glfwGetPlatform() != GLFW.GLFW_PLATFORM_WAYLAND;
    }

    public static @Nullable GuiRenderState capture(ScreenRectangle bounds) {
        var window = Minecraft.getInstance().getWindow();
        int scale = window.getGuiScale();
        int limit = RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize();
        if (bounds.width() > limit / scale || bounds.height() > limit / scale) return null;
        double sx = (double) scale * window.getScreenWidth() / window.getWidth();
        double sy = (double) scale * window.getScreenHeight() / window.getHeight();
        int left = (int) Math.round(bounds.left() * sx);
        int top = (int) Math.round(bounds.top() * sy);
        var placement = new ScreenRectangle(window.getX() + left, window.getY() + top,
                Math.max(1, (int) Math.round(bounds.right() * sx) - left), Math.max(1, (int) Math.round(bounds.bottom() * sy) - top));
        if (used == POPUPS.size()) {
            var popup = Popup.create(window, placement);
            if (popup == null) {
                unavailable = true;
                return null;
            }
            POPUPS.add(popup);
        }
        var popup = POPUPS.get(used);
        if (!popup.prepare(placement, limit)) return null;
        used++;
        popup.bounds = bounds;
        popup.scale = scale;
        return popup.renderer.renderState();
    }

    static void renderFrame() {
        for (int i = 0; i < used; i++) POPUPS.get(i).draw();
    }

    static void afterSubmit() {
        for (int i = 0; i < used; i++) POPUPS.get(i).surface.afterSubmit();
        for (int i = POPUPS.size() - 1; i >= used; i--) {
            var popup = POPUPS.get(i);
            popup.hide();
            if (Util.getMillis() - popup.lastUsed >= IDLE_TIMEOUT_MS) POPUPS.remove(i).close();
        }
        used = 0;
    }

    public static void close() {
        for (var popup : POPUPS) popup.close();
        POPUPS.clear();
        used = 0;
    }

    private static final class Popup implements AutoCloseable {
        private final long handle;
        private final PopupSurface surface;
        private final TooltipRenderer renderer;
        private @Nullable TextureTarget texture;
        private ScreenRectangle placement;
        private ScreenRectangle bounds = ScreenRectangle.empty();
        private int scale;
        private long lastUsed;
        private boolean visible;

        private Popup(long handle, ScreenRectangle placement, PopupSurface surface) {
            this.handle = handle;
            this.placement = placement;
            this.surface = surface;
            this.renderer = TooltipRenderer.create();
        }

        private static @Nullable Popup create(Window parent, ScreenRectangle placement) {
            long main = parent.handle();
            boolean vulkan = GLFW.glfwGetWindowAttrib(main, GLFW.GLFW_CLIENT_API) == GLFW.GLFW_NO_API;
            GLFW.glfwDefaultWindowHints();
            long handle;
            try {
                GLFW.glfwWindowHint(GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
                GLFW.glfwWindowHint(GLFW.GLFW_RESIZABLE, GLFW.GLFW_FALSE);
                GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
                GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
                GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
                GLFW.glfwWindowHint(GLFW.GLFW_FLOATING, GLFW.GLFW_TRUE);
                GLFW.glfwWindowHint(GLFW.GLFW_TRANSPARENT_FRAMEBUFFER, GLFW.GLFW_TRUE);
                GLFW.glfwWindowHint(GLFW.GLFW_MOUSE_PASSTHROUGH, GLFW.GLFW_TRUE);
                if (vulkan) GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_NO_API);
                else setContextHints(main);
                handle = GLFW.glfwCreateWindow(placement.width(), placement.height(), "Borderless Tooltip", 0L, vulkan ? 0L : main);
            } finally {
                GLFW.glfwDefaultWindowHints();
            }
            if (handle == 0L) {
                BorderlessTooltip.LOGGER.warn("Could not create a GLFW tooltip window");
                return null;
            }
            GLFW.glfwSetWindowPos(handle, placement.left(), placement.top());
            PopupSurface surface;
            try {
                surface = vulkan ? new VulkanPopupSurface(handle) : new GlPopupSurface(handle);
            } catch (RuntimeException failure) {
                GLFW.glfwDestroyWindow(handle);
                BorderlessTooltip.LOGGER.warn("Could not create the tooltip surface", failure);
                return null;
            }
            try {
                return new Popup(handle, placement, surface);
            } catch (RuntimeException | Error failure) {
                surface.close();
                GLFW.glfwDestroyWindow(handle);
                throw failure;
            }
        }

        private static void setContextHints(long main) {
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, GLFW.glfwGetWindowAttrib(main, GLFW.GLFW_CONTEXT_VERSION_MAJOR));
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, GLFW.glfwGetWindowAttrib(main, GLFW.GLFW_CONTEXT_VERSION_MINOR));
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.glfwGetWindowAttrib(main, GLFW.GLFW_OPENGL_PROFILE));
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.glfwGetWindowAttrib(main, GLFW.GLFW_OPENGL_FORWARD_COMPAT));
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_CREATION_API, GLFW.glfwGetWindowAttrib(main, GLFW.GLFW_CONTEXT_CREATION_API));
        }

        private boolean prepare(ScreenRectangle placement, int limit) {
            this.lastUsed = Util.getMillis();
            if (this.placement.width() != placement.width() || this.placement.height() != placement.height()) GLFW.glfwSetWindowSize(this.handle, placement.width(), placement.height());
            if (!this.placement.position().equals(placement.position())) GLFW.glfwSetWindowPos(this.handle, placement.left(), placement.top());
            this.placement = placement;
            if (!this.visible) {
                GLFW.glfwShowWindow(this.handle);
                this.visible = true;
            }
            try (var stack = MemoryStack.stackPush()) {
                var w = stack.mallocInt(1);
                var h = stack.mallocInt(1);
                GLFW.glfwGetFramebufferSize(this.handle, w, h);
                int width = w.get(0);
                int height = h.get(0);
                if (width <= 0 || height <= 0 || width > limit || height > limit) return false;
                if (this.texture == null) this.texture = new TextureTarget("Borderless Tooltip", width, height, true, GpuFormat.RGBA8_UNORM);
                else if (this.texture.width != width || this.texture.height != height) this.texture.resize(width, height);
                return this.surface.acquire(width, height);
            }
        }

        private void draw() {
            var target = Objects.requireNonNull(this.texture);
            this.renderer.render(target, this.scale, this.bounds);
            this.surface.blit(target);
        }

        private void hide() {
            if (this.visible) {
                GLFW.glfwHideWindow(this.handle);
                this.visible = false;
            }
        }

        @Override
        public void close() {
            this.surface.close();
            this.renderer.close();
            if (this.texture != null) this.texture.destroyBuffers();
            GLFW.glfwDestroyWindow(this.handle);
        }
    }
}
