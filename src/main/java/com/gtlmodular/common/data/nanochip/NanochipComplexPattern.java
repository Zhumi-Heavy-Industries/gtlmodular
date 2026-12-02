package com.gtlmodular.common.data.nanochip;

import com.gregtechceu.gtceu.api.block.IMachineBlock;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.MultiblockState;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.data.AddCompatBlocks;
import com.gtlmodular.common.data.HatchPredicates;
import com.gtlmodular.common.data.NanochipBlocks;
import com.gtlmodular.common.data.fuel.AccelerateHatches;
import com.gtlmodular.common.data.fuel.OverclockHatches;
import com.gtlmodular.common.data.thread.ThreadHatchMachines;
import com.lowdragmc.lowdraglib.utils.BlockInfo;
import com.tterrag.registrate.util.entry.BlockEntry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.gregtechceu.gtceu.api.pattern.Predicates.air;
import static com.gregtechceu.gtceu.api.pattern.Predicates.any;
import static com.gregtechceu.gtceu.api.pattern.Predicates.blocks;
import static com.gregtechceu.gtceu.api.pattern.Predicates.controller;
import static com.gregtechceu.gtceu.api.pattern.Predicates.custom;
import static com.gregtechceu.gtceu.api.pattern.Predicates.frames;

public final class NanochipComplexPattern {

    private NanochipComplexPattern() {}

    public static final int NAC_W = NanochipStructureSections.NAC_W;
    public static final int NAC_H = NanochipStructureSections.NAC_H;
    public static final int NAC_D = NanochipStructureSections.NAC_D;
    public static final int MOD_W = NanochipStructureSections.MOD_W;
    public static final int MOD_H = NanochipStructureSections.MOD_H;
    public static final int MOD_D = NanochipStructureSections.MOD_D;
    public static final int NAC_CTRL_X = NanochipStructureSections.NAC_CTRL_X;
    public static final int NAC_CTRL_ROW = NanochipStructureSections.NAC_CTRL_ROW;
    public static final int NAC_CTRL_Z = NanochipStructureSections.NAC_CTRL_Z;
    public static final int MOD_CTRL_X = NanochipStructureSections.MOD_CTRL_X;
    public static final int MOD_CTRL_ROW = NanochipStructureSections.MOD_CTRL_ROW;
    public static final int MOD_CTRL_Z = NanochipStructureSections.MOD_CTRL_Z;

    public static final String MODULE_SLOT_NAME = "gtlmodular_nanochip_module_slot";

    static final char FIREWALL = 'A';
    static final char MESH = 'B';
    static final char REINFORCEMENT = 'C';
    static final char FRAME = 'D';
    static final char GLASS = 'E';
    static final char MODULE_SLOT = 'F';
    static final char HATCH = 'H';
    static final char IGNORED = 'I';
    static final char MATRIX = 'J';
    static final char CONTROLLER = '~';
    static final char AIR = ' ';

    static final char MOD_HATCH = 'V';
    static final char MOD_MESH = 'P';
    static final char MOD_CORE = 'Z';
    static final char MOD_RING_ANY = 'X';

    private enum TowerRole {
        ASSEMBLY,
        MESH,
        REINFORCEMENT,
        GLASS,
        FRAME,
        SHEET,
        HATCH,
        UEV_CASING,
        MATRIX_CASING,
        REINFORCED_CASING,
        COIL_UHV,
        COIL_UEV,
        CONTROLLER,
    }

    private record TowerCell(TowerRole role, String material) {}

    private record TowerDef(
        int offsetY, int rows, String[] slices, Map<Character, TowerCell> cells
    ) {

        int height() {
            return MOD_H + offsetY;
        }
    }

    private static Map<Character, TowerCell> cells(String spec) {
        Map<Character, TowerCell> map = new LinkedHashMap<>();
        for (String part : spec.split(",")) {
            if (part.isBlank()) {
                continue;
            }
            int eq = part.indexOf('=');
            if (eq != 1) {
                throw new IllegalStateException("塔身角色表格式错：\"" + part + "\"（应形如 A=MESH）");
            }
            char ch = part.charAt(0);
            String[] roleAndMat = part.substring(eq + 1).split(":", 2);
            TowerRole role = TowerRole.valueOf(roleAndMat[0]);
            map.put(ch, new TowerCell(role, roleAndMat.length > 1 ? roleAndMat[1] : null));
        }
        return map;
    }

    static final char TOWER_SPACE = 'K';

    private static final int TOWER_SPACE_H = 10;

    private static final String[] VACUUM_HATCH_IDS = {
        "gtlmodular:nanochip_vacuum_input_hatch", "gtlmodular:nanochip_vacuum_output_hatch",
    };

    private static final String TWR_FRAME_BLOCK = "gtceu:naquadah_alloy_frame";
    private static final String TWR_FRAME_FALLBACK = "gtceu:naquadah_alloy_block";
    private static final String TWR_SHEET_BLOCK = "gtceu:naquadah_alloy_block";
    private static final String TWR_ASSEMBLY_TIER_PREFIX = "gtlcore:component_assembly_line_casing_";
    private static final String[] TWR_ASSEMBLY_TIERS = {
        "lv", "mv", "hv", "ev", "iv", "luv", "zpm", "uv", "uhv", "uev", "uiv", "uxv", "opv", "max"
    };
    private static final String TWR_ASSEMBLY_BLOCK = "gtceu:assembly_line_casing";
    private static final String TWR_UEV_CASING_BLOCK = "gtceu:uev_machine_casing";
    private static final String TWR_COIL_BLOCK = "gtceu:naquadah_coil_block";

    // 控制器因此从 (x=31, row=8, z=30) 移到 **(x=31, row=8, z=32)**。

