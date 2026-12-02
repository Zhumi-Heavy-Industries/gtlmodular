package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredient;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.registries.ForgeRegistries;

import com.lowdragmc.lowdraglib.side.fluid.FluidStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class BatchDiagnostics {

    private static final String NOT_TRIED = "（还没试）";

    private final IRecipeLogicMachine machine;

    private int diagLines;
    private int diagCandidates;
    private String diagReject = NOT_TRIED;
    private String diagLastLoggedReason;

    private GTRecipe diagRecipe;

    private String diagExtra;

    private String diagScannedType;

    private boolean diagScannedThisCall;

    private record ScanReject(String reason, GTRecipe recipe) {}

    private final Map<GTRecipeType, Map<String, ScanReject>> scanRejectsByType = new IdentityHashMap<>();

    /** 已经打过一次性明细的配方表（避免刷屏）。 */
    private final Set<GTRecipeType> scanDumpDone = Collections.newSetFromMap(new IdentityHashMap<>());

    public BatchDiagnostics(IRecipeLogicMachine machine) {
        this.machine = machine;
    }

    boolean scannedThisCall() {
        return diagScannedThisCall;
    }

    void forgetScannedThisCall() {
        diagScannedThisCall = false;
    }

    void startTableScan(GTRecipeType type) {
        diagScannedType = String.valueOf(type.registryName);
        diagScannedThisCall = true;
        diagCandidates = 0;
        diagRecipe = null;
        diagExtra = null;
    }

    int candidates() {
        return diagCandidates;
    }

    void setCandidates(int total) {
        diagCandidates = total;
    }

    void addCandidate() {
        diagCandidates++;
    }

    String scannedType() {
        return diagScannedType;
    }

    void clearRecipeContext() {
        diagRecipe = null;
        diagExtra = null;
    }

    void onPoke() {
        diagLastLoggedReason = null;
        diagLines = 0;
    }

    void resetForReload() {
        scanRejectsByType.clear();
        scanDumpDone.clear();
    }

    void reject(String reason, GTRecipe recipe, String extra) {
        this.diagReject = reason;
        this.diagRecipe = recipe;
        this.diagExtra = extra;
    }

    void noteScanReject(GTRecipeType type, GTRecipe recipe, String reason, String extra) {
        reject(reason, extra == null ? recipe : null, extra);
        if (type != null && recipe != null && recipe.getId() != null) {
            scanRejectsByType
                .computeIfAbsent(type, t -> new LinkedHashMap<>())
                .put(recipe.getId().toString(), new ScanReject(reason, recipe));
        }
    }

    void dumpScanDetail(GTRecipeType type) {
        Map<String, ScanReject> rejects = scanRejectsByType.get(type);
        if (type == null || rejects == null || rejects.isEmpty() || !scanDumpDone.add(type)) {
            return;
        }

        int shown = 0;
        for (Map.Entry<String, ScanReject> entry : rejects.entrySet()) {
            if (shown >= 400) {

                break;
            }
            shown++;
            ScanReject r = entry.getValue();
            String hint = "";
            if (r.reason() != null && (r.reason().contains("原料不足") || r.reason().contains("物品/流体不匹配"))) {
                String missing = missingHint(r.recipe());
                if (missing != null && !missing.isEmpty()) {
                    hint = "｜缺=" + missing;
                }
            }
        }
        // 明细只打一次；清掉本表累积，避免换料后一直占内存。
        scanRejectsByType.remove(type);
    }

    public String lastRejectReason() {
        return diagReject;
    }

    String detail() {
        StringBuilder sb = new StringBuilder(diagReject == null ? "?" : diagReject);
        if (diagRecipe != null) {
            sb.append("｜配方=").append(diagRecipe.getId());
            String hint = missingHint(diagRecipe);
            if (hint != null && !hint.isEmpty()) {
                sb.append("｜缺=").append(hint);
            }
        } else if (diagExtra != null && !diagExtra.isEmpty()) {
            sb.append("｜").append(diagExtra);
        }
        return sb.toString();
    }

    public void logIdle(boolean crossTable, int engineSize) {
        if (engineSize != 0 || machine.self().getOffsetTimer() % 100L != 0L) {
            return;
        }
        if (!Objects.equals(diagReject, diagLastLoggedReason)) {
            diagLastLoggedReason = diagReject;
            diagLines = 0;
        }
        if (diagLines >= 12) {
            return;
        }
        diagLines++;
    }

    String missingHint(GTRecipe recipe) {
        String detailed = describeMissingInputs(recipe);
        if (!detailed.isEmpty()) {
            return detailed;
        }
        try {
            GTRecipe.ActionResult result = recipe.matchRecipeContents(IO.IN, machine, recipe.inputs, false);
            if (result.isSuccess()) {
                return "原版匹配通过（卡在 gtlcore 的 ME/样板通道）";
            }
            String text = BatchSupport.reasonText(result);
            return text == null || text.isEmpty() ? "未知（原版匹配失败但不给原因）" : text;
        } catch (Throwable t) {
            return "探测异常:" + t.getClass().getSimpleName();
        }
    }

    private String describeMissingInputs(GTRecipe recipe) {
        try {
            List<String> missing = new ArrayList<>();
            collectMissing(recipe, ItemRecipeCapability.CAP, missing);
            collectMissing(recipe, FluidRecipeCapability.CAP, missing);
            if (missing.isEmpty()) {
                return "";
            }
            int limit = 8;
            if (missing.size() <= limit) {
                return String.join(" ", missing);
            }
            return String.join(" ", missing.subList(0, limit)) + " …(共 " + missing.size() + " 种)";
        } catch (Throwable t) {
            return "";
        }
    }

    private <T> void collectMissing(GTRecipe recipe, RecipeCapability<T> cap, List<String> out) {
        List<T> inputs = RecipeHelper.getInputContents(recipe, cap);
        if (inputs.isEmpty()) {
            return;
        }
        List<T> left = new ArrayList<>(inputs);
        List<IRecipeHandler<?>> handlers = machine.getCapabilitiesProxy().get(IO.IN, cap);
        if (handlers != null) {
            for (IRecipeHandler<?> handler : handlers) {
                if (left.isEmpty()) {
                    break;
                }
                @SuppressWarnings("unchecked")
                IRecipeHandler<T> typed = (IRecipeHandler<T>) handler;
                List<T> next = typed.handleRecipe(IO.IN, recipe, left, null, true);
                if (next != null) {
                    left = next;
                }
            }
        }
        for (T inner : left) {
            out.add(describeInput(inner));
        }
    }

    private static String describeInput(Object inner) {
        try {
            if (inner instanceof Ingredient ingredient) {
                ItemStack[] stacks = ingredient.getItems();
                String id = stacks.length == 0 ? "?" : BuiltInRegistries.ITEM.getKey(stacks[0].getItem()).toString();
                long count = ingredient instanceof SizedIngredient sized ? sized.getAmount() :
                    (stacks.length == 0 ? 1L : stacks[0].getCount());
                return "物品:" + id + "×" + count;
            }
            if (inner instanceof FluidIngredient fluid) {
                FluidStack[] stacks = fluid.getStacks();
                String id = stacks.length == 0 ? "?" : ForgeRegistries.FLUIDS.getKey(stacks[0].getFluid()).toString();
                return "流体:" + id + "×" + fluid.getAmount() + "mB";
            }
            return String.valueOf(inner);
        } catch (Throwable t) {
            return String.valueOf(inner);
        }
    }
}
