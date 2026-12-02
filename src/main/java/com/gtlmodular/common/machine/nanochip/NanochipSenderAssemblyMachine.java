package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;

public class NanochipSenderAssemblyMachine extends NanochipPortPartMachine {

    public NanochipSenderAssemblyMachine(IMachineBlockEntity holder, int tier) {
        super(holder, tier, IO.OUT);
    }
}
