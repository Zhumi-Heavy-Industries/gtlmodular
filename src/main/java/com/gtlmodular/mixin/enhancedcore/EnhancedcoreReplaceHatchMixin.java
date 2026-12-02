package com.gtlmodular.mixin.enhancedcore;

import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.gregtechceu.gtceu.api.pattern.predicates.SimplePredicate;

import net.minecraft.resources.ResourceLocation;

import com.gtl.enhancedcore.common.structure.GtlMegastructurePatterns;
import com.gtlmodular.common.machine.fuel.ExtendHatchPredicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;

@Mixin(value = GtlMegastructurePatterns.class, remap = false)
public abstract class EnhancedcoreReplaceHatchMixin {

    private static final Field GTLMODULAR$MATCHES = gtlmodular$findMatches();

    private static Field gtlmodular$findMatches() {
        try {
            Field field = BlockPattern.class.getDeclaredField("blockMatches");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException missing) {
            return null;
        }
    }

    @Inject(method = "replace", at = @At("RETURN"), remap = false)
    private static void gtlmodular$appendGainHatches(
        ResourceLocation id, BlockPattern original, CallbackInfoReturnable<BlockPattern> cir
    ) {
        if (!ExtendHatchPredicate.shouldAttachFor(id)) {
            return;
        }
        Field field = GTLMODULAR$MATCHES;
        BlockPattern pattern = cir.getReturnValue();
        if (field == null || pattern == null) {
            return;
        }
        try {
            Object raw = field.get(pattern);
            if (!(raw instanceof TraceabilityPredicate[][][] matches)) {
                return;
            }
            gtlmodular$attachToPattern(matches);
        } catch (ReflectiveOperationException | RuntimeException failed) {}
    }

    private static void gtlmodular$attachToPattern(TraceabilityPredicate[][][] matches) {
        TraceabilityPredicate slot = null;
        boolean hasOverclock = false;
        boolean hasAccelerate = false;

        for (TraceabilityPredicate[][] aisle : matches) {
            for (TraceabilityPredicate[] row : aisle) {
                for (TraceabilityPredicate cell : row) {
                    if (cell == null || cell.isAir() || cell.isAny()) {
                        continue;
                    }
                    if (ExtendHatchPredicate.containsOverclock(cell)) {
                        hasOverclock = true;
                    }
                    if (ExtendHatchPredicate.containsAccelerate(cell)) {
                        hasAccelerate = true;
                    }
                    if (slot == null && !cell.limited.isEmpty()) {
                        slot = cell;
                    }
                }
            }
        }
        if (slot == null) {
            return;
        }
        if (!hasOverclock) {
            ExtendHatchPredicate.attach(slot, ExtendHatchPredicate.OVERCLOCK_ABILITY);
        }
        if (!hasAccelerate) {
            ExtendHatchPredicate.attach(slot, ExtendHatchPredicate.ACCELERATE_ABILITY);
        }
    }

    private static SimplePredicate gtlmodular$unused() {
        return null;
    }
}
