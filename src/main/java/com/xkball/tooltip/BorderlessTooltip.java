package com.xkball.tooltip;

import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.FlipFrameEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

@NullMarked
@Mod(value = BorderlessTooltip.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = BorderlessTooltip.MODID, value = Dist.CLIENT)
public final class BorderlessTooltip {
    public static final String MODID = "borderless_tooltip";
    static final Logger LOGGER = LogUtils.getLogger();
    static final ModConfigSpec.BooleanValue BORDERLESS_TOOLTIPS;
    private static final ModConfigSpec CONFIG;

    static {
        var builder = new ModConfigSpec.Builder();
        BORDERLESS_TOOLTIPS = builder.translation(MODID + ".configuration.borderlessTooltips").define("borderlessTooltips", true);
        CONFIG = builder.build();
    }

    public BorderlessTooltip(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, CONFIG);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    private static void onRenderFrame(RenderFrameEvent.Post event) {
        TooltipWindows.renderFrame();
    }

    @SubscribeEvent
    private static void onFlipFrame(FlipFrameEvent event) {
        TooltipWindows.afterSubmit();
    }
}