    static final String[] NAC_SLICES = {
        "0,26,CCCC   CCCC;1,26,CCCCEEECCCC;2,26,CCCC   CCCC",
        "0,22,CCCC           CCCC;1,22,CCCCEEECEEECEEECCCC;2,22,CCCC           CCCC",
        "0,19,CCC                   CCC;1,19,CCCEEEEEEECEEECEEEEEEECCC;2,19,CCC                   CCC",
        "0,17,CC                         CC;1,17,CCEEEEEEEEEECEEECEEEEEEEEEECC;2,17,CC                         CC",
        "0,15,CC                             CC;1,15,CCEEEEEEEEEEEECEEECEEEEEEEEEEEECC;" +
            "2,15,CC                             CC",
        "0,14,C      IIIII           IIIII      C;1,14,CEEEEEEEEEEEEEECEEECEEEEEEEEEEEEEEC;" +
            "2,14,C      IIFII           IIFII      C",
        "0,12,CC      IBBBBBI         IBBBBBI      CC;1,12,CCEEEEEEECCCCCEEECEEECEEECCCCCEEEEEEECC;" +
            "2,12,CC      IBBBBBI         IBBBBBI      CC;3,12,CC                                   CC",
        "0,11,C        IBBBBBI         IBBBBBI        C;1,11,CEEEEEEEEECCCCCECCCCECCCCECCCCCEEEEEEEEEC;" +
            "2,11,C        IBBBBBI         IBBBBBI        C;3,11,C                                       C;" +
            "4,11,C                                       C",
        "0,10,C         IBBBBBICCCC CCCCIBBBBBI         C;1,10,CEEEEEEEEEECCCCCECCCCECCCCECCCCCEEEEEEEEEEC;" +
            "2,10,C         FBBBBBFCCCC CCCCFBBBBBF         C;3,10,C                                         C;" +
            "4,10,C                                         C;5,10,C                                         C",
        "0,9,A          IBBBBBI   C C   IBBBBBI          A;1,9,AEEEEEEEEEEECCCCCECCCCECCCCECCCCCEEEEEEEEEEEA;" +
            "2,9,A          IBBBBBI   C C   IBBBBBI          A;3,9,A                                           A;" +
            "4,9,A                                           A;5,9,A                                           A;" +
            "6,9,A                                           A;7,9,A                                           A",
        "0,8,C           IBBBBBI   C C   IBBBBBI           C;1,8,CEEEEEEEEEEEECCCCCEEECCECCEEECCCCCEEEEEEEEEEEEC;" +
            "2,8,C           IBBBBBI   C C   IBBBBBI           C;3,8,C                                             C;" +
            "4,8,C                                             C;5,8,C                                             C",
        "0,7,C    IIIII    IIIII    C C    IIIII    IIIII    C;1,7,CEEEEEEEEEEEEEEEEEEEEECCECCEEEEEEEEEEEEEEEEEEEEEC;" +
            "2,7,C    IIFII    IIFII    C C    IIFII    IIFII    C;3,7,C                                               C;" +
            "4,7,C                                               C",
        "0,6,C    IBBBBBI            C C            IBBBBBI    C;" +
            "1,6,CEEEEECCCCCEEEEEEEEEEEECCECCEEEEEEEEEEEECCCCCEEEEEC;" +
            "2,6,C    IBBBBBI            C C            IBBBBBI    C;" +
            "3,6,C                                                 C",
        "0,6,C    IBBBBBI            C C            IBBBBBI    C;" +
            "1,6,CEEEEECCCCCEEEEEEEEEEEECCECCEEEEEEEEEEEECCCCCEEEEEC;" +
            "2,6,C    IBBBBBI            C C            IBBBBBI    C;" +
            "3,6,C                                                 C",
        "0,5,C     IBBBBBI            C C            IBBBBBI     C;" +
            "1,5,CEEEEEECCCCCEEEEEEEEEEEECCECCEEEEEEEEEEEECCCCCEEEEEEC;" +
            "2,5,C     FBBBBBF            C C            FBBBBBF     C",
        "0,4,C      IBBBBBI            C C            IBBBBBI      C;" +
            "1,4,CEEEEEEECCCCCEEEEEEEEEEEECCECCEEEEEEEEEEEECCCCCEEEEEEEC;" +
            "2,4,C      IBBBBBI            C C            IBBBBBI      C",
        "0,4,C      IBBBBBI            C C            IBBBBBI      C;" +
            "1,4,CEEEEEEECCCCCEEEEEEEEEEEECCECCEEEEEEEEEEEECCCCCEEEEEEEC;" +
            "2,4,C      IBBBBBI            C C            IBBBBBI      C",
        "0,3,C        IIIIIC            C C            CIIIII        C;" +
            "1,3,CEEEEEEEEEEEEECCEEEEEEEEEECCECCEEEEEEEEEECCEEEEEEEEEEEEEC;" +
            "2,3,C        IIFIIC            C C            CIIFII        C",
        "0,3,C              C           C C           C              C;" +
            "1,3,CEEEEEEEEEEEEECCCEEEEEEEEECCECCEEEEEEEEECCCEEEEEEEEEEEEEC;" +
            "2,3,C              C           C C           C              C",
        "0,2,C                C          C C          C                C;" +
            "1,2,CEEEEEEEEEEEEEEECCCEEEEEEEECCECCEEEEEEEECCCEEEEEEEEEEEEEEEC;" +
            "2,2,C                C          C C          C                C",
        "0,2,C   IIIII         C         C C         C         IIIII   C;" +
            "1,2,CEEEEEEEEEEEEEEEECCCEEEEEECCCCCCCEEEEEECCCEEEEEEEEEEEEEEEEC;" +
            "2,2,C   IIFII         C       BBC CBB       C         IIFII   C;3,29,B   B;4,29,B   B",
        "0,2,C  IBBBBBI         C        C C        C         IBBBBBI  C;" +
            "1,2,CEEECCCCCEEEEEEEEECCCEEECCCCCCCCCCCEEECCCEEEEEEEEECCCCCEEEC;" +
            "2,2,C  IBBBBBI         C    BBCCCCCCCBB    C         IBBBBBI  C;3,28,CCCCCCC;4,28,CCCCCCC;5,29,B   B;" +
            "6,29,B   B;7,29,B   B;8,29,B   B;9,29,B   B",
        "0,1,C   IBBBBBI          C       C C       C          IBBBBBI   C;" +
            "1,1,CEEEECCCCCEEEEEEEEEECCCECCC  C C  CCCECCCEEEEEEEEEECCCCCEEEEC;" +
            "2,1,C   IBBBBBI          C  BCCEEEEEEECCB  C          IBBBBBI   C;3,26,CC       CC;4,26,CCC     CCC;" +
            "5,28,CCCCCCC;6,28,CCECECC;7,28,CCECECC;8,28,CCECECC;9,28,CCCCCCC;10,29,B   B;11,29,B   B;12,29,B   B;" +
            "13,29,B   B;14,29,B   B;15,29,B   B",
        "0,1,C   IBBBBBI           C      C C      C           IBBBBBI   C;" +
            "1,1,CEEEECCCCCEEEEEEEEEEECCCC    C C    CCCCEEEEEEEEEEECCCCCEEEEC;" +
            "2,1,C   FBBBBBF           CBCEEEEEEEEEEECBC           FBBBBBF   C;3,25,C           C;4,25,CC C     C CC;" +
            "5,26,CC       CC;6,26,EC       CE;7,26,EC       CE;8,26,EC       CE;9,26,CC       CC;10,28,CCCCCCC;" +
            "11,28,CCECECC;12,28,CCECECC;13,28,CCECECC;14,28,CCECECC;15,28,CCCCCCC;16,29,B   B;17,29,B   B;18,29,B   B",
        "0,1,C   IBBBBBI            C     C C     C            IBBBBBI   C;" +
            "1,1,CEEEECCCCCEEEEEEEEEEEECC     C C     CCEEEEEEEEEEEECCCCCEEEEC;" +
            "2,1,C   IBBBBBI           BCEEEEEEEEEEEEECB           IBBBBBI   C;3,24,C             C;4,24,C C C     C C C;" +
            "5,25,C           C;6,25,C           C;7,25,C           C;8,25,C           C;9,25,C           C;" +
            "10,26,CC       CC;11,26,EC       CE;12,26,EC       CE;13,26,EC       CE;14,26,EC       CE;15,26,CC       CC;" +
            "16,28,CCCCCCC;17,28,CC   CC;18,28,CC   CC;19,29,B   B;20,33,B B;21,33,B B;22,33,BBBBB;23,34,B B;24,34,B B;" +
            "25,34,B B;26,34,B B;27,36,B;28,36,B;29,36,B;30,36,B;31,36,B",
        "0,1,C   IBBBBBI                  C C                  IBBBBBI   C;" +
            "1,1,CEEEECCCCCEEEEEEEEEEECC      C C      CCEEEEEEEEEEECCCCCEEEEC;" +
            "2,1,C   IBBBBBI          BCEEEEEEEEEEEEEEECB          IBBBBBI   C;3,23,C               C;" +
            "4,23,C  C C     C C  C;5,24,C             C;6,24,C             C;7,24,C             C;8,24,C             C;" +
            "9,24,C             C;10,25,C           C;11,25,C           C;12,25,C           C;13,25,C           C;" +
            "14,25,C           C;15,25,C           C;16,26,CC   C   CCC;17,26,CC       CCC;18,26,CC     CCCCC;" +
            "19,28,CBCCCCCCCC;20,32,CCCCCC;21,32,CCCCCC;22,32,CCCCCCB;23,32,CCCCCC;24,32,CCCCCC;25,32,CCCCCC;26,33,CCCCC;" +
            "27,33,CCCCC;28,33,CCCCC;29,33,CCCCC;30,33,CCCCC;31,33,CCCCC;32,33,CCCCC;33,33,CCCCC;34,32,CCCCCC;35,32,CCCCCC;" +
            "36,32,CCCCCC;37,32,CCCCCC;38,32,CCCCC;39,32,CCCCC;40,32,CCCC;41,32,CCCC;42,32,CCC;43,32,CCC;44,32,CC;45,32,CC;" +
            "46,32,C;47,32,C",
        "0,0,C     IIIII                   C C                   IIIII     C;" +
            "1,0,CEEEEEEEEEEEEEEEEEEEECC       C C       CCEEEEEEEEEEEEEEEEEEEEC;" +
            "2,0,C     IIFII          BCEEEEEEEEEEEEEEEEECB          IIFII     C;3,22,C                 C;" +
            "4,22,CCCCC         CCCCC;5,23,C               C;6,23,E               E;7,23,E               E;" +
            "8,23,E               E;9,23,C               C;10,24,C             C;11,24,E             E;" +
            "12,24,E             E;13,24,E             E;14,24,E             E;15,24,C             C;16,25,C     C     C;" +
            "17,25,C           C;18,25,C           C;19,26,CCCBCCCJJJJC;20,29,B  CJJJJC;21,26,B  B  CJJJJC;" +
            "22,26,B  B  CJJJJCB;23,25,BBBBB  CJJJJCB;24,28,B   CJJJJCB;25,28,B   CJJJJCB;26,28,B    JJJJCB;" +
            "27,28,B    JJJJCB;28,33,JJJJCB;29,33,JJJJCB;30,33,JJJJCB;31,33,JJJJCB;32,33,JJJJCB;33,33,JJJJCB;34,32,CJJJJCB;" +
            "35,32,CJJJJCB;36,32,CJJJJCB;37,32,CJJJJCB;38,32,C   CB;39,32,C  CCB;40,32,C  CB;41,32,C CCB;42,32,C CB;" +
            "43,32,CCCB;44,32,CCB;45,32,CCB;46,32,CB;47,32,CB;48,32,B",
        "0,0,C       C                     C C                     C       C;" +
            "1,0,CEEEEEECCCEEEEEEEEEEECC       C C       CCEEEEEEEEEEECCCEEEEEEC;" +
            "2,0,C       C            BCEEEEEEEEEEEEEEEEECB            C       C;3,22,C                 C;" +
            "4,22,C                 C;5,23,C               C;6,23,C               C;7,23,C               C;" +
            "8,23,C               C;9,23,C               C;10,24,C             C;11,24,C             C;" +
            "12,24,C             C;13,24,C             C;14,24,C             C;15,24,C      C      C;16,25,C     C     C;" +
            "17,25,C           C;18,25,C           C;19,25,CCCCCCCCJJJJC;20,25,CCCCC  CJJJJC;21,25,CCCCC  CJJJJCB;" +
            "22,25,CCCCC  CJJJJC;23,24,BCCCCC  CJJJJC;24,25,CCCCC  CJJJJC;25,25,CCCCC  CJJJJC;26,25,CCCCC   JJJJC;" +
            "27,25,CCCCC   JJJJC;28,25,CCCCC   JJJJC;29,25,CCCCC   JJJJC;30,25,CCCCC   JJJJC;31,25,CCCCC   JJJJC;" +
            "32,25,CCCCC   JJJJC;33,26,CCCC   JJJJC;34,26,CCCC  CJJJJC;35,27,CCC  CJJJJC;36,27,CCC  CJJJJC;37,28,CC  CJJJJC;" +
            "38,28,CC  C   C;39,29,C  C  CC;40,29,C  C  C;41,32,C CC;42,32,C C;43,32,CCC;44,32,CC;45,32,CC;46,32,C;47,32,C",
        "0,0,C       C                   HHHHHHH                   C       C;" +
            "1,0,CEEEEEECCCEEEEEEEEEECC      HHHHHHH      CCEEEEEEEEEECCCEEEEEEC;" +
            "2,0,C       C           BCEEEEEEHHHHHHHEEEEEECB           C       C;3,21,C      HHHHHHH      C;" +
            "4,21,CCCCC  HHHHHHH  CCCCC;5,22,C                 C;6,22,C                 C;7,22,C                 C;" +
            "8,22,C                 C;9,22,C                 C;10,23,C               C;11,23,C               C;" +
            "12,23,C               C;13,23,C               C;14,23,C       C       C;15,23,C       C       C;" +
            "16,24,C      D      C;17,24,C             C;18,25,C           C;19,25,CCJJJ  CJJJJC;20,25,CCJJJ  CJJJJCB;" +
            "21,25,CCJJJ  CJJJJC;22,25,CCJJJ  CJJJJC;23,24,BCCJJJ  CJJJJC;24,25,CCJJJ  CJJJJC;25,25,CCJJJ  CJJJJC;" +
            "26,25,CCJJJ   JJJJC;27,25,CCJJJ   JJJJC;28,25,CCJJJ   JJJJC;29,25,CCJJJ   JJJJC;30,25,CCJJJDDDJJJJC;" +
            "31,25,CCJJJ   JJJJC;32,25,CCJJJ   JJJJC;33,26,CCCC   JJJJC;34,26,CCCC  CJJJJC;35,27,CCC  CJJJJC;" +
            "36,27,CCC  CJJJJC;37,28,CC  CJJJJC;38,28,CC  C   C;39,29,CDDC  CC;40,29,C  C  C;41,32,C CC;42,32,C C;43,32,CCC;" +
            "44,32,CC;45,32,CC;46,32,C;47,32,C",
        "0,0,C       C                   HHHHHHH                   C       C;" +
            "1,0,CCCCCCCCCCCCCCCCCCCCCC      HBBBBBH      CCCCCCCCCCCCCCCCCCCCCC;" +
            "2,0,C       C           BCEEEEEEHBBBBBHEEEEEECB           C       C;3,20,BC      HBBBBBH      CB;" +
            "4,20,BC      H     H      CB;5,21,BC                 CB;6,21,BC                 CB;7,21,BC                 CB;" +
            "8,21,BC                 CB;9,21,BC                 CB;10,22,BC               CB;11,22,BC               CB;" +
            "12,22,BC               CB;13,22,BC       C       CB;14,22,BC       C       CB;15,22,BC               CB;" +
            "16,23,BC    DDDDD    CB;17,23,BC             CB;18,24,BC           CB;19,24,BCCJJJ  CJJJJCB;" +
            "20,24,BCCJJJ  CJJJJCB;21,24,BCCJJJ  CJJJJCB;22,24,BCCJJJ  CJJJJCB;23,24,BCCJJJ  CJJJJCB;24,24,BCCJJJDDCJJJJCB;" +
            "25,24,BCCJJJ  CJJJJCB;26,24,BCCJJJ   JJJJCB;27,24,BCCJJJ   JJJJCB;28,24,BCCJJJ   JJJJCB;29,24,BCCJJJ   JJJJCB;" +
            "30,24,BCCJJJ   JJJJCB;31,24,BCCJJJ   JJJJCB;32,24,BCCJJJ   JJJJCB;33,25,BCCCC   JJJJCB;34,25,BCCCC  CJJJJCB;" +
            "35,26,BCCC  CJJJJCB;36,26,BCCC  CJJJJCB;37,27,BCC  CJJJJCB;38,27,BCC  C   CB;39,28,BC  C  CCB;40,28,BC  C  CB;" +
            "41,29,B  C CCB;42,32,C CB;43,32,CCCB;44,32,CCB;45,32,CCB;46,32,CB;47,32,CB;48,32,B",
        "0,8,CCCCCCCCCCCCCCCCCCCCHHHHHHHCCCCCCCCCCCCCCCCCCCC;" +
            "1,0,EEEEEEECCCCCCCCCCCCCCCCCCCCCHBJJJBHCCCCCCCCCCCCCCCCCCCCCEEEEEEE;" +
            "2,8,CCCCCCCCCCCCCCEEEEEEHBJJJBHEEEEEECCCCCCCCCCCCCC;3,21,C      HBJJJBH      C;4,21,C      H     H      C;" +
            "5,22,C                 C;6,22,E                 E;7,22,E                 E;8,22,E                 E;" +
            "9,22,C        B        C;10,23,C      DBD      C;11,23,E      DBD      E;12,23,E      CCC      E;" +
            "13,23,E      DCD      E;14,23,E               E;15,23,C               C;16,24,C    D   D    C;" +
            "17,24,C             C;18,25,C           C;19,25,CCJJJ   CCCCC;20,25,CCJJJ  CCCCCC;21,25,CCJJJ  CCCCCC;" +
            "22,25,CCJJJ  CCCCCC;23,25,CCJJJ  CCCCCC;24,25,CCJJJ  CCCCCC;25,25,CCJJJ  CCCCCC;26,25,CCJJJ   CCCCC;" +
            "27,25,CCJJJ   CCCCC;28,25,CCJJJ   CCCCC;29,25,CCJJJ   CCCCC;30,25,CCJJJ   CCCCC;31,25,CCJJJ   CCCCC;" +
            "32,25,CCJJJ  DCCCCC;33,26,CCCC   CCCCC;34,26,CCCC  CCCCCC;35,27,CCC  CCCCCC;36,27,CCC  CCCCCC;37,28,CC  CCCCCC;" +
            "38,28,CC  CCCCC;39,29,C  CCCCC;40,29,C  CCCC;41,32,CCCC;42,32,CCC;43,32,CCC;44,32,CC;45,32,CC;46,32,C;47,32,C",
        "0,28,HHHHHHH;1,0,EEEEEEEEEEEEEEEEEEEECC      HBJJJBH      CCEEEEEEEEEEEEEEEEEEEE;2,21,CEEEEEEHBJJJBHEEEEEEC;" +
            "3,21,C      HBJJJBH      C;4,21,C      H     H      C;5,22,C                 C;6,22,C                 C;" +
            "7,22,C                 C;8,22,C        B        C;9,22,C       BBB       C;10,23,C      BBB      C;" +
            "11,23,C      BCB      C;12,23,C      CCC      C;13,23,C     CCCCC     C;14,23,C    CC   CC    C;" +
            "15,23,C   CC     CC   C;16,24,C CCDD   DDCC C;17,24,CCC         CCC;18,25,C           C;19,25,CCJJJ   C  C;" +
            "20,25,CCJJJ;21,25,CCJJJ;22,25,CCJJJ;23,25,CCJJJ;24,25,CCJJJ   D;25,25,CCJJJ;26,25,CCJJJ;27,25,CCJJJ;" +
            "28,25,CCJJJ;29,25,CCJJJ;30,25,CCJJJ;31,25,CCJJJ;32,25,CCJJJ  D;33,26,CCCC;34,26,CCCC;35,27,CCC;36,27,CCC;" +
            "37,28,CC;38,28,CC;39,29,C;40,29,C",
        "0,8,CCCCCCCCCCCCCCCCCCCCHHHHHHHCCCCCCCCCCCCCCCCCCCC;" +
            "1,0,EEEEEEECCCCCCCCCCCCCCCCCCCCCHBJJJBHCCCCCCCCCCCCCCCCCCCCCEEEEEEE;" +
            "2,8,CCCCCCCCCCCCCCEEEEEEHBJJJBHEEEEEECCCCCCCCCCCCCC;3,21,C      HBJJJBH      C;4,21,C      H     H      C;" +
            "5,22,C                 C;6,22,E                 E;7,22,E                 E;8,22,E        ~        E;" +
            "9,22,C        B        C;10,23,C       D       C;11,23,E      DBD      E;12,23,E      CCC      E;" +
            "13,23,E      DCD      E;14,23,E               E;15,23,C               C;16,24,C    D   D    C;" +
            "17,24,C             C;18,25,C           C;19,25,CCJJJ   C  C;20,25,CCJJJ;21,25,CCJJJ;22,25,CCJJJ;23,25,CCJJJ;" +
            "24,25,CCJJJ   D;25,25,CCJJJ;26,25,CCJJJ;27,25,CCJJJ;28,25,CCJJJ;29,25,CCJJJ;30,25,CCJJJ;31,25,CCJJJ;" +
            "32,25,CCJJJ  D;33,26,CCCC;34,26,CCCC;35,27,CCC;36,27,CCC;37,28,CC;38,28,CC;39,29,C;40,29,C",
        "0,0,C       C                   HHHHHHH                   C       C;" +
            "1,0,CCCCCCCCCCCCCCCCCCCCCC      HBBBBBH      CCCCCCCCCCCCCCCCCCCCCC;" +
            "2,0,C       C           BCEEEEEEHBBBBBHEEEEEECB           C       C;3,20,BC      HBBBBBH      CB;" +
            "4,20,BC      H     H      CB;5,21,BC                 CB;6,21,BC                 CB;7,21,BC                 CB;" +
            "8,21,BC                 CB;9,21,BC                 CB;10,22,BC               CB;11,22,BC               CB;" +
            "12,22,BC               CB;13,22,BC       C       CB;14,22,BC       C       CB;15,22,BC               CB;" +
            "16,23,BC    DDDDD    CB;17,23,BC             CB;18,24,BC           CB;19,24,BCCJJJCCCCCCCB;20,24,BCCJJJ CCCCBB;" +
            "21,24,BCCJJJ CCCC;22,24,BCCJJJ CCCC;23,24,BCCJJJ CCCC;24,24,BCCJJJ CCCC;25,24,BCCJJJ CCCC;26,24,BCCJJJ CCCC;" +
            "27,24,BCCJJJ CCC;28,24,BCCJJJ CCC;29,24,BCCJJJ CCC;30,24,BCCJJJ CCC;31,24,BCCJJJ CC;32,24,BCCJJJ CC;" +
            "33,25,BCCCC CC;34,25,BCCCC CC;35,26,BCCC C;36,26,BCCC C;37,27,BCC C;38,27,BCC C;39,28,BC;40,28,BC;41,29,B",
        "0,0,C       C                   HHHHHHH                   C       C;" +
            "1,0,CEEEEEECCCEEEEEEEEEECC      HHHHHHH      CCEEEEEEEEEECCCEEEEEEC;" +
            "2,0,C       C           BCEEEEEEHHHHHHHEEEEEECB           C       C;3,21,C      HHHHHHH      C;" +
            "4,21,CCCCC  HHHHHHH  CCCCC;5,22,C                 C;6,22,C                 C;7,22,C                 C;" +
            "8,22,C                 C;9,22,C                 C;10,23,C               C;11,23,C               C;" +
            "12,23,C               C;13,23,C               C;14,23,C       C       C;15,23,C       C       C;" +
            "16,24,C      D      C;17,24,C             CB;18,25,C           CC;19,24,BCCJJJ JJJCCCCC;20,25,CCJJJ JJJCB CC;" +
            "21,25,CCJJJ JJJCB CC;22,25,CCJJJ JJJCB CC;23,25,CCJJJ JJJCB CC;24,25,CCJJJ JJJCB CC;25,25,CCJJJ JJJCB CC;" +
            "26,25,CCJJJ JJJCB CC;27,25,CCJJJDCCCB  C;28,25,CCJJJ CCCB  C;29,25,CCJJJ CCCB;30,25,CCJJJ CCCB;31,25,CCJJJ CCB;" +
            "32,25,CCJJJ CCB;33,26,CCC  CCB;34,26,CCCC CCB;35,27,CCC CB;36,27,CCCDCB;37,28,CC CB;38,28,CC CB;39,29,C B;" +
            "40,29,C",
        "0,0,C       C                     C C                     C       C;" +
            "1,0,CEEEEEECCCEEEEEEEEEEECC       C C       CCEEEEEEEEEEECCCEEEEEEC;" +
            "2,0,C       C            BCEEEEEEEEEEEEEEEEECB            C       C;3,22,C                 C;" +
            "4,22,C                 C;5,23,C               C;6,23,C               C;7,23,C               C;" +
            "8,23,C               C;9,23,C               C;10,24,C             C;11,24,C             C;" +
            "12,24,C             C;13,24,C             C;14,24,C             C;15,24,C      C      C;16,25,C     C     CC;" +
            "17,25,C           CCB;18,25,C           CCB;19,24,BCCCCC JJJCCCCCB;20,25,CCCCC JJJCB CCB;21,25,CCCCC JJJC  CCB;" +
            "22,25,CCCCC JJJC  CCB;23,25,CCCCC JJJCDDCCB;24,25,CCCCC JJJC  CCB;25,25,CCCCC JJJC  CCB;26,25,CCCCC JJJC  CCB;" +
            "27,25,CCCCC CCC   CB;28,25,CCCCC CCCDDDCB;29,25,CCCCC CCC   B;30,25,CCCCC CCC;31,25,CCCCC CC;32,25,CCCCC CC;" +
            "33,26,CCCC CC;34,26,CCCC CC;35,27,CCC C;36,27,CCC C;37,28,CC C;38,28,CC C;39,29,C;40,29,C",
        "0,0,C     IIIII                   C C                   IIIII     C;" +
            "1,0,CEEEEEEEEEEEEEEEEEEEECC       C C       CCEEEEEEEEEEEEEEEEEEEEC;" +
            "2,0,C     IIFII          BCEEEEEEEEEEEEEEEEECB          IIFII     C;3,22,C                 C;" +
            "4,22,CCCCC   CCC   CCCCC;5,23,C               C;6,23,E               E;7,23,E               E;" +
            "8,23,E               E;9,23,C               C;10,24,C             C;11,24,E             E;" +
            "12,24,E             E;13,24,E             E;14,24,E             E;15,24,C             C;16,25,C     C     CC;" +
            "17,25,C     C     CC;18,25,C           CC;19,25,BCCCC JJJCCCCC;20,31,JJJC  CC;21,31,JJJCB CC;22,31,JJJC  CC;" +
            "23,29,DDJJJC  CC;24,31,JJJC  CC;25,31,JJJC  CC;26,28,D  JJJC  CC;27,31,CCC   C;28,31,CCC   C;29,31,CCC;" +
            "30,31,CCC;31,31,CC;32,31,CC;33,31,CC;34,31,CC;35,31,C;36,31,C;37,31,C;38,31,C",
        "0,1,C   IBBBBBI                  C C                  IBBBBBI   C;" +
            "1,1,CEEEECCCCCEEEEEEEEEEECC      C C      CCEEEEEEEEEEECCCCCEEEEC;" +
            "2,1,C   IBBBBBI          BCEEEEEEEEEEEEEEECB          IBBBBBI   C;3,23,C               C;" +
            "4,23,C  C C CEC C C  C;5,24,C             C;6,24,C             C;7,24,C             C;8,24,C             C;" +
            "9,24,C             C;10,25,C           C;11,25,C           C;12,25,C           C;13,25,C           C;" +
            "14,25,C           C;15,25,C           C;16,26,CC       CC;17,26,CC   C   CC;18,26,CC   C   CC;19,26,BCCC JJJC;" +
            "20,28,CC JJJC;21,28,CC JJJC;22,28,CC JJJCB;23,28,CC JJJCB;24,28,CC JJJCB;25,28,CC JJJCB;26,28,CC JJJCB;" +
            "27,28,CC CCCB;28,29,B CCCB;29,29,B CCCB;30,29,B CCCB;31,31,CCB;32,31,CCB;33,31,CCB;34,31,CCB;35,31,CB;36,31,CB;" +
            "37,31,CB;38,31,CB;39,31,B",
        "0,1,C   IBBBBBI            C     C C     C            IBBBBBI   C;" +
            "1,1,CEEEECCCCCEEEEEEEEEEEECC     C C     CCEEEEEEEEEEEECCCCCEEEEC;" +
            "2,1,C   IBBBBBI           BCEEEEEEEEEEEEECB           IBBBBBI   C;3,24,C             C;4,24,C C C CEC C C C;" +
            "5,25,C           C;6,25,C           C;7,25,C           C;8,25,C           C;9,25,C           C;" +
            "10,26,CC       CC;11,26,EC       CE;12,26,EC       CE;13,26,EC       CE;14,26,EC       CE;15,26,CC       CC;" +
            "16,28,CCCCCCC;17,28,CCCCCCC;18,28,CCCCCCC;19,27,BCCCCCCC;20,28,CC CCCC;21,28,CC CCCC;22,28,CC CCCC;" +
            "23,28,CC CCCC;24,28,CC CCCC;25,29,B CCCCB;26,29,B CCCC;27,29,B CCC;28,31,CCC;29,31,CCC;30,31,CCC;31,31,CC;" +
            "32,31,CC;33,31,CC;34,31,CC;35,31,C;36,31,C;37,31,C;38,31,C",
        "0,1,C   IBBBBBI           C      C C      C           IBBBBBI   C;" +
            "1,1,CEEEECCCCCEEEEEEEEEEECCCC    C C    CCCCEEEEEEEEEEECCCCCEEEEC;" +
            "2,1,C   FBBBBBF           CBCEEEEEEEEEEECBC           FBBBBBF   C;3,25,C           C;4,25,CC C CEC C CC;" +
            "5,26,CC       CC;6,26,EC       CE;7,26,EC       CE;8,26,EC       CE;9,26,CC       CC;10,28,CCCCCCC;" +
            "11,28,CCECECC;12,28,CCECECC;13,28,CCECECC;14,28,CCECECC;15,28,CCCCCCC;16,29,B   B;17,29,B BBB;18,29,B   B;" +
            "19,28,BB   B;20,29,B   B;21,29,B   B;22,29,B   B;23,29,B  BB;24,29,B   B;25,33,BB",
        "0,1,C   IBBBBBI          C       C C       C          IBBBBBI   C;" +
            "1,1,CEEEECCCCCEEEEEEEEEECCCECCC  C C  CCCECCCEEEEEEEEEECCCCCEEEEC;" +
            "2,1,C   IBBBBBI          C  BCCEEEEEEECCB  C          IBBBBBI   C;3,26,CC       CC;4,26,CCC CEC CCC;" +
            "5,28,C     C;6,28,C     C;7,28,C     C;8,28,C     C;9,28,CCCCCCC;10,29,B   B;11,29,B   B;12,29,B   B;" +
            "13,29,B   B;14,29,B   B;15,29,B   B",
        "0,2,C  IBBBBBI         C        C C        C         IBBBBBI  C;" +
            "1,2,CEEECCCCCEEEEEEEEECCCEEECCCCCCCCCCCEEECCCEEEEEEEEECCCCCEEEC;" +
            "2,2,C  IBBBBBI         C    BBCCCCCCCBB    C         IBBBBBI  C;3,28,CCCCCCC;4,28,CCCCCCC;5,29,B   B;" +
            "6,29,B   B;7,29,B   B;8,29,B   B;9,29,B   B",
        "0,2,C   IIIII         C         C C         C         IIIII   C;" +
            "1,2,CEEEEEEEEEEEEEEEECCCEEEEEECCCCCCCEEEEEECCCEEEEEEEEEEEEEEEEC;" +
            "2,2,C   IIFII         C       BBCCCBB       C         IIFII   C;3,29,BCCCB;4,29,B   B",
        "0,2,C                C          C C          C                C;" +
            "1,2,CEEEEEEEEEEEEEEECCCEEEEEEEECCECCEEEEEEEECCCEEEEEEEEEEEEEEEC;" +
            "2,2,C                C          CCC          C                C;4,29,B   B",
        "0,3,C              C           C C           C              C;" +
            "1,3,CEEEEEEEEEEEEECCCEEEEEEEEECCECCEEEEEEEEECCCEEEEEEEEEEEEEC;" +
            "2,3,C              C           C C           C              C;4,29,B   B",
        "0,3,C        IIIIIC            C C            CIIIII        C;" +
            "1,3,CEEEEEEEEEEEEECCEEEEEEEEEECCECCEEEEEEEEEECCEEEEEEEEEEEEEC;" +
            "2,3,C        IIFIIC            C C            CIIFII        C;4,29,B   B",
        "0,4,C      IBBBBBI            C C            IBBBBBI      C;" +
            "1,4,CEEEEEEECCCCCEEEEEEEEEEEECCECCEEEEEEEEEEEECCCCCEEEEEEEC;" +
            "2,4,C      IBBBBBI            C C            IBBBBBI      C;4,29,B   B",
        "0,4,C      IBBBBBI            C C            IBBBBBI      C;" +
            "1,4,CEEEEEEECCCCCEEEEEEEEEEEECCECCEEEEEEEEEEEECCCCCEEEEEEEC;" +
            "2,4,C      IBBBBBI            C C            IBBBBBI      C;4,29,B   B",
        "0,5,C     IBBBBBI            C C            IBBBBBI     C;" +
            "1,5,CEEEEEECCCCCEEEEEEEEEEEECCECCEEEEEEEEEEEECCCCCEEEEEEC;" +
            "2,5,C     FBBBBBF            C C            FBBBBBF     C;4,29,B   B",
        "0,6,C    IBBBBBI            C C            IBBBBBI    C;" +
            "1,6,CEEEEECCCCCEEEEEEEEEEEECCECCEEEEEEEEEEEECCCCCEEEEEC;" +
            "2,6,C    IBBBBBI            C C            IBBBBBI    C;" +
            "3,6,C                                                 C;4,29,B   B",
        "0,6,C    IBBBBBI            C C            IBBBBBI    C;" +
            "1,6,CEEEEECCCCCEEEEEEEEEEEECCECCEEEEEEEEEEEECCCCCEEEEEC;" +
            "2,6,C    IBBBBBI            C C            IBBBBBI    C;" +
            "3,6,C                                                 C;4,29,B   B",
        "0,7,C    IIIII    IIIII    C C    IIIII    IIIII    C;1,7,CEEEEEEEEEEEEEEEEEEEEECCECCEEEEEEEEEEEEEEEEEEEEEC;" +
            "2,7,C    IIFII    IIFII    C C    IIFII    IIFII    C;3,7,C                                               C;" +
            "4,7,C                     B   B                     C",
        "0,8,C           IBBBBBI   C C   IBBBBBI           C;1,8,CEEEEEEEEEEEECCCCCEEECCECCEEECCCCCEEEEEEEEEEEEC;" +
            "2,8,C           IBBBBBI   C C   IBBBBBI           C;3,8,C                    C   C                    C;" +
            "4,8,C                    B   B                    C;5,8,C                                             C",
        "0,9,A          IBBBBBI   C C   IBBBBBI          A;1,9,AEEEEEEEEEEECCCCCECCCCECCCCECCCCCEEEEEEEEEEEA;" +
            "2,9,A          IBBBBBI  CC CC  IBBBBBI          A;3,9,A                   C   C                   A;" +
            "4,9,A                   B   B                   A;5,9,A                                           A;" +
            "6,9,A                                           A;7,9,A                                           A",
        "0,10,C         IBBBBBICCCC CCCCIBBBBBI         C;1,10,CEEEEEEEEEECCCCCECCCCECCCCECCCCCEEEEEEEEEEC;" +
            "2,10,C         FBBBBBFCCCC CCCCFBBBBBF         C;3,10,C                  B   B                  C;" +
            "4,10,C                                         C;5,10,C                                         C",
        "0,11,C        IBBBBBI         IBBBBBI        C;1,11,CEEEEEEEEECCCCCECCCCECCCCECCCCCEEEEEEEEEC;" +
            "2,11,C        IBBBBBI  B   B  IBBBBBI        C;3,11,C                                       C;" +
            "4,11,C                                       C",
        "0,12,CC      IBBBBBI         IBBBBBI      CC;1,12,CCEEEEEEECCCCCEEECEEECEEECCCCCEEEEEEECC;" +
            "2,12,CC      IBBBBBI         IBBBBBI      CC;3,12,CC                                   CC",
        "0,14,C      IIIII           IIIII      C;1,14,CEEEEEEEEEEEEEECEEECEEEEEEEEEEEEEEC;" +
            "2,14,C      IIFII           IIFII      C",
        "0,15,CC                             CC;1,15,CCEEEEEEEEEEEECEEECEEEEEEEEEEEECC;" +
            "2,15,CC                             CC",
        "0,17,CC                         CC;1,17,CCEEEEEEEEEECEEECEEEEEEEEEECC;2,17,CC                         CC",
        "0,19,CCC                   CCC;1,19,CCCEEEEEEECEEECEEEEEEECCC;2,19,CCC                   CCC",
        "0,22,CCCC           CCCC;1,22,CCCCEEECEEECEEECCCC;2,22,CCCC           CCCC",
        "0,26,CCCC   CCCC;1,26,CCCCEEECCCC;2,26,CCCC   CCCC",
    };

