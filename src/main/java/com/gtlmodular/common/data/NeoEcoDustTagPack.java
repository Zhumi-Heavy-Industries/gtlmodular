package com.gtlmodular.common.data;

import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.resource.PathPackResources;

import com.gtlmodular.GTLModular;

import java.nio.file.Path;

public final class NeoEcoDustTagPack {

    public static final String DIRECTORY = "datapacks/neoeco_dust_tags";
    private static final String PACK_ID = GTLModular.MOD_ID + ":neoeco_dust_tags";

    private NeoEcoDustTagPack() {}

    public static void addPackFinder(AddPackFindersEvent event) {
        ModList mods = ModList.get();
        if (event.getPackType() != PackType.SERVER_DATA || !mods.isLoaded("neoecoae")) {
            return;
        }
        Path root = mods.getModFileById(GTLModular.MOD_ID).getFile().findResource(DIRECTORY);
        event.addRepositorySource(packs -> packs.accept(create(root)));
    }

    static Pack create(Path root) {
        Pack.ResourcesSupplier resources = id -> new PathPackResources(id, true, root);
        Pack.Info info = Pack.readPackInfo(PACK_ID, resources);
        if (info == null) {
            throw new IllegalStateException("Missing metadata for " + PACK_ID);
        }
        // 固定在 NeoEcoAE 的普通 TOP 配方包之后，使 remove 能覆盖配方包添加的标签。
        return Pack.create(
            PACK_ID,
            info.description(),
            true,
            resources,
            info,
            PackType.SERVER_DATA,
            Pack.Position.TOP,
            true,
            PackSource.BUILT_IN
        );
    }
}
