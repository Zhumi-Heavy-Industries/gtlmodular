package com.gtlmodular.common.compat.structuretier;

/**
 * 接入结构分级的机器。
 *
 * <p>3.3-fix15 的 ADD 没有这套接口，这是本模组自己的原生定义。
 * 机器需要提供：状态机 {@link #getStructureTierTrait()}，以及每一级的升级要求
 * {@link #tierRequirement(int)} —— 返回 {@link TierRequirement#free()} 即「直接升级」，
 * 返回带成本的即「提交材料」。
 */
public interface IStructureTierMachine {

    /** 部件装配配方写在 {@code data} 里的外壳等级键（GTO / gtlcore 同款键名）。 */
    String RECIPE_TIER = "CATier";

    StructureTierTrait getStructureTierTrait();

    /**
     * 升到 {@code tier} 级的要求。
     *
     * @return {@code null} 表示该级不可升级；{@link TierRequirement#free()} 表示直接升级不收材料
     */
    TierRequirement tierRequirement(int tier);
}