    private static final String[] MOD_LAYERS = {
        // 两端的**基座环角**原来是空格 = **必须空气**，但同一格在**主机图案**里是 `I`（可忽略位：
        // （玩家必须手拆那几格才能成形）。这里与工程里已有的先例（中层外环保留 `X = any()`）
        "XVVVVVX",
        "XXXXXXX",
        "XVV~VVX",
        "VPPPPPV",
        "XZZZZZX",
        "VPPPPPV",
        "VPPPPPV",
        "XZZZZZX",
        "VPPPPPV",
        "VPPPPPV",
        "XZZZZZX",
        "VPPPPPV",
        "VPPPPPV",
        "XZZZZZX",
        "VPPPPPV",
        "VPPPPPV",
        "XZZZZZX",
        "VPPPPPV",
        "XVVVVVX",
        "XXXXXXX",
        "XVVVVVX",
    };

    private static Map<String, TowerDef> buildTowers() {
        Map<String, TowerDef> m = new LinkedHashMap<>();
        m.put(
            "nanochip_assembly_matrix",
            new TowerDef(
                4,
                4,
                new String[] {
                    "       ", "  BFB  ", " DDFDD ", "  BFB  ",
                    "  CFC  ", " D   D ", "DB   BD", " DEEED ",
                    " CFFFC ", "B     B", "D     D", "BE   EB",
                    " FFDFF ", "F  G  F", "F  G  F", "FE G EF",
                    " CFFFC ", "B     B", "D     D", "BE   EB",
                    "  CFC  ", " D   D ", "DB   BD", " DEEED ",
                    "       ", "  BFB  ", " DDFDD ", "  BFB  ",
                },
                cells(
                    "B=ASSEMBLY,C=MESH,D=REINFORCEMENT,E=FRAME:NaquadahAlloy,F=GLASS,G=SHEET:NaquadahAlloy"
                )
            )
        );
        m.put(
            "nanochip_biological_coordinator",
            new TowerDef(
                5,
                6,
                new String[] {
                    "       ", " AAAAA ", "  C C  ", "  C C  ", "  C C  ", "   ~   ",
                    "  CCC  ", "AABBBAA", " ABDBA ", " ABDBA ", " ABDBA ", "       ",
                    " C   C ", "ABDDDBA", "CB   BC", "CB   BC", "CB   BC", "       ",
                    " C   C ", "ABDADBA", " D   D ", " D   D ", " D   D ", "       ",
                    " C   C ", "ABDDDBA", "CB   BC", "CB   BC", "CB   BC", "       ",
                    "  CCC  ", "AABBBAA", " ABDBA ", " ABDBA ", " ABDBA ", "       ",
                    "       ", " AAAAA ", "  C C  ", "  C C  ", "  C C  ", "       ",
                },
                cells("A=MESH,B=REINFORCEMENT,C=FRAME:Tritanium,D=GLASS,~=CONTROLLER")
            )
        );
        m.put(
            "nanochip_board_processor",
            new TowerDef(
                4,
                4,
                new String[] {
                    "       ", " A   A ", " A   A ", " B   B ",
                    " A   A ", "CCC CCC", "DDD DDD", "DDD DDD",
                    "  A A  ", "CBCCCBC", "D DDD D", "D DDD D",
                    "   A   ", "CBCCCBC", "D DAD D", "D DAD D",
                    "  A A  ", "CBCCCBC", "D DDD D", "D DDD D",
                    " A   A ", "CCC CCC", "DDD DDD", "DDD DDD",
                    "       ", " A   A ", " A   A ", " B   B ",
                },
                cells("A=FRAME:Octiron,B=MESH,C=REINFORCEMENT,D=GLASS")
            )
        );
        m.put(
            "nanochip_cutting_chamber",
            new TowerDef(
                5,
                5,
                new String[] {
                    "       ", "       ", "       ", " A   A ", " A   A ",
                    "  CCC  ", " BBBBB ", " CEEEC ", "ACEEECA", "ACEEECA",
                    " CCDCC ", "B     B", "B     B", "B     B", "B DDD B",
                    " DDDDD ", "BCCCCCB", "EAAAAAE", "E     E", "E DDD E",
                    " CCDCC ", "B     B", "B     B", "B     B", "B DDD B",
                    "  CCC  ", " BBBBB ", " CEEEC ", "ACEEECA", "ACEEECA",
                    "       ", "       ", "       ", " A   A ", " A   A ",
                },
                cells(
                    "A=FRAME:Neutronium,B=MESH,C=REINFORCEMENT,D=REINFORCED_CASING,E=GLASS"
                )
            )
        );
        m.put(
            "nanochip_encasement_wrapper",
            new TowerDef(
                6,
                6,
                new String[] {
                    "       ", "  DBD  ", "  DBD  ", " CDBDC ", " CDBDC ", " CDBDC ",
                    "  BBB  ", " A   A ", " A C A ", "CA   AC", "CA C AC", "CA   AC",
                    " BAAAB ", "D     D", "D AAA D", "D     D", "D AAA D", "D     D",
                    " BAAAB ", "B     B", "BCAAACB", "B     B", "BCAAACB", "B     B",
                    " BAAAB ", "D     D", "D AAA D", "D     D", "D AAA D", "D     D",
                    "  BBB  ", " A   A ", " A C A ", "CA   AC", "CA C AC", "CA   AC",
                    "       ", "  DBD  ", "  DBD  ", " CDBDC ", " CDBDC ", " CDBDC ",
                },
                cells("A=MESH,B=REINFORCEMENT,C=FRAME:Quantanium,D=GLASS")
            )
        );
        m.put(
            "nanochip_etching_array",
            new TowerDef(
                4,
                4,
                new String[] {
                    "  EEE  ", " EBBBE ", " EBHBE ", " BBBBB ",
                    "  AGA  ", " A   A ", " G F G ", "B     B",
                    "  AGA  ", " A   A ", " G F G ", "B     B",
                    "  AGA  ", " A   A ", " G F G ", "B     B",
                    "  AGA  ", " A   A ", " G F G ", "B     B",
                    "  AGA  ", " BCCCB ", " BCCCB ", "BBCCCBB",
                    "  EEE  ", " EAEAE ", " EAEAE ", " BAEAB ",
                },
                cells(
                    "A=MESH,B=REINFORCEMENT,C=MATRIX_CASING,E=FRAME:EnrichedHolmium,F=GLASS,G=GLASS,H=HATCH"
                )
            )
        );
        m.put(
            "nanochip_optical_organizer",
            new TowerDef(
                7,
                7,
                new String[] {
                    "       ", " BBCBB ", " AACAA ", "   C   ", "   C   ", "   C   ",
                    " AACAA ",
                    " AAAAA ", "BBBCBBB", "ABD DBA", " BD DB ", " BD DB ", " BD DB ",
                    "ABD DBA",
                    " A   A ", "BBCCCBB", "AD   DA", " DCCCD ", " D   D ", " DCCCD ",
                    "AD   DA",
                    " A   A ", "CCCBCCC", "C  C  C", "C CCC C", "C     C", "C CCC C",
                    "C  C  C",
                    " A   A ", "BBCCCBB", "AD   DA", " DCCCD ", " D   D ", " DCCCD ",
                    "AD   DA",
                    " AAAAA ", "BBBCBBB", "ABD DBA", " BD DB ", " BD DB ", " BD DB ",
                    "ABD DBA",
                    "       ", " BBCBB ", " AACAA ", "   C   ", "   C   ", "   C   ",
                    " AACAA ",
                },
                cells("A=FRAME:DegenerateRhenium,B=MESH,C=REINFORCEMENT,D=GLASS")
            )
        );
        // `gtceu:infuscolium_frame`（文件名保留原名，避免动 `NanochipSelfCheck.EXPECTED_RECIPES` 的路径登记）。
        m.put(
            "nanochip_smd_processor",
            new TowerDef(
                3,
                3,
                new String[] {
                    " B   B ", " EA AE ", " BB BB ",
                    "BBDDDBB", "ECA ACE", "BBB BBB",
                    " D   D ", "AAA AAA", "BBBDBBB",
                    " D   D ", "       ", "  DDD  ",
                    " D   D ", "AAA AAA", "BBBDBBB",
                    "BBDDDBB", "ECA ACE", "BBB BBB",
                    " B   B ", " EA AE ", " BB BB ",
                },
                cells("A=MESH,B=REINFORCEMENT,C=UEV_CASING,D=FRAME:Infuscolium,E=GLASS")
            )
        );
        m.put(
            "nanochip_splitter",
            new TowerDef(
                2,
                2,
                new String[] {
                    "  A    ", " CBBBC ",
                    "  AA A ", "CBBBBBC",
                    "   ACA ", "BBBBBBB",
                    "AA A A ", "BBBBBBB",
                    " ACA AA", "BBBBBBB",
                    " A A   ", "CBBBBBC",
                    "   AA  ", " CBBBC ",
                },
                cells("A=HATCH,B=REINFORCEMENT,C=FRAME:Kevlar")
            )
        );
        m.put(
            "nanochip_superconductor_splitter",
            new TowerDef(
                7,
                7,
                new String[] {
                    "       ", "       ", " DEEED ", "       ", "       ", "       ",
                    " DEEED ",
                    "       ", " D   D ", "DBD DBD", " B   B ", " B   B ", " B   B ",
                    "DDD DDD",
                    "   C   ", "  CFC  ", "EDCFCDE", "  CFC  ", "  CFC  ", "  CFC  ",
                    "EDCFCDE",
                    "  CCC  ", "  FAF  ", "E FAF E", "  FAF  ", "  FAF  ", "  FAF  ",
                    "E FAF E",
                    "   C   ", "  CFC  ", "EDCFCDE", "  CFC  ", "  CFC  ", "  CFC  ",
                    "EDCFCDE",
                    "       ", " D   D ", "DBD DBD", " B   B ", " B   B ", " B   B ",
                    "DDD DDD",
                    "       ", "       ", " DEEED ", "       ", "       ", "       ",
                    " DEEED ",
                },
                cells(
                    "A=COIL_UHV,B=COIL_UEV,C=MESH,D=REINFORCEMENT,E=FRAME:Naquadria,F=GLASS"
                )
            )
        );
        m.put(
            "nanochip_wire_tracer",
            new TowerDef(
                5,
                5,
                new String[] {
                    "       ", "  BBB  ", "  BAB  ", "  BAB  ", " BBABB ",
                    " DAAAD ", " E D E ", " E A E ", " E   E ", "BEDDDEB",
                    " AEEEA ", "B     B", "B     B", "B     B", "BD   DB",
                    " AEEEA ", "BD   DB", "AA C AA", "A  B  A", "AD B DA",
                    " AEEEA ", "B     B", "B     B", "B     B", "BD   DB",
                    " DAAAD ", " E D E ", " E A E ", " E   E ", "BEDDDEB",
                    "       ", "  BBB  ", "  BAB  ", "  BAB  ", " BBABB ",
                },
                cells(
                    "A=MESH,B=REINFORCEMENT,C=SHEET:SuperconductorUEVBase,D=FRAME:SuperconductorUHVBase,E=GLASS"
                )
            )
        );
        return m;
    }

