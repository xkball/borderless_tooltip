package com.xkball.tooltip.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vulkan.VulkanGpuSurface;
import com.xkball.tooltip.VulkanPopupSurface;
import org.jspecify.annotations.NullMarked;
import org.lwjgl.vulkan.KHRSurface;
import org.lwjgl.vulkan.VkSurfaceCapabilitiesKHR;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(VulkanGpuSurface.class)
@NullMarked
abstract class VulkanTooltipSurfaceMixin {
    @ModifyArg(method = "configure", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;compositeAlpha(I)Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;"), index = 0)
    private int borderlessTooltip$compositeAlpha(int original, @Local(name = "surfaceCapabilities") VkSurfaceCapabilitiesKHR surfaceCapabilities) {
        if (!VulkanPopupSurface.TRANSPARENT.isBound()) return original;
        int modes = surfaceCapabilities.supportedCompositeAlpha();
        if ((modes & KHRSurface.VK_COMPOSITE_ALPHA_PRE_MULTIPLIED_BIT_KHR) != 0) return KHRSurface.VK_COMPOSITE_ALPHA_PRE_MULTIPLIED_BIT_KHR;
        if ((modes & KHRSurface.VK_COMPOSITE_ALPHA_INHERIT_BIT_KHR) != 0) return KHRSurface.VK_COMPOSITE_ALPHA_INHERIT_BIT_KHR;
        return original;
    }
}
