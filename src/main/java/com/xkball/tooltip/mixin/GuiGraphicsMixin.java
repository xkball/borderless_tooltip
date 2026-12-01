package com.xkball.tooltip.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xkball.tooltip.TooltipCapture;
import com.xkball.tooltip.TooltipRenderer;
import com.xkball.tooltip.TooltipWindows;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;
import org.joml.Vector2ic;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(GuiGraphics.class)
@NullMarked
abstract class GuiGraphicsMixin implements TooltipCapture {

    @Shadow @Final private Minecraft minecraft;
    @Mutable @Shadow @Final private GuiRenderState guiRenderState;
    @Shadow @Final private Matrix3x2fStack pose;
    @Unique private boolean borderlessTooltip$measureBackground;

    @Unique
    private boolean borderlessTooltip$canDetach() {
        return this.guiRenderState == ((TooltipRenderer.Factory) this.minecraft.gameRenderer).borderlessTooltip$mainGuiState() && TooltipWindows.enabled();
    }

    @WrapMethod(method = "renderTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;Lnet/minecraft/world/item/ItemStack;)V")
    private void borderlessTooltip$tooltip(Font font, List<ClientTooltipComponent> lines, int xo, int yo, ClientTooltipPositioner positioner, @Nullable Identifier style, ItemStack tooltipStack, Operation<Void> original) {
        var state = this.guiRenderState;
        boolean measuring = this.borderlessTooltip$measureBackground;
        try {
            original.call(font, lines, xo, yo, positioner, style, tooltipStack);
        } finally {
            this.guiRenderState = state;
            this.borderlessTooltip$measureBackground = measuring;
        }
    }

    @WrapOperation(method = "renderTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;positionTooltip(IIIIII)Lorg/joml/Vector2ic;"))
    private Vector2ic borderlessTooltip$position(ClientTooltipPositioner positioner, int width, int height, int x, int y, int tooltipWidth, int tooltipHeight, Operation<Vector2ic> original) {
        if (positioner == DefaultTooltipPositioner.INSTANCE && this.borderlessTooltip$canDetach()) {
            width = Integer.MAX_VALUE;
            height = Integer.MAX_VALUE;
        }
        return original.call(positioner, width, height, x, y, tooltipWidth, tooltipHeight);
    }

    @Inject(method = "renderTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/TooltipRenderUtil;renderTooltipBackground(Lnet/minecraft/client/gui/GuiGraphics;IIIILnet/minecraft/resources/Identifier;)V"))
    private void borderlessTooltip$measureBackground(CallbackInfo ci) {
        this.borderlessTooltip$measureBackground = this.borderlessTooltip$canDetach();
    }

    @Override
    public void borderlessTooltip$captureBackground(int x, int y, int width, int height) {
        if (!this.borderlessTooltip$measureBackground) return;
        this.borderlessTooltip$measureBackground = false;
        var bounds = this.borderlessTooltip$backgroundBounds(x, y, width, height);
        if (bounds.width() <= 0 || bounds.height() <= 0) return;
        var window = this.minecraft.getWindow();
        int scale = window.getGuiScale();
        if (bounds.left() >= 0 && bounds.top() >= 0 && (long) bounds.right() * scale <= window.getWidth() && (long) bounds.bottom() * scale <= window.getHeight()) return;
        var state = TooltipWindows.capture(bounds);
        if (state != null) {
            this.guiRenderState = state;
        } else {
            int left = Math.clamp(bounds.left(), 0, Math.max(0, window.getGuiScaledWidth() - bounds.width()));
            int top = Math.clamp(bounds.top(), 0, Math.max(0, window.getGuiScaledHeight() - bounds.height()));
            this.pose.translateLocal(left - bounds.left(), top - bounds.top());
        }
    }

    @Unique
    private ScreenRectangle borderlessTooltip$backgroundBounds(int x, int y, int width, int height) {
        double cx = x + width * 0.5;
        double cy = y + height * 0.5;
        double centerX = this.pose.m00() * cx + this.pose.m10() * cy + this.pose.m20();
        double centerY = this.pose.m01() * cx + this.pose.m11() * cy + this.pose.m21();
        double halfWidth = (Math.abs(this.pose.m00()) * (double) width + Math.abs(this.pose.m10()) * (double) height) * 0.5;
        double halfHeight = (Math.abs(this.pose.m01()) * (double) width + Math.abs(this.pose.m11()) * (double) height) * 0.5;
        int left = Mth.floor(centerX - halfWidth);
        int top = Mth.floor(centerY - halfHeight);
        return new ScreenRectangle(left, top, Mth.ceil(centerX + halfWidth) - left, Mth.ceil(centerY + halfHeight) - top);
    }
}