    private static Map<String, TowerDef> moduleTowersCache;

    private static synchronized Map<String, TowerDef> moduleTowers() {
        if (moduleTowersCache == null) {
            Map<String, TowerDef> all = buildTowers();
            all.putAll(extensionTowers());
            moduleTowersCache = all;
        }
        return moduleTowersCache;
    }

    private static Map<String, TowerDef> extensionTowers() {
        Map<String, TowerDef> m = new LinkedHashMap<>();
        final String[] shape = {
            "       ", " BBCBB ", " AACAA ", "   C   ", "   C   ", "   C   ", " AACAA ",
            " AAAAA ", "BBBCBBB", "ABD DBA", " BD DB ", " BD DB ", " BD DB ", "ABD DBA",
            " A   A ", "BBCCCBB", "AD   DA", " DCCCD ", " D   D ", " DCCCD ", "AD   DA",
            " A   A ", "CCCBCCC", "C  C  C", "C CCC C", "C     C", "C CCC C", "C  C  C",
            " A   A ", "BBCCCBB", "AD   DA", " DCCCD ", " D   D ", " DCCCD ", "AD   DA",
            " AAAAA ", "BBBCBBB", "ABD DBA", " BD DB ", " BD DB ", " BD DB ", "ABD DBA",
            "       ", " BBCBB ", " AACAA ", "   C   ", "   C   ", "   C   ", " AACAA ",
        };
        m.put(
            "nanochip_exotic_organizer",
            new TowerDef(
                7,
                7,
                shape.clone(),
                cells("A=FRAME:Orichalcum,B=MESH,C=REINFORCEMENT,D=GLASS")
            )
        );
        m.put(
            "nanochip_cosmic_organizer",
            new TowerDef(
                7,
                7,
                shape.clone(),
                cells("A=FRAME:Infuscolium,B=MESH,C=REINFORCEMENT,D=GLASS")
            )
        );
        m.put(
            "nanochip_supracausal_organizer",
            new TowerDef(
                7,
                7,
                shape.clone(),
                cells("A=FRAME:Taranium,B=MESH,C=REINFORCEMENT,D=GLASS")
            )
        );
        return m;
    }

