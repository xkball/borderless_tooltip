package com.xkball.tooltip;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.neoforged.neoforge.client.blaze3d.validation.ValidationGpuTexture;
import org.jspecify.annotations.NullMarked;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;

import java.util.Objects;

@NullMarked
final class GlPopupSurface {
    private final long window;
    private final long mainWindow;
    private final GLCapabilities mainCapabilities;
    private final GLCapabilities capabilities;
    private final int readFramebuffer;

    GlPopupSurface(long window) {
        this.window = window;
        this.mainWindow = GLFW.glfwGetCurrentContext();
        this.mainCapabilities = GL.getCapabilities();
        GLFW.glfwMakeContextCurrent(this.window);
        try {
            this.capabilities = GL.createCapabilities();
            this.readFramebuffer = GL33C.glGenFramebuffers();
            GLFW.glfwSwapInterval(0);
        } finally {
            this.restoreMainContext();
        }
    }

    void blit(TextureTarget target) {
        var color = Objects.requireNonNull(target.getColorTexture());
        int texture = ((GlTexture) (color instanceof ValidationGpuTexture wrapper ? wrapper.getRealTexture() : color)).glId();
        long ready = fence();
        GLFW.glfwMakeContextCurrent(this.window);
        GL.setCapabilities(this.capabilities);
        long copied;
        try {
            await(ready);
            GL33C.glBindFramebuffer(GL33C.GL_READ_FRAMEBUFFER, this.readFramebuffer);
            GL33C.glFramebufferTexture2D(GL33C.GL_READ_FRAMEBUFFER, GL33C.GL_COLOR_ATTACHMENT0, GL33C.GL_TEXTURE_2D, texture, 0);
            GL33C.glBlitFramebuffer(0, 0, target.width, target.height, 0, 0, target.width, target.height, GL33C.GL_COLOR_BUFFER_BIT, GL33C.GL_NEAREST);
            copied = fence();
            GLFW.glfwSwapBuffers(this.window);
        } finally {
            this.restoreMainContext();
        }
        await(copied);
    }

    private void restoreMainContext() {
        GLFW.glfwMakeContextCurrent(this.mainWindow);
        GL.setCapabilities(this.mainCapabilities);
    }

    private static long fence() {
        long fence = GL33C.glFenceSync(GL33C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
        GL33C.glFlush();
        return fence;
    }

    private static void await(long fence) {
        GL33C.glWaitSync(fence, 0, GL33C.GL_TIMEOUT_IGNORED);
        GL33C.glDeleteSync(fence);
    }
}
