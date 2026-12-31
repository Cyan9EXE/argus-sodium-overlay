package dev.argusoverlay.fabric;

import dev.argusoverlay.core.ArgusOverlayConfig;
import dev.argusoverlay.core.ArgusOverlayCore;
import dev.argusoverlay.core.SodiumConfigSync;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.StorageEventHandler;
import net.caffeinemc.mods.sodium.api.config.option.ControlValueFormatter;
import net.caffeinemc.mods.sodium.api.config.structure.BooleanOptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.IntegerOptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionPageBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.function.Consumer;
import java.util.function.Supplier;

public final class ArgusSodiumConfig implements ConfigEntryPoint {
    private static final StorageEventHandler SAVE_HANDLER = ArgusOverlayCore::saveConfig;

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        ArgusOverlayCore.init(FabricLoader.getInstance().getConfigDir());
        ArgusOverlayConfig cfg = ArgusOverlayCore.config();

        OptionPageBuilder page = builder.createOptionPage()
                .setName(Component.translatable("argusoverlay.page.title"))
                .addOptionGroup(builder.createOptionGroup()
                        .setName(Component.translatable("argusoverlay.group.general"))
                        .addOption(boolOpt(builder, "enabled", "argusoverlay.option.enabled", "argusoverlay.option.enabled.tooltip",
                                true, v -> cfg.enabled = v, () -> cfg.enabled))
                        .addOption(builder.createExternalButtonOption(id("open_editor"))
                                .setName(Component.translatable("argusoverlay.option.open_editor"))
                                .setTooltip(Component.translatable("argusoverlay.option.open_editor.tooltip"))
                                .setScreenConsumer(parent -> {
                                    SodiumConfigSync.flushPendingBeforeEditor();
                                    SodiumExtraBridge.setScreen(Minecraft.getInstance(), new ArgusHudEditorScreen(parent));
                                }))
                        .addOption(builder.createEnumOption(id("style"), ArgusOverlayConfig.OverlayStyle.class)
                                .setName(Component.translatable("argusoverlay.option.style"))
                                .setTooltip(Component.translatable("argusoverlay.option.style.tooltip"))
                                .setElementNameProvider(e -> Component.translatable(e.getTranslationKey()))
                                .setDefaultValue(ArgusOverlayConfig.OverlayStyle.ARGUS_COMPACT)
                                .setBinding(v -> cfg.style = v, () -> cfg.style)
                                .setStorageHandler(SAVE_HANDLER))
                        .addOption(boolOpt(builder, "show_sparklines", "argusoverlay.option.show_sparklines", "argusoverlay.option.show_sparklines.tooltip",
                                true, v -> cfg.showSparklines = v, () -> cfg.showSparklines))
                        .addOption(boolOpt(builder, "show_card_bg", "argusoverlay.option.show_card_bg", "argusoverlay.option.show_card_bg.tooltip",
                                true, v -> cfg.showCardBackground = v, () -> cfg.showCardBackground))
                        .addOption(intOpt(builder, "bg_opacity", "argusoverlay.option.bg_opacity", "argusoverlay.option.bg_opacity.tooltip",
                                0, 100, 5, 72, v -> Component.literal(v + "%"),
                                v -> cfg.backgroundOpacityPercent = v, () -> cfg.backgroundOpacityPercent))
                        .addOption(boolOpt(builder, "colored_text", "argusoverlay.option.colored_text", "argusoverlay.option.colored_text.tooltip",
                                true, v -> cfg.coloredText = v, () -> cfg.coloredText))
                        .addOption(boolOpt(builder, "hide_in_f3", "argusoverlay.option.hide_in_f3", "argusoverlay.option.hide_in_f3.tooltip",
                                true, v -> cfg.hideInF3 = v, () -> cfg.hideInF3))
                        .addOption(intOpt(builder, "refresh_interval", "argusoverlay.option.refresh_interval", "argusoverlay.option.refresh_interval.tooltip",
                                250, 5000, 250, 1000, v -> Component.literal(v + " ms"),
                                v -> cfg.refreshIntervalMs = v, () -> cfg.refreshIntervalMs)))
                .addOptionGroup(builder.createOptionGroup()
                        .setName(Component.translatable("argusoverlay.group.layout"))
                        .addOption(builder.createEnumOption(id("position_mode"), ArgusOverlayConfig.PositionMode.class)
                                .setName(Component.translatable("argusoverlay.option.position_mode"))
                                .setTooltip(Component.translatable("argusoverlay.option.position_mode.tooltip"))
                                .setElementNameProvider(e -> Component.translatable(e.getTranslationKey()))
                                .setDefaultValue(ArgusOverlayConfig.PositionMode.FOLLOW_SODIUM_EXTRA)
                                .setBinding(v -> cfg.positionMode = v, () -> cfg.positionMode)
                                .setStorageHandler(SAVE_HANDLER))
                        .addOption(builder.createEnumOption(id("anchor"), ArgusOverlayConfig.AnchorCorner.class)
                                .setName(Component.translatable("argusoverlay.option.anchor"))
                                .setTooltip(Component.translatable("argusoverlay.option.anchor.tooltip"))
                                .setElementNameProvider(e -> Component.translatable(e.getTranslationKey()))
                                .setDefaultValue(ArgusOverlayConfig.AnchorCorner.BOTTOM_LEFT)
                                .setBinding(v -> cfg.anchor = v, () -> cfg.anchor)
                                .setStorageHandler(SAVE_HANDLER))
                        .addOption(intOpt(builder, "font_scale", "argusoverlay.option.font_scale", "argusoverlay.option.font_scale.tooltip",
                                50, 300, 5, 100, v -> Component.literal(v + "%"),
                                v -> cfg.fontScalePercent = v, () -> cfg.fontScalePercent))
                        .addOption(intOpt(builder, "offset_x", "argusoverlay.option.offset_x", "argusoverlay.option.offset_x.tooltip",
                                0, 3840, 1, 4, v -> Component.literal(v + " px"),
                                v -> cfg.offsetX = v, () -> clamp(cfg.offsetX, 0, 3840)))
                        .addOption(intOpt(builder, "offset_y", "argusoverlay.option.offset_y", "argusoverlay.option.offset_y.tooltip",
                                0, 2160, 1, 4, v -> Component.literal(v + " px"),
                                v -> cfg.offsetY = v, () -> clamp(cfg.offsetY, 0, 2160))))
                .addOptionGroup(builder.createOptionGroup()
                        .setName(Component.translatable("argusoverlay.group.metrics_default"))
                        .addOption(boolOpt(builder, "show_cpu_usage", "argusoverlay.option.show_cpu_usage", null, true, v -> cfg.showCpuUsage = v, () -> cfg.showCpuUsage))
                        .addOption(boolOpt(builder, "show_cpu_temp", "argusoverlay.option.show_cpu_temp", null, true, v -> cfg.showCpuTemp = v, () -> cfg.showCpuTemp))
                        .addOption(boolOpt(builder, "show_mem_used", "argusoverlay.option.show_mem_used", null, true, v -> cfg.showMemoryUsed = v, () -> cfg.showMemoryUsed))
                        .addOption(boolOpt(builder, "show_gpu_usage", "argusoverlay.option.show_gpu_usage", null, true, v -> cfg.showGpuUsage = v, () -> cfg.showGpuUsage))
                        .addOption(boolOpt(builder, "show_vram_usage", "argusoverlay.option.show_vram_usage", null, true, v -> cfg.showVramUsage = v, () -> cfg.showVramUsage))
                        .addOption(boolOpt(builder, "show_gpu_clock", "argusoverlay.option.show_gpu_clock", null, true, v -> cfg.showGpuClock = v, () -> cfg.showGpuClock))
                        .addOption(boolOpt(builder, "show_gpu_power", "argusoverlay.option.show_gpu_power", null, true, v -> cfg.showGpuPower = v, () -> cfg.showGpuPower)))
                .addOptionGroup(builder.createOptionGroup()
                        .setName(Component.translatable("argusoverlay.group.metrics_extra"))
                        .addOption(boolOpt(builder, "show_gpu_temp", "argusoverlay.option.show_gpu_temp", null, false, v -> cfg.showGpuTemp = v, () -> cfg.showGpuTemp))
                        .addOption(boolOpt(builder, "show_cpu_clock", "argusoverlay.option.show_cpu_clock", null, false, v -> cfg.showCpuClock = v, () -> cfg.showCpuClock))
                        .addOption(boolOpt(builder, "show_cpu_power", "argusoverlay.option.show_cpu_power", null, false, v -> cfg.showCpuPower = v, () -> cfg.showCpuPower))
                        .addOption(boolOpt(builder, "show_mem_temp", "argusoverlay.option.show_mem_temp", null, false, v -> cfg.showMemoryTemp = v, () -> cfg.showMemoryTemp))
                        .addOption(boolOpt(builder, "show_disk_temp", "argusoverlay.option.show_disk_temp", null, false, v -> cfg.showDiskTemp = v, () -> cfg.showDiskTemp)));

