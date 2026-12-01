package com.xkball.tooltip;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface TooltipCapture {
    ScopedValue<ScreenRectangle> SCISSOR_BOUNDS = ScopedValue.newInstance();

    void borderlessTooltip$captureBackground(int x, int y, int width, int height);
}
