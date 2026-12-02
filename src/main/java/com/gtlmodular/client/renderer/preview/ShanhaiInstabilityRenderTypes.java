package com.gtlmodular.client.renderer.preview;

import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.lwjgl.opengl.GL11;

@OnlyIn(Dist.CLIENT)
public final class ShanhaiInstabilityRenderTypes extends RenderType {

    private static final TransparencyStateShard ADDITIVE_TRANSPARENCY = new TransparencyStateShard(
        "gtlmodular_shanhai_additive",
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

    public static final RenderType BLACK_CORE = RenderType.create(
        "gtlmodular_shanhai_black_sun_core",
        DefaultVertexFormat.POSITION_COLOR,
        VertexFormat.Mode.QUADS,
        32768,
        false,
        false,
        RenderType.CompositeState.builder()
            .setShaderState(POSITION_COLOR_SHADER)
            .setTransparencyState(NO_TRANSPARENCY)
            .setDepthTestState(new DepthTestStateShard("lequal", GL11.GL_LEQUAL))
            .setWriteMaskState(new WriteMaskStateShard(true, true))
            .setCullState(NO_CULL)
            .createCompositeState(false)
    );

    public static final RenderType GLOW = RenderType.create(
        "gtlmodular_shanhai_instability_glow",
        DefaultVertexFormat.POSITION_COLOR,
        VertexFormat.Mode.QUADS,
        262144,
        false,
        false,
        RenderType.CompositeState.builder()
            .setShaderState(POSITION_COLOR_SHADER)
            .setTransparencyState(ADDITIVE_TRANSPARENCY)
            .setDepthTestState(LEQUAL_DEPTH_TEST)
            .setWriteMaskState(COLOR_WRITE)
            .setCullState(NO_CULL)
            .createCompositeState(false)
    );

    private ShanhaiInstabilityRenderTypes(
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
