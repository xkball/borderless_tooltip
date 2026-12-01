package com.xkball.tooltip;

import com.mojang.blaze3d.pipeline.TextureTarget;
import org.jspecify.annotations.NullMarked;

@NullMarked
interface PopupSurface extends AutoCloseable {
    default boolean acquire(int width, int height) {
        return true;
    }

    void blit(TextureTarget target);

    default void afterSubmit() {}

    @Override
    default void close() {}
}
