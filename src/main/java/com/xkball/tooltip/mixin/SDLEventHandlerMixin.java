package com.xkball.tooltip.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.SDLEventHandler;
import com.xkball.tooltip.TooltipWindows;
import org.jspecify.annotations.NullMarked;
import org.lwjgl.sdl.SDL_Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SDLEventHandler.class)
@NullMarked
abstract class SDLEventHandlerMixin {
    @WrapOperation(method = "pollEvents", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLEvents;SDL_PollEvent(Lorg/lwjgl/sdl/SDL_Event;)Z"))
    private boolean borderlessTooltip$pollEvent(SDL_Event event, Operation<Boolean> poll) {
        while (poll.call(event)) {
            if (!TooltipWindows.owns(event)) return true;
        }
        return false;
    }
}