    public static TraceabilityPredicate nanochipHatches() {
        return HatchPredicates.lowCostAbilities(PartAbility.IMPORT_ITEMS)
            .setMinGlobalLimited(0)
            .or(
                HatchPredicates.lowCostAbilities(PartAbility.EXPORT_ITEMS)
                    .setMinGlobalLimited(0)
            )
            .or(
                HatchPredicates.lowCostAbilities(PartAbility.IMPORT_FLUIDS)
                    .setMinGlobalLimited(0)
            )
            .or(
                HatchPredicates.lowCostAbilities(PartAbility.EXPORT_FLUIDS)
                    .setMinGlobalLimited(0)
            )
            .or(
                HatchPredicates.lowCostAbilities(PartAbility.INPUT_ENERGY)
                    .setMinGlobalLimited(0)
                    .setMaxGlobalLimited(2)
            )
            .or(
                HatchPredicates.lowCostAbilities(PartAbility.INPUT_LASER)
                    .setMinGlobalLimited(0)
                    .setMaxGlobalLimited(1)
            )
            .or(
                HatchPredicates.lowCostAbilities(ThreadHatchMachines.THREAD_HATCH)
                    .setMinGlobalLimited(0)
                    .setMaxGlobalLimited(1)
            )
            .or(OverclockHatches.predicate())
            .or(AccelerateHatches.predicate());
    }

