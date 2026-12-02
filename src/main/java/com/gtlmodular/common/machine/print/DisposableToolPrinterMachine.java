package com.gtlmodular.common.machine.print;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;

import it.unimi.dsi.fastutil.ints.Int2LongFunction;

public class DisposableToolPrinterMachine extends SimpleTieredMachine {

    public static final Int2LongFunction TANK_SIZE = tier -> tier <= 1 ? 8_000L : 16_000L;

    public DisposableToolPrinterMachine(IMachineBlockEntity holder, int tier) {
        super(holder, tier, TANK_SIZE);
    }
}
