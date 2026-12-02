package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfiguratorButton;
import com.gregtechceu.gtceu.api.machine.MetaMachine;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ResourceTexture;
import com.lowdragmc.lowdraglib.gui.util.ClickData;

import java.util.List;

public final class NanochipStructureRefresh {

    private NanochipStructureRefresh() {}

    public static final String LANG_BUTTON = "gtlmodular.nanochip.structure.refresh";

    public static final String LANG_TIP = "gtlmodular.nanochip.structure.refresh.tip";

    public static final String LANG_REQUESTED = "gtlmodular.nanochip.structure.refresh.requested";

    public static final String LANG_OK = "gtlmodular.nanochip.structure.refresh.ok";

    public static final String LANG_FAIL = "gtlmodular.nanochip.structure.refresh.fail";

    public static final String LANG_FAIL_OTHER = "gtlmodular.nanochip.structure.refresh.other";

    public static final String ICON = "gtceu:textures/block/machines/scanner/overlay_front.png";

    public static final boolean MANUAL_REFRESH_ENABLED = true;

    public interface Refreshable {

        void requestStructureRefresh(ServerPlayer requester);
    }

    public static final class RefreshConfigurator implements IFancyConfiguratorButton {

        private final MetaMachine machine;

        public RefreshConfigurator(MetaMachine machine) {
            this.machine = machine;
        }

        @Override
        public Component getTitle() {
            return Component.translatable(LANG_BUTTON);
        }

        @Override
        public IGuiTexture getIcon() {
            return new ResourceTexture(ICON);
        }

        @Override
        public List<Component> getTooltips() {
            return List.of(Component.translatable(LANG_TIP));
        }

        @Override
        public void onClick(ClickData data) {
            if (data == null || data.isRemote) {
                return;
            }
            if (!MANUAL_REFRESH_ENABLED) {
                return;
            }
            if (this.machine instanceof Refreshable refreshable) {
                // requester = null：本形态拿不到玩家（见类注释"代价"），实现方必须容忍。
                refreshable.requestStructureRefresh(null);
            }
        }
    }
}