    public static TraceabilityPredicate moduleHatches() {
        return HatchPredicates.lowCostAbilities(PartAbility.IMPORT_ITEMS)
            .setMinGlobalLimited(0)
            .or(
                HatchPredicates.lowCostAbilities(PartAbility.EXPORT_ITEMS)
                    .setMinGlobalLimited(0)
            )
            .or(
                HatchPredicates.lowCostAbilities(PartAbility.IMPORT_FLUIDS)
                    .setMinGlobalLimited(0)
            )
            .or(
                HatchPredicates.lowCostAbilities(PartAbility.EXPORT_FLUIDS)
                    .setMinGlobalLimited(0)
            );
    }

    static Block block(BlockEntry<? extends Block> entry) {
        return entry.get();
    }

    private static TraceabilityPredicate meshOnly() {
        return blocks(block(NanochipBlocks.MESH_INTERFACE_CASING));
    }

    private static TraceabilityPredicate vacuumHatches() {
        List<Block> list = new ArrayList<>(2);
        addVacuumBlock(list, NanochipMachines.VACUUM_INPUT_HATCH);
        addVacuumBlock(list, NanochipMachines.VACUUM_OUTPUT_HATCH);
        if (list.isEmpty()) {
            for (String id : VACUUM_HATCH_IDS) {
                Block b = BuiltInRegistries.BLOCK.get(new ResourceLocation(id));
                if (b != Blocks.AIR) {
                    list.add(b);
                }
            }
        }
        if (list.isEmpty()) {
            throw new IllegalStateException(
                "真空传送带仓不存在（" + Arrays.toString(VACUUM_HATCH_IDS) + "）⇒ H 位的「≥1 个真空传送带仓」无从判定"
            );
        }
        if (GTLModularConfig.isNanochipSimpleLogistics()) {
            return blocks(list.toArray(new Block[0])).setMinGlobalLimited(0);
        }
        return vacuumHatchesVanilla(list);
    }

    private static TraceabilityPredicate vacuumHatchesVanilla(List<Block> list) {
        return blocks(list.toArray(new Block[0])).setMinGlobalLimited(1);
    }

    private static void addVacuumBlock(List<Block> out, MachineDefinition def) {
        if (def != null && def.getBlock() != null && !out.contains(def.getBlock())) {
            out.add(def.getBlock());
        }
    }

    private static TraceabilityPredicate firewall() {
        return blocks(block(NanochipBlocks.FIREWALL_PROJECTION_CASING));
    }

    private static TraceabilityPredicate reinforcement() {
        return blocks(block(NanochipBlocks.REINFORCEMENT_CASING));
    }

    private static TraceabilityPredicate matrix() {
        return blocks(block(NanochipBlocks.COMPUTATIONAL_MATRIX_CASING));
    }

    private static TraceabilityPredicate glass() {
        // 复合体玻璃由 GTL Additions 3.6.2+ 提供，延迟解析避免注册顺序问题。
        return AddCompatBlocks.glassPredicate();
    }

    private static TraceabilityPredicate naquadahFrame() {
        return frames(GTMaterials.Naquadah);
    }

    private static boolean buildingModulePattern;

    private static TraceabilityPredicate hatchOrCasing(TraceabilityPredicate hatches) {
        // 为什么必须追加：GTCEu 的 BlockPattern.getPreview 按 SimplePredicate.previewCount 分四趟挑
        return hatches.or(meshOnly())
            .or(
                buildingModulePattern
                // 【为什么必须分开】下面那条"14 台模块主机候选表"是给**主机 H 位**用的
                    ? HatchPredicates.previewAbilitiesForModule(
                        HatchPredicates.NAC_HATCH_ABILITIES
                    ) :
                    HatchPredicates.previewAbilities(
                        HatchPredicates.NAC_HATCH_ABILITIES
                    )
            );
    }

    private static TraceabilityPredicate ignoredSlots() {
        return meshOnly()
            .or(
                custom(
                    state -> {
                        if (
                            state.getBlockState()
                                .is(block(NanochipBlocks.MESH_INTERFACE_CASING))
                        ) {
                            return true;
                        }
                        BlockPos pos = state.getPos();
                        MetaMachine machine = MetaMachine.getMachine(state.getWorld(), pos);
                        return machine instanceof IMultiPart;
                    },
                    () -> new BlockInfo[] {
                        BlockInfo.fromBlockState(
                            block(NanochipBlocks.MESH_INTERFACE_CASING)
                                .defaultBlockState()
                        )
                    }
                )
            );
    }

