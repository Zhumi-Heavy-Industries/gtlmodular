package com.gtlmodular.client.renderer.stellar;

import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;

@OnlyIn(Dist.CLIENT)
public final class StellarVortexRenderTypes extends RenderType {

    private static final TransparencyStateShard ADDITIVE_TRANSPARENCY = new TransparencyStateShard(
        "gtlmodular_stellar_vortex_additive",
        () -> {
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(
                GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE
            );
        },
        () -> {
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
        }
    );

    public static final RenderType NEBULA = RenderType.create(
        "gtlmodular_stellar_vortex_nebula",
        DefaultVertexFormat.POSITION_TEX_COLOR,
        VertexFormat.Mode.QUADS,
        262144,
        false,
        false,
        RenderType.CompositeState.builder()
            .setShaderState(POSITION_COLOR_TEX_SHADER)
            .setTransparencyState(ADDITIVE_TRANSPARENCY)
            .setDepthTestState(NO_DEPTH_TEST)
            .setWriteMaskState(COLOR_WRITE)
            .setCullState(NO_CULL)
            .createCompositeState(false)
    );

    private StellarVortexRenderTypes(
        String name,
        VertexFormat format,
        VertexFormat.Mode mode,
        int bufferSize,
        boolean affectsCrumbling,
        boolean sortOnUpload,
        Runnable setupState,
        Runnable clearState
    ) {
        super(
            name,
            format,
            mode,
            bufferSize,
            affectsCrumbling,
            sortOnUpload,
            setupState,
            clearState
        );
    }
}
