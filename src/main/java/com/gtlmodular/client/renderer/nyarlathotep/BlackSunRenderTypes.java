package com.gtlmodular.client.renderer.nyarlathotep;

import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;

import java.util.Objects;

@OnlyIn(Dist.CLIENT)
public final class BlackSunRenderTypes extends RenderType {

    private static ShaderInstance blackSunShader;

    private static final RenderStateShard.ShaderStateShard BLACK_SUN_SHADER = new RenderStateShard.ShaderStateShard(
        () -> Objects.requireNonNull(
            blackSunShader, "nyarlathotep_black_sun shader not loaded"
        )
    );

    public static final RenderType BLACK_SUN = RenderType.create(
        "nyarlathotep_black_sun",
        DefaultVertexFormat.POSITION_TEX_COLOR,
        VertexFormat.Mode.QUADS,
        4096,
        false,
        false,
        RenderType.CompositeState.builder()
            .setShaderState(BLACK_SUN_SHADER)
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setDepthTestState(NO_DEPTH_TEST)
            .setWriteMaskState(COLOR_WRITE)
            .setCullState(NO_CULL)
            .createCompositeState(false)
    );

    private BlackSunRenderTypes(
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

    public static void setShader(ShaderInstance shader) {
        blackSunShader = shader;
    }

    public static ShaderInstance getShader() {
        return blackSunShader;
    }
}
