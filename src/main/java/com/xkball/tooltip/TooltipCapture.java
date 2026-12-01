package com.xkball.tooltip;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface TooltipCapture {
    void borderlessTooltip$captureBackground(int x, int y, int width, int height);
}
