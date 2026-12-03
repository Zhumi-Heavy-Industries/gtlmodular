package com.gtlmodular.client.gui.terminal;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;

/** 打开哦鲸鲸终端设置屏（只应客户端调用）。 */
public final class WhaleTerminalScreenOpener {

    private WhaleTerminalScreenOpener() {}

    public static void open(InteractionHand hand) {
        // v3 全屏版：1920×1080 设计稿等比居中，启动序列 + 三栏 + 可拖动部件/层数面板。
        // 旧 print 三页屏保留在仓库里作为回退对照，但不再是终端默认入口。
        Minecraft.getInstance().setScreen(
                new com.gtlmodular.client.gui.terminal.print.TerminalV3Screen(hand, false));
    }
}
