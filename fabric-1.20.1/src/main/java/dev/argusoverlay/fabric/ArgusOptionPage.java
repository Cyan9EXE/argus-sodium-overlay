package dev.argusoverlay.fabric;

import com.google.common.collect.ImmutableList;
import dev.argusoverlay.core.ArgusOverlayConfig;
import dev.argusoverlay.core.ArgusOverlayCore;
import me.jellysquid.mods.sodium.client.gui.options.OptionGroup;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpl;
import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
import me.jellysquid.mods.sodium.client.gui.options.control.ControlValueFormatter;
import me.jellysquid.mods.sodium.client.gui.options.control.CyclingControl;
import me.jellysquid.mods.sodium.client.gui.options.control.SliderControl;
import me.jellysquid.mods.sodium.client.gui.options.control.TickBoxControl;
import me.jellysquid.mods.sodium.client.gui.options.storage.OptionStorage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

public final class ArgusOptionPage {
    private static final OptionStorage<ArgusOverlayConfig> STORAGE = new OptionStorage<>() {
        @Override
        public ArgusOverlayConfig getData() {
            return ArgusOverlayCore.config();
        }

        @Override
        public void save() {
            ArgusOverlayCore.saveConfig();
        }
    };

    private ArgusOptionPage() {
    }

    public static OptionPage create() {
        List<OptionGroup> groups = new ArrayList<>();

        // Group 1: General & Style
        groups.add(OptionGroup.createBuilder()
                .add(boolOpt("argusoverlay.option.enabled", "argusoverlay.option.enabled.tooltip",
                        (c, v) -> c.enabled = v, c -> c.enabled))
                .add(OptionImpl.createBuilder(boolean.class, STORAGE)
                        .setName(Component.translatable("argusoverlay.option.open_editor"))
                        .setTooltip(Component.translatable("argusoverlay.option.open_editor.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((c, v) -> {
                            if (v) {
                                Minecraft mc = Minecraft.getInstance();
                                Screen cur = mc.screen;
                                mc.execute(() -> mc.setScreen(new ArgusHudEditorScreen(cur)));
                            }
                        }, c -> false)
                        .build())
                .add(OptionImpl.createBuilder(ArgusOverlayConfig.OverlayStyle.class, STORAGE)
                        .setName(Component.translatable("argusoverlay.option.style"))
                        .setTooltip(Component.translatable("argusoverlay.option.style.tooltip"))
                        .setControl(opt -> new CyclingControl<>(opt, ArgusOverlayConfig.OverlayStyle.class, new Component[]{
                                Component.translatable(ArgusOverlayConfig.OverlayStyle.ARGUS_COMPACT.getTranslationKey()),
                                Component.translatable(ArgusOverlayConfig.OverlayStyle.SODIUM_TEXT.getTranslationKey())
                        }))
                        .setBinding((c, v) -> c.style = v, c -> c.style)
                        .build())
                .add(boolOpt("argusoverlay.option.show_sparklines", "argusoverlay.option.show_sparklines.tooltip",
                        (c, v) -> c.showSparklines = v, c -> c.showSparklines))
                .add(boolOpt("argusoverlay.option.show_card_bg", "argusoverlay.option.show_card_bg.tooltip",
                        (c, v) -> c.showCardBackground = v, c -> c.showCardBackground))
                .add(intOpt("argusoverlay.option.bg_opacity", "argusoverlay.option.bg_opacity.tooltip",
                        0, 100, 5, ControlValueFormatter.percentage(),
                        (c, v) -> c.backgroundOpacityPercent = v, c -> c.backgroundOpacityPercent))
                .add(boolOpt("argusoverlay.option.colored_text", "argusoverlay.option.colored_text.tooltip",
                        (c, v) -> c.coloredText = v, c -> c.coloredText))
                .add(boolOpt("argusoverlay.option.hide_in_f3", "argusoverlay.option.hide_in_f3.tooltip",
                        (c, v) -> c.hideInF3 = v, c -> c.hideInF3))
                .add(intOpt("argusoverlay.option.refresh_interval", "argusoverlay.option.refresh_interval.tooltip",
                        250, 5000, 250, v -> Component.literal(v + " ms"),
                        (c, v) -> c.refreshIntervalMs = v, c -> c.refreshIntervalMs))
                .build());

        // Group 2: Position & Font Size
        groups.add(OptionGroup.createBuilder()
                .add(OptionImpl.createBuilder(ArgusOverlayConfig.PositionMode.class, STORAGE)
                        .setName(Component.translatable("argusoverlay.option.position_mode"))
                        .setTooltip(Component.translatable("argusoverlay.option.position_mode.tooltip"))
                        .setControl(opt -> new CyclingControl<>(opt, ArgusOverlayConfig.PositionMode.class, new Component[]{
                                Component.translatable(ArgusOverlayConfig.PositionMode.FOLLOW_SODIUM_EXTRA.getTranslationKey()),
                                Component.translatable(ArgusOverlayConfig.PositionMode.CUSTOM_ANCHOR.getTranslationKey())
                        }))
                        .setBinding((c, v) -> c.positionMode = v, c -> c.positionMode)
                        .build())
                .add(OptionImpl.createBuilder(ArgusOverlayConfig.AnchorCorner.class, STORAGE)
                        .setName(Component.translatable("argusoverlay.option.anchor"))
                        .setTooltip(Component.translatable("argusoverlay.option.anchor.tooltip"))
                        .setControl(opt -> new CyclingControl<>(opt, ArgusOverlayConfig.AnchorCorner.class, new Component[]{
                                Component.translatable(ArgusOverlayConfig.AnchorCorner.TOP_LEFT.getTranslationKey()),
                                Component.translatable(ArgusOverlayConfig.AnchorCorner.TOP_RIGHT.getTranslationKey()),
                                Component.translatable(ArgusOverlayConfig.AnchorCorner.BOTTOM_LEFT.getTranslationKey()),
                                Component.translatable(ArgusOverlayConfig.AnchorCorner.BOTTOM_RIGHT.getTranslationKey())
                        }))
                        .setBinding((c, v) -> c.anchor = v, c -> c.anchor)
                        .build())
                .add(intOpt("argusoverlay.option.font_scale", "argusoverlay.option.font_scale.tooltip",
                        50, 300, 5, ControlValueFormatter.percentage(),
                        (c, v) -> c.fontScalePercent = v, c -> c.fontScalePercent))
                .add(intOpt("argusoverlay.option.offset_x", "argusoverlay.option.offset_x.tooltip",
                        0, 3840, 1, v -> Component.literal(v + " px"),
                        (c, v) -> c.offsetX = v, c -> clamp(c.offsetX, 0, 3840)))
                .add(intOpt("argusoverlay.option.offset_y", "argusoverlay.option.offset_y.tooltip",
                        0, 2160, 1, v -> Component.literal(v + " px"),
                        (c, v) -> c.offsetY = v, c -> clamp(c.offsetY, 0, 2160)))
                .build());

        // Group 3: Core 7 Sensors (Default ON)
        groups.add(OptionGroup.createBuilder()
                .add(boolOpt("argusoverlay.option.show_cpu_usage", null, (c, v) -> c.showCpuUsage = v, c -> c.showCpuUsage))
                .add(boolOpt("argusoverlay.option.show_cpu_temp", null, (c, v) -> c.showCpuTemp = v, c -> c.showCpuTemp))
                .add(boolOpt("argusoverlay.option.show_mem_used", null, (c, v) -> c.showMemoryUsed = v, c -> c.showMemoryUsed))
                .add(boolOpt("argusoverlay.option.show_gpu_usage", null, (c, v) -> c.showGpuUsage = v, c -> c.showGpuUsage))
                .add(boolOpt("argusoverlay.option.show_vram_usage", null, (c, v) -> c.showVramUsage = v, c -> c.showVramUsage))
                .add(boolOpt("argusoverlay.option.show_gpu_clock", null, (c, v) -> c.showGpuClock = v, c -> c.showGpuClock))
                .add(boolOpt("argusoverlay.option.show_gpu_power", null, (c, v) -> c.showGpuPower = v, c -> c.showGpuPower))
                .build());

        // Group 4: Extra Optional Sensors (Default OFF)
        groups.add(OptionGroup.createBuilder()
                .add(boolOpt("argusoverlay.option.show_gpu_temp", null, (c, v) -> c.showGpuTemp = v, c -> c.showGpuTemp))
                .add(boolOpt("argusoverlay.option.show_cpu_clock", null, (c, v) -> c.showCpuClock = v, c -> c.showCpuClock))
                .add(boolOpt("argusoverlay.option.show_cpu_power", null, (c, v) -> c.showCpuPower = v, c -> c.showCpuPower))
                .add(boolOpt("argusoverlay.option.show_mem_temp", null, (c, v) -> c.showMemoryTemp = v, c -> c.showMemoryTemp))
                .add(boolOpt("argusoverlay.option.show_disk_temp", null, (c, v) -> c.showDiskTemp = v, c -> c.showDiskTemp))
                .build());

        return new OptionPage(Component.translatable("argusoverlay.page.title"), ImmutableList.copyOf(groups));
    }

