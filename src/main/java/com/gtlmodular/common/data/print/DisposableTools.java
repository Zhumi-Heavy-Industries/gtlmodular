package com.gtlmodular.common.data.print;

public enum DisposableTools {

    CROWBAR("crowbar", "撬棍", "Crowbar", 3, "crowbars"),
    WRENCH("wrench", "扳手", "Wrench", 8, "wrenches"),
    FILE("file", "锉", "File", 4, "files"),
    SAW("saw", "锯", "Saw", 4, "saws"),
    SCREWDRIVER("screwdriver", "螺丝刀", "Screwdriver", 4, "screwdrivers"),
    WIRE_CUTTER("wire_cutter", "剪线钳", "Wire Cutter", 9, "wire_cutters"),
    HAMMER("hammer", "锻造锤", "Hammer", 6, "hammers"),
    MALLET("mallet", "软锤", "Mallet", 6, "mallets"),
    KNIFE("knife", "刀", "Knife", 4, "knives"),
    MORTAR("mortar", "研钵", "Mortar", 4, "mortars");

    public final String path;
    public final String zhName;
    public final String enName;
    public final int consume;
    public final String tagPath;

    DisposableTools(String path, String zhName, String enName, int consume, String tagPath) {
        this.path = path;
        this.zhName = zhName;
        this.enName = enName;
        this.consume = consume;
        this.tagPath = tagPath;
    }

    public String moldId() {
        return "disposable_" + path + "_mold";
    }

    public String fragileItemId() {
        return "fragile_tool:fragile_" + path;
    }
}