    private static TraceabilityPredicate moduleSlots(TraceabilityPredicate hatches) {
        List<IMachineBlock> accepted = new ArrayList<>();
        for (MultiblockMachineDefinition def : NanochipMachines.NANOCHIP_MODULES.values()) {
            if (def != null && def.get() != null) {
                accepted.add(def.get());
            }
        }
        TraceabilityPredicate blockPart;
        if (accepted.isEmpty()) {
            blockPart = meshOnly();
        } else {
            // （字节码：把 common 全搬进 limited 后逐个 `putfield SimplePredicate.maxCount`），
            // 而 GTCEu 的全局计数**以 SimplePredicate 实例为键**。所以这一行必须写在
            // 字节码证据（gtceu-1.20.1-1.4.4 `BlockPattern.autoBuild`）：
            // · 偏移 1002：只有 limited 里一个都不可满足时，才回落到 `TraceabilityPredicate.common`。
            // 而 `TraceabilityPredicate.setMaxGlobalLimited(int)` 的字节码是**无条件**把该判据的 `common`
            // `or(other)` 的字节码是"拷贝 this 后追加 other" ⇒ **左边在前**，顺序可控。
            // 给机壳那一支设一个**永不可能触发**的上限：F 位一共就 `countOf('F')` 格，
            // （必须用 `Math.max(1, …)`：`setMaxGlobalLimited(0)` 会把 maxCount 设成 0，
            // 那样任何一格机壳都过不了判定 ⇒ 结构永远不成形。这条 API 没有 `>0` 守卫，字节码已核。）
            blockPart = meshOnly()
                .setMaxGlobalLimited(
                    Math.max(1, NanochipStructureSections.countOf(MODULE_SLOT))
                )
                .or(
                    blocks(accepted.toArray(new IMachineBlock[0]))
                        .setMaxGlobalLimited(15)
                )
                // （那 5×5 由 'B' 位强制 = 平台本体：本来就必须有，也正是"正方形"的来源）
                .or(air());
        }
        return blockPart.setSlotName(MODULE_SLOT_NAME).or(hatches);
    }

    public static List<BlockPos> moduleSlotsOf(MultiblockState state) {
        return NanochipStructureSections.moduleSlotsOf(state);
    }

    public record ModuleControllerSlot(String moduleId, BlockPos offset, Direction front) {}

    public static List<ModuleControllerSlot> moduleControllerOffsets() {
        return NanochipStructureSections.moduleControllerOffsets();
    }

    public static final boolean NAC_MODULE_SLOTS_CANONICAL_MINUS_Z = NanochipStructureSections.NAC_MODULE_SLOTS_CANONICAL_MINUS_Z;

    private static String[][] buildModuleAisles(MultiblockMachineDefinition def) {
        TowerDef tower = towerOf(def);
        int height = tower == null ? MOD_H : tower.height();
        String[] layers = rotate180(MOD_LAYERS, MOD_H, MOD_D);
        String[] towerSlices = tower == null ? null : rotate180(tower.slices(), tower.rows(), MOD_D);
        String[] flat = new String[MOD_D * height];
        for (int z = 0; z < MOD_D; z++) {
            for (int r = 0; r < MOD_H; r++) {
                flat[z * height + r] = layers[z * MOD_H + r];
            }
            if (tower != null) {
                for (int y = 0; y < tower.rows(); y++) {
                    int row = 2 + tower.offsetY() - y;
                    if (row < 0 || row >= height) {
                        throw new IllegalStateException(
                            "塔身行号越界：patternRow=" + row + "（模块 " + tower.offsetY() + " 层 / height=" + height + "）"
                        );
                    }
                    if (row < MOD_H) {
                        continue;
                    }
                    flat[z * height + row] = towerSlices[z * tower.rows() + y];
                }
            }
        }
        // 不是 NAC 那种 `"行号,左填充,内容"` 紧凑字面量 ⇒ 必须调用 **4 参重载**。
        return decode(flat, height, MOD_W, MOD_D);
    }

    public static BlockPattern build(MultiblockMachineDefinition def) {
        TraceabilityPredicate hatches = nanochipHatches();
        String[][] aisles = openTowerSpace(decode(NAC_SLICES, NAC_H, NAC_W));
        FactoryBlockPattern factory = FactoryBlockPattern.start();
        for (String[] aisle : aisles) {
            factory = factory.aisle(aisle);
        }
        // 改前是 `where(AIR, air())`，即"整座 63×49×63 包围盒里所有空格都必须真空"。它把
        // `FactoryBlockPattern.<init>` 字节码 offset 179–196：`bipush 32` → `Character.valueOf`
        factory = factory.where(AIR, any());
        // ② 防止有人删掉这一行之后 `K` 变成"未登记字符"（那会让 blockMatches 里出现 null ⇒ NPE）。
        factory = factory.where(TOWER_SPACE, any());
        factory = factory.where(FIREWALL, firewall());
        factory = factory.where(MESH, meshOnly());
        factory = factory.where(REINFORCEMENT, reinforcement());
        factory = factory.where(FRAME, naquadahFrame());
        factory = factory.where(GLASS, glass());
        factory = factory.where(MATRIX, matrix());
        factory = factory.where(MODULE_SLOT, moduleSlots(hatches));
        factory = factory.where(HATCH, hatchOrCasing(hatches).or(vacuumHatches()));
        factory = factory.where(IGNORED, any());
        factory = factory.where(CONTROLLER, controller(blocks(def.get())));
        return factory.build();
    }

