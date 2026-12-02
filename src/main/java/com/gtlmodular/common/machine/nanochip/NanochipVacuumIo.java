package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableItemStackHandler;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.common.config.GTLModularConfig;
import com.lowdragmc.lowdraglib.gui.texture.ColorBorderTexture;
import com.lowdragmc.lowdraglib.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ResourceTexture;
import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class NanochipVacuumIo {

    private NanochipVacuumIo() {}

    static boolean canConnectOnSide(Direction dir, Direction front) {
        return dir != null && dir == front;
    }

    static int paintingArgb(NanochipColor color) {
        return color == null ? 0xFFFFFFFF : color.paintArgb();
    }

    private static final Set<Integer> TINT_INDEX_SEEN = ConcurrentHashMap.newKeySet();

    private static final Set<Integer> DYEABLE_TINT_INDEXES = Set.of(NanochipVacuumHatchMachine.TINT_OVERLAY);

    static int tintColor(NanochipVacuumHatchMachine machine, int index) {
        if (TINT_INDEX_SEEN.add(index)) {}

        if (DYEABLE_TINT_INDEXES.contains(index)) {
            NanochipColor c = machine.color();
            if (c == null) {
                return -1;
            }
            return c.paintArgb();
        }
        return -1;
    }

    static void addColorTooltip(NanochipColor color, List<Component> tooltips) {
        if (color == null) {
            tooltips.add(
                Component.translatable("gtlmodular.nanochip.vacuum.color.unpainted")
                    .withStyle(ChatFormatting.GRAY)
            );
            return;
        }
        tooltips.add(
            Component.translatable(
                "gtlmodular.nanochip.vacuum.color.line",
                Component.literal(color.nameZh())
                    .withStyle(s -> s.withColor(color.textColor()))
            )
                .withStyle(ChatFormatting.GRAY)
        );
    }

    static String channelSummary(NanochipVacuumHatchMachine machine, NanochipVacuumNetwork net) {
        NanochipColor c = machine.color();
        return net == null || c == null ? "" : net.summary(c);
    }

    static int routeComponent(
        NanochipVacuumHatchMachine machine, NanochipAssemblyComplexMachine nac
    ) {
        if (!GTLModularConfig.isVacuumRequiresPipes()) {
            return 0;
        }
        NanochipColor c = machine.color();
        var level = machine.getLevel();
        if (nac == null || level == null) {
            return 0;
        }
        return nac.pipeGraph().componentOf(level, c, machine.getPos());
    }

    static String routingModeText(
        NanochipVacuumHatchMachine machine, NanochipAssemblyComplexMachine nac
    ) {
        if (machine.color() == null) {
            return "§7路由模式：§c未染色§7（未染色不连接、不搬运；先用螺丝刀右键或「真空传送」页染色）";
        }
        if (!GTLModularConfig.isVacuumRequiresPipes()) {
            return "§7路由模式：§a简单（颜色即线，不用铺管道）";
        }
        int comp = routeComponent(machine, nac);
        return comp == NanochipPipeGraph.UNWIRED ? "§7路由模式：§e管道定向§7 · 本仓§c未接管道§7（只能与同样未接管道的同色仓互通）" :
            "§7路由模式：§e管道定向§7 · 本仓已在同色管网分量 §f#" + comp;
    }

    static NotifiableItemStackHandler createInventory(NanochipVacuumHatchMachine machine, IO io) {
        return new NotifiableItemStackHandler(
            machine, NanochipVacuumHatchMachine.SLOTS, io, io == IO.OUT ? IO.BOTH : io
        );
    }

    static void attachConfigurators(
        NanochipVacuumHatchMachine machine,
        ConfiguratorPanel panel,
        IMultiController controller
    ) {
        panel.attachConfigurators(new VacuumConfigurator(machine));
        if (controller instanceof NanochipModuleMachine module && module.getModuleKind().isRouter()) {
            panel.attachConfigurators(new NanochipModuleMachine.SplitterConfigurator(module));
        }
        if (
            controller instanceof NanochipModuleMachine module &&
                module.getModuleKind() == NanochipModuleKind.BOARD_PROCESSOR
        ) {
            panel.attachConfigurators(
                new NanochipVacuumHatchMachine.BoardProcessorConfigurator(module)
            );
        }
    }

    static final class SprayCanIcon extends ResourceTexture {

        SprayCanIcon(NanochipColor color) {
            super(textureOf(color));
        }

        void setFor(NanochipColor color) {
            this.imageLocation = new ResourceLocation(textureOf(color));
        }

        private static String textureOf(NanochipColor color) {
            return (color == null ? NanochipColor.WHITE : color).sprayCanTexture();
        }
    }

    static void syncIcon(SprayCanIcon icon, NanochipColor color) {
        if (icon != null) {
            icon.setFor(color);
        }
    }

    static WidgetGroup colorSection(NanochipVacuumHatchMachine machine, SprayCanIcon icon) {
        WidgetGroup group = new WidgetGroup(0, 0, 152, 108);
        group.addWidget(
            new LabelWidget(
                4,
                2,
                () -> {
                    NanochipColor cur = machine.color();
                    return cur == null ? Component.translatable(
                        "gtlmodular.nanochip.vacuum.color.unpainted"
                    )
                        .getString() :
                        Component.translatable(
                            "gtlmodular.nanochip.vacuum.color.current",
                            Component.literal(cur.nameZh())
                                .withStyle(
                                    s -> s.withColor(
                                        cur
                                            .textColor()
                                    )
                                )
                        )
                            .getString();
                }
            )
        );
        for (int i = 0; i < 16; i++) {
            NanochipColor option = NanochipColor.fromIndex(i);
            int x = 4 + (i % 4) * 23;
            int y = 16 + (i / 4) * 20;
            ColorRectTexture swatch = new ColorRectTexture();
            swatch.color = 0xFF000000 | option.textColor();
            IGuiTexture texture = option == machine.color() ?
                new GuiTextureGroup(swatch, new ColorBorderTexture(1, 0xFFFFFFFF)) : swatch;
            group.addWidget(
                new ButtonWidget(
                    x,
                    y,
                    20,
                    16,
                    texture,
                    data -> {
                        machine.setColor(option);
                        syncIcon(icon, option);
                    }
                )
                    .setHoverTooltips(Component.literal(option.nameZh()))
            );
        }
        group.addWidget(
            new LabelWidget(
                4,
                96,
                Component.translatable("gtlmodular.nanochip.vacuum.color.hint")
                    .getString()
            )
        );
        group.addWidget(
            new ButtonWidget(
                100,
                92,
                48,
                16,
                new ColorRectTexture(0xFF3A3A3A),
                data -> machine.clearChannel()
            )
                .setHoverTooltips(
                    Component.translatable(
                        "gtlmodular.nanochip.vacuum.color.clear.tip"
                    )
                )
        );
        return group;
    }

    static final class VacuumConfigurator implements IFancyConfigurator {

        private final NanochipVacuumHatchMachine machine;
        private final SprayCanIcon icon;

        VacuumConfigurator(NanochipVacuumHatchMachine machine) {
            this.machine = machine;
            this.icon = new SprayCanIcon(machine.color());
        }

        @Override
        public Component getTitle() {
            return Component.translatable("gtlmodular.nanochip.vacuum.title");
        }

        @Override
        public IGuiTexture getIcon() {
            return icon;
        }

        @Override
        public List<Component> getTooltips() {
            return List.of(Component.translatable("gtlmodular.nanochip.vacuum.title"));
        }

        @Override
        public WidgetGroup createConfigurator() {
            WidgetGroup color = colorSection(machine, icon);
            WidgetGroup calibration = NanochipVacuumHatchMachine.CalibrationConfigurator.calibrationSection(machine);
            int w = Math.max(color.getSize().width, calibration.getSize().width);
            int colorH = color.getSize().height;
            final int gap = 6;
            WidgetGroup root = new WidgetGroup(0, 0, w, colorH + gap + calibration.getSize().height);
            color.setSelfPosition(0, 0);
            calibration.setSelfPosition(0, colorH + gap);
            root.addWidget(color);
            root.addWidget(calibration);
            return root;
        }
    }
}