    private static OptionImpl<ArgusOverlayConfig, Boolean> boolOpt(
            String nameKey, String tooltipKey,
            BiConsumer<ArgusOverlayConfig, Boolean> setter,
            Function<ArgusOverlayConfig, Boolean> getter
    ) {
        OptionImpl.Builder<ArgusOverlayConfig, Boolean> b = OptionImpl.createBuilder(boolean.class, STORAGE)
                .setName(Component.translatable(nameKey))
                .setTooltip(tooltipKey != null ? Component.translatable(tooltipKey) : Component.translatable(nameKey))
                .setControl(TickBoxControl::new)
                .setBinding(setter, getter);
        return b.build();
    }

    private static OptionImpl<ArgusOverlayConfig, Integer> intOpt(
            String nameKey, String tooltipKey,
            int min, int max, int step,
            ControlValueFormatter formatter,
            BiConsumer<ArgusOverlayConfig, Integer> setter,
            Function<ArgusOverlayConfig, Integer> getter
    ) {
        return OptionImpl.createBuilder(int.class, STORAGE)
                .setName(Component.translatable(nameKey))
                .setTooltip(Component.translatable(tooltipKey))
                .setControl(opt -> new SliderControl(opt, min, max, step, formatter))
                .setBinding(setter, getter)
                .build();
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
