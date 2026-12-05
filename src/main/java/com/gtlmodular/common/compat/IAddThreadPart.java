package com.gtlmodular.common.compat;

/**
 * 3.6 的 {@code com.gtladd.gtladditions.api.machine.feature.IThreadModifierPart} 的本地替身。
 *
 * <p>3.3-fix15 没有「Ω-天球分歧引擎」仓这套接口；本模组只在机器侧保留读取口，
 * 结构里没有该仓时恒为 {@code null}（贡献 0 线程），行为与未安装一致。
 */
public interface IAddThreadPart {

    int getThreadCount();
}
