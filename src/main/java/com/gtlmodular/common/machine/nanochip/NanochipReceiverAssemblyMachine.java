package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;

public class NanochipReceiverAssemblyMachine extends NanochipPortPartMachine {

    public NanochipReceiverAssemblyMachine(IMachineBlockEntity holder, int tier) {
        super(holder, tier, IO.IN);
    }
}
