package com.gtlmodular.client.renderer.stellar;

import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;

import java.util.Objects;
import java.util.function.Supplier;

@OnlyIn(Dist.CLIENT)
public final class GtlRenderTypes extends RenderType {

    private static ShaderInstance stellarForgeVortexShader;

    /** 惰性取 shader 的状态片：真正用到时 shader 必须已加载。 */
    private static final RenderStateShard.ShaderStateShard STELLAR_FORGE_VORTEX_SHADER = new RenderStateShard.ShaderStateShard(
        () -> Objects.requireNonNull(
            stellarForgeVortexShader,
            "stellar_forge_vortex shader not loaded"
        )
    );

    public static final RenderType STELLAR_FORGE_VORTEX = RenderType.create(
        "stellar_forge_vortex",
        DefaultVertexFormat.POSITION_COLOR_NORMAL,
        VertexFormat.Mode.TRIANGLES,
        262144,
        false,
        false,
        RenderType.CompositeState.builder()
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setDepthTestState(NO_DEPTH_TEST)
            .setCullState(NO_CULL)
            .setShaderState(STELLAR_FORGE_VORTEX_SHADER)
            .setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false)
    );

    private GtlRenderTypes(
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

    public static void setStellarForgeVortexShader(ShaderInstance shader) {
        stellarForgeVortexShader = shader;
    }

    /** shader 未加载时返回 {@code null}（调用方必须判空）。 */
    public static ShaderInstance getStellarForgeVortexShader() {
        return stellarForgeVortexShader;
    }

    public static Supplier<ShaderInstance> stellarForgeVortexShaderSupplier() {
        return () -> stellarForgeVortexShader;
    }
}
