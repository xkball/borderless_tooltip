package com.xkball.tooltip.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.xkball.tooltip.TooltipCapture;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jspecify.annotations.NullMarked;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.gui.GuiGraphicsExtractor$ScissorStack")
@NullMarked
abstract class ScissorStackMixin {
    @ModifyExpressionValue(method = "push", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor$ScissorStack;screenSize:Lnet/minecraft/client/gui/navigation/ScreenRectangle;"))
    private ScreenRectangle borderlessTooltip$tooltipBounds(ScreenRectangle original) {
        return TooltipCapture.SCISSOR_BOUNDS.orElse(original);
    }
}