    private static String[][] openTowerSpace(String[][] aisles) {
        int height = aisles[0].length;
        int width = aisles[0][0].length();
        List<int[]> centres = new ArrayList<>();
        for (int z = 0; z < aisles.length; z++) {
            for (int row = 0; row < height; row++) {
                for (int x = 0; x < width; x++) {
                    if (aisles[z][row].charAt(x) != MODULE_SLOT) {
                        continue;
                    }
                    for (int[] d : new int[][] { { 3, 0 }, { -3, 0 }, { 0, 3 }, { 0, -3 } }) {
                        int cx = x - d[0];
                        int cz = z - d[1];
                        boolean ok = cx >= 0 && cz >= 0 && cx < width && cz < aisles.length;
                        for (int[] e : new int[][] { { 3, 0 }, { -3, 0 }, { 0, 3 }, { 0, -3 } }) {
                            int nx = cx + e[0];
                            int nz = cz + e[1];
                            ok &= nx >= 0 && nz >= 0 && nx < width && nz < aisles.length &&
                                aisles[nz][row].charAt(nx) == MODULE_SLOT;
                        }
                        if (ok) {
                            centres.add(new int[] { cx, row, cz });
                        }
                    }
                }
            }
        }
        List<int[]> uniq = new ArrayList<>();
        for (int[] c : centres) {
            boolean dup = false;
            for (int[] u : uniq) {
                if (u[0] == c[0] && u[1] == c[1] && u[2] == c[2]) {
                    dup = true;
                    break;
                }
            }
            if (!dup) {
                uniq.add(c);
            }
        }
        if (uniq.size() != 12) {
            throw new IllegalStateException("基座应为 12 个，实为 " + uniq.size() + "（检查 F 位数据）");
        }
        char[][][] buf = new char[aisles.length][height][];
        for (int z = 0; z < aisles.length; z++) {
            for (int row = 0; row < height; row++) {
                buf[z][row] = aisles[z][row].toCharArray();
            }
        }
        int opened = 0;
        for (int[] c : uniq) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dx = -3; dx <= 3; dx++) {
                    for (int row = c[1] + 1; row <= c[1] + TOWER_SPACE_H; row++) {
                        if (row >= height) {
                            throw new IllegalStateException(
                                "塔身超出图案高度：row " + row + " >= " + height
                            );
                        }
                        char old = buf[c[2] + dz][row][c[0] + dx];
                        if (old != AIR) {
                            throw new IllegalStateException(
                                String.format(
                                    "塔身空间里原版不是空气：基座(%d,%d) x=%d z=%d row=%d 字符='%c'",
                                    c[0], c[2], c[0] + dx, c[2] + dz, row, old
                                )
                            );
                        }
                        buf[c[2] + dz][row][c[0] + dx] = TOWER_SPACE;
                        opened++;
                    }
                }
            }
        }
        String[][] out = new String[aisles.length][height];
        for (int z = 0; z < aisles.length; z++) {
            for (int row = 0; row < height; row++) {
                out[z][row] = new String(buf[z][row]);
            }
        }

        return out;
    }

    private static String[] rotate180(String[] slices, int rows, int sliceCount) {
        String[] out = new String[slices.length];
        for (int z = 0; z < sliceCount; z++) {
            int z2 = sliceCount - 1 - z;
            for (int y = 0; y < rows; y++) {
                String row = slices[z * rows + y];
                StringBuilder sb = new StringBuilder(MOD_W);
                for (int x = MOD_W - 1; x >= 0; x--) {
                    sb.append(x < row.length() ? row.charAt(x) : ' ');
                }
                out[z2 * rows + y] = sb.toString();
            }
        }
        return out;
    }

    public static BlockPattern buildModule(MultiblockMachineDefinition def) {
        TraceabilityPredicate hatches = moduleHatches();
        TowerDef tower = towerOf(def);
        String[][] aisles = buildModuleAisles(def);
        // 只读 aisles（= 紧接着交给 factory.aisle(...) 的同一份字符）⇒ 零重复几何、不可能与图案脱节；
        registerModuleIdentityCells(def, aisles, tower);
        FactoryBlockPattern factory = FactoryBlockPattern.start();
        for (String[] aisle : aisles) {
            factory = factory.aisle(aisle);
        }
        factory = factory.where(AIR, air());
        // 只减不加：这一行只让结构**更宽松**，任何原本能成形的状态都不会因此失效。
        buildingModulePattern = true;
        try {
            factory = factory.where(MOD_HATCH, hatchOrCasing(hatches));
        } finally {
            buildingModulePattern = false;
        }
        factory = factory.where(MOD_MESH, meshOnly());
        factory = factory.where(MOD_CORE, reinforcement());
        factory = factory.where(MOD_RING_ANY, any());
        if (tower != null) {
            // （否则塔身仓位会被画成 14 台模块主机方块 = 同上那个症状 ✗）。
            buildingModulePattern = true;
            try {
                for (Map.Entry<Character, TowerCell> e : tower.cells().entrySet()) {
                    TraceabilityPredicate base = predicateFor(e.getValue(), hatches, def);
                    factory = factory.where(e.getKey(), withExtraCandidates(base, e.getValue()));
                }
            } finally {
                buildingModulePattern = false;
            }
        }
        factory = factory.where(CONTROLLER, controller(blocks(def.get())));
        return factory.build();
    }

    private static TowerDef towerOf(MultiblockMachineDefinition def) {
        if (def == null || def.getId() == null) {
            return null;
        }
        return moduleTowers().get(def.getId().getPath());
    }

    private static TraceabilityPredicate predicateFor(
        TowerCell cell, TraceabilityPredicate hatches, MultiblockMachineDefinition def
    ) {
        return switch (cell.role()) {
            case ASSEMBLY -> assemblyLineCasing();
            case MESH -> meshOnly();
            case REINFORCEMENT, REINFORCED_CASING -> reinforcement();
            case GLASS -> glass();
            case FRAME -> blocks(frameBlockOf(cell.material()));
            case SHEET -> blocks(
                blockByCandidates(
                    sheetIdOf(cell.material()),
                    blockIdOf(cell.material()),
                    TWR_SHEET_BLOCK,
                    TWR_FRAME_FALLBACK
                )
            );
            case HATCH -> hatchOrCasing(hatches);
            case UEV_CASING -> blocks(
                blockByCandidates(
                    TWR_UEV_CASING_BLOCK,
                    TWR_ASSEMBLY_BLOCK,
                    "gtlmodular:nanochip_reinforcement_casing"
                )
            );
            case MATRIX_CASING -> blocks(
                blockByCandidates(
                    "gtlmodular:nanochip_computational_matrix_casing",
                    TWR_ASSEMBLY_BLOCK
                )
            );
            // 否则 `base` 与 `extra` 会重复，违反 check_extra_candidates.js ② 的 `BASE ∩ EXTRA = ∅`）。
            case COIL_UHV -> blocks(block(NanochipBlocks.UHV_SOLENOID_SUPERCONDUCTOR_COIL));
            case COIL_UEV -> blocks(block(NanochipBlocks.UEV_SOLENOID_SUPERCONDUCTOR_COIL));
            case CONTROLLER -> controller(blocks(def.get()));
        };
    }

    /** 空数组常量（{@link #extraCandidatesFor} 的空结果，避免每次分配）。 */
    private static final Block[] NO_EXTRA_CANDIDATES = new Block[0];

    private static TraceabilityPredicate withExtraCandidates(
        TraceabilityPredicate base, TowerCell cell
    ) {
        Block[] extra = extraCandidatesFor(cell);
        return extra.length == 0 ? base : base.or(blocks(extra));
    }

    private static Block[] extraCandidatesFor(TowerCell cell) {
        // 非光子物质排斥玻璃等缺失件因此不会出现在预览候选里。
        if (cell != null) {
            return NO_EXTRA_CANDIDATES;
        }
        if (cell == null) {
            return NO_EXTRA_CANDIDATES;
        }
        return switch (cell.role()) {
            case REINFORCED_CASING -> new Block[] { block(NanochipBlocks.NAQUADRIA_REINFORCED_WATER_PLANT_CASING) };
            case MATRIX_CASING -> new Block[] { block(NanochipBlocks.SHIELDED_ACCELERATOR_CASING) };
            case GLASS -> new Block[] { block(NanochipBlocks.NON_PHOTONIC_MATTER_EXCLUSION_GLASS) };
            case SHEET -> sheetmetalExtraOf(cell.material());
            default -> NO_EXTRA_CANDIDATES;
        };
    }

    private static Block[] sheetmetalExtraOf(String material) {
        String s = snake(material);
        if (s == null) {
            return NO_EXTRA_CANDIDATES;
        }
        return switch (s) {
            case "naquadah_alloy" -> new Block[] { block(NanochipBlocks.NAQUADAH_ALLOY_SHEETMETAL) };
            case "superconductor_uev_base" -> new Block[] { block(NanochipBlocks.SUPERCONDUCTOR_UEV_BASE_SHEETMETAL) };
            default -> NO_EXTRA_CANDIDATES;
        };
    }

    private static String snake(String material) {
        if (material == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder(material.length() + 4);
        for (int i = 0; i < material.length(); i++) {
            char c = material.charAt(i);
            if (Character.isUpperCase(c)) {
                boolean prevLower = i > 0 &&
                    (Character.isLowerCase(material.charAt(i - 1)) || Character.isDigit(material.charAt(i - 1)));
                boolean nextLower = i + 1 < material.length() && Character.isLowerCase(material.charAt(i + 1));
                if (sb.length() > 0 && (prevLower || (nextLower && Character.isUpperCase(material.charAt(i - 1))))) {
                    sb.append('_');
                }
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String frameIdOf(String material) {
        String s = snake(material);
        return s == null ? null : "gtceu:" + s + "_frame";
    }

    private static String frameSubstituteOf(String material) {
        return null;
    }

    private static Block frameBlockOf(String material) {
        String sub = frameSubstituteOf(material);
        String[] ids = sub == null ? new String[] {
            frameIdOf(material),
            blockIdOf(material),
            TWR_FRAME_BLOCK,
            TWR_FRAME_FALLBACK
        } : new String[] {
            frameIdOf(material),
            blockIdOf(material),
            sub,
            TWR_FRAME_BLOCK,
            TWR_FRAME_FALLBACK
        };
        Block chosen = blockByCandidates(ids);
        if (sub != null) {
            Block subBlock = BuiltInRegistries.BLOCK.get(new ResourceLocation(sub));
            if (chosen == subBlock) {}
        }
        return chosen;
    }

    private static String blockIdOf(String material) {
        String s = snake(material);
        return s == null ? null : "gtceu:" + s + "_block";
    }

    private static String sheetIdOf(String material) {
        String s = snake(material);
        return s == null ? null : "gtceu:" + s + "_sheetmetal";
    }

    private static Block blockByCandidates(String... ids) {
        for (String id : ids) {
            if (id == null) {
                continue;
            }
            Block b = BuiltInRegistries.BLOCK.get(new ResourceLocation(id));
            if (b != Blocks.AIR) {
                if (!id.equals(ids[0])) {}

                return b;
            }
        }
        throw new IllegalStateException("塔身方块候选链全部不存在：" + Arrays.toString(ids));
    }

    private static TraceabilityPredicate assemblyLineCasing() {
        List<Block> list = new ArrayList<>(TWR_ASSEMBLY_TIERS.length + 2);
        for (String tier : TWR_ASSEMBLY_TIERS) {
            Block b = BuiltInRegistries.BLOCK.get(
                new ResourceLocation(TWR_ASSEMBLY_TIER_PREFIX + tier)
            );
            if (b != Blocks.AIR) {
                list.add(b);
            }
        }
        if (list.isEmpty()) {

            Block b = BuiltInRegistries.BLOCK.get(new ResourceLocation(TWR_ASSEMBLY_BLOCK));
            if (b == Blocks.AIR) {
                throw new IllegalStateException(
                    "部件装配线外壳不存在：" + TWR_ASSEMBLY_TIER_PREFIX + "* / " + TWR_ASSEMBLY_BLOCK
                );
            }
            list.add(b);
        }
        return blocks(list.toArray(new Block[0]));
    }

    static String[][] decode(String[] slices, int height, int width) {
        String[][] out = new String[slices.length][height];
        for (int z = 0; z < slices.length; z++) {
            char[][] buf = new char[height][width];
            for (char[] row : buf) {
                Arrays.fill(row, AIR);
            }
            String slice = slices[z];
            if (slice != null && !slice.isEmpty()) {
                for (String entry : slice.split(";")) {
                    int first = entry.indexOf(',');
                    int row = 0, pad = 0;
                    String content = entry;
                    if (first >= 0) {
                        int second = entry.indexOf(',', first + 1);
                        if (second > first) {
                            row = parseIntOr(entry.substring(0, first), 0);
                            pad = parseIntOr(entry.substring(first + 1, second), 0);
                            content = entry.substring(second + 1);
                        }
                    } else {

                    }
                    if (row < 0 || row >= height) {

                        continue;
                    }
                    int room = width - Math.max(0, pad);
                    if (pad < 0 || room <= 0) {

                        continue;
                    }
                    int len = Math.min(content.length(), room);
                    if (len < content.length()) {
                        GTLModular.LOGGER.error(
                            "[gtlmodular] decode: 内容过长（{} > {}），已截断：\"{}\"",
                            content.length(),
                            room,
                            entry
                        );
                    }
                    content.getChars(0, len, buf[row], pad);
                }
            }
            for (int r = 0; r < height; r++) {
                out[z][r] = new String(buf[r]);
            }
        }
        return out;
    }

    private static int parseIntOr(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (RuntimeException e) {

            return fallback;
        }
    }

    private static String[][] decode(String[] flat, int height, int width, int slices) {
        String[][] out = new String[slices][];
        for (int z = 0; z < slices; z++) {
            out[z] = new String[height];
            for (int r = 0; r < height; r++) {
                out[z][r] = flat[z * height + r];
            }
        }
        return out;
    }

    public static int blockCount() {
        return NanochipStructureSections.blockCount();
    }

    public static List<String> auditStructure(Level level, BlockPos controller, int max) {
        return NanochipStructureSections.auditStructure(level, controller, max);
    }

    public static int[] hostCheckCells() {
        return NanochipStructureSections.hostCheckCells();
    }

    private static final Map<String, int[]> MODULE_IDENTITY_CELLS = new ConcurrentHashMap<>();

    public static int[] moduleIdentityCells(String moduleId) {
        return moduleId == null ? null : MODULE_IDENTITY_CELLS.get(moduleId);
    }

    private static int moduleRoleOf(char ch, TowerDef tower) {
        TowerCell cell = tower == null ? null : tower.cells().get(ch);
        if (cell != null) {
            return switch (cell.role()) {
                case MESH -> NanochipStructureSections.IDENTITY_ROLE_MESH;
                case REINFORCEMENT -> NanochipStructureSections.IDENTITY_ROLE_REINFORCEMENT;
                default -> -1;
            };
        }
        if (ch == MOD_MESH) {
            return NanochipStructureSections.IDENTITY_ROLE_MESH;
        }
        if (ch == MOD_CORE) {
            return NanochipStructureSections.IDENTITY_ROLE_REINFORCEMENT;
        }
        if (ch == AIR) {
            return NanochipStructureSections.IDENTITY_ROLE_AIR;
        }
        return -1;
    }

    private static void registerModuleIdentityCells(
        MultiblockMachineDefinition def, String[][] aisles, TowerDef tower
    ) {
        if (def == null || def.getId() == null || aisles == null) {
            return;
        }
        List<int[]> cells = new ArrayList<>();
        for (int z = 0; z < aisles.length; z++) {
            String[] slice = aisles[z];
            if (slice == null) {
                continue;
            }
            for (int row = 0; row < slice.length; row++) {
                String line = slice[row];
                if (line == null) {
                    continue;
                }
                for (int x = 0; x < line.length(); x++) {
                    int role = moduleRoleOf(line.charAt(x), tower);
                    if (role >= 0) {
                        cells.add(new int[] { x, row, z, role });
                    }
                }
            }
        }
        int[] flat = new int[cells.size() * 4];
        for (int i = 0; i < cells.size(); i++) {
            System.arraycopy(cells.get(i), 0, flat, i * 4, 4);
        }
        MODULE_IDENTITY_CELLS.put(def.getId().getPath(), flat);
    }
}