        builder.registerOwnModOptions()
                .setName("Argus Overlay")
                .setNonTintedIcon(Identifier.fromNamespaceAndPath(ArgusOverlayCore.MOD_ID, "textures/icon.png"))
                .addPage(page);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ArgusOverlayCore.MOD_ID, path);
    }

    private static BooleanOptionBuilder boolOpt(
            ConfigBuilder builder, String path, String nameKey, String tooltipKey,
            boolean defaultValue, Consumer<Boolean> setter, Supplier<Boolean> getter
    ) {
        return builder.createBooleanOption(id(path))
                .setName(Component.translatable(nameKey))
                .setTooltip(Component.translatable(tooltipKey != null ? tooltipKey : nameKey))
                .setDefaultValue(defaultValue)
                .setBinding(setter, getter)
                .setStorageHandler(SAVE_HANDLER);
    }

    private static IntegerOptionBuilder intOpt(
            ConfigBuilder builder, String path, String nameKey, String tooltipKey,
            int min, int max, int step, int defaultValue,
            ControlValueFormatter formatter,
            Consumer<Integer> setter, Supplier<Integer> getter
    ) {
        return builder.createIntegerOption(id(path))
                .setName(Component.translatable(nameKey))
                .setTooltip(Component.translatable(tooltipKey))
                .setRange(min, max, step)
                .setDefaultValue(defaultValue)
                .setValueFormatter(formatter)
                .setBinding(setter, getter)
                .setStorageHandler(SAVE_HANDLER);
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
