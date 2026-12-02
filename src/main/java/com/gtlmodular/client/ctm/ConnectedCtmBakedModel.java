package com.gtlmodular.client.ctm;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;

import com.gtlmodular.GTLModular;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;

public final class ConnectedCtmBakedModel implements BakedModel {

    public static final ModelProperty<Long> CTM_MASK = new ModelProperty<>();

    private static final int FACE_COUNT = 6;
    private static final int BITS_PER_FACE = 8;
    private static final int FACE_MASK = 0xFF;

    private static final int[] ORTHO_BITS = { 0, 2, 4, 6 };
    private static final int[] DIAG_BITS = { 1, 3, 5, 7 };

    private static final int QUADRANTS = 4;

    private final BakedModel delegate;
    private final Block block;
    private final String spritePrefix;
    private final boolean compact;
    private final boolean tileGroup;
    private final int variantCount;
    private final CtmFaceFrame frame;

    /** 基础（= 变体 0 所对应的）每面 quad，仅在解析期使用。 */
    private final BakedQuad[] baseQuad = new BakedQuad[FACE_COUNT];

    private final SubQuad[][] subTemplates = new SubQuad[FACE_COUNT][];

    /** 基础贴图（= 第 0 格那张），用于缺失变体的回退。 */
    private TextureAtlasSprite baseSprite;

    private volatile List<BakedQuad>[] variantQuads;
    private volatile List<BakedQuad>[] compactSubQuads;
    private volatile boolean resolved;
    private volatile boolean warned;
    private volatile int missed;
    private static final int MAX_LAZY_ATTEMPTS = 20;
    private final AtomicInteger diagGetModelData = new AtomicInteger(0);
    private final AtomicInteger diagGetQuads = new AtomicInteger(0);
    private volatile int lazyAttempts;
    private volatile long lastLazyAttemptAt;

    static volatile Consumer<ConnectedCtmBakedModel> lazyResolver;

    private volatile String spriteNamespace;

    public ConnectedCtmBakedModel(
        BakedModel delegate,
        Block block,
        String spritePrefix,
        boolean compact,
        BlockState frameState,
        boolean tileGroup
    ) {
        this.delegate = delegate;
        this.block = block;
        this.spritePrefix = spritePrefix;
        this.compact = compact;
        this.tileGroup = tileGroup;
        this.variantCount = compact ? CtmConnectivity.COMPACT_TILES : CtmConnectivity.CTM_TILES;
        this.frame = CtmFaceFrame.derive(delegate, frameState);
    }

    public Dump describe() {
        return new Dump(this.block, this.spritePrefix, this.variantCount, this.frame.complete());
    }

    public boolean fullyResolved() {
        return this.resolved;
    }

    public int missedSprites() {
        return this.missed;
    }

    public String spriteNamespace() {
        return this.spriteNamespace;
    }

    public boolean frameComplete() {
        return this.frame.complete();
    }

    public record Dump(Block block, String spritePrefix, int variantCount, boolean frameComplete) {}

    @Override
    public ModelData getModelData(
        BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data
    ) {
        if (!this.frame.complete()) {
            return data; // 帧未知 ⇒ 不提供连接信息 ⇒ 回退第 0 格
        }
        long packed = 0L;
        for (Direction face : Direction.values()) {
            int mask = computeMask(level, pos, face);
            packed |= (long) (mask & FACE_MASK) << (face.ordinal() * BITS_PER_FACE);
        }
        if (diagGetModelData.getAndDecrement() > 0) {}

        return data.derive().with(CTM_MASK, packed).build();
    }

    private int computeMask(BlockAndTintGetter level, BlockPos pos, Direction face) {
        Direction rightDir = this.frame.rightOf(face);
        Direction upDir = this.frame.upOf(face);
        if (rightDir == null || upDir == null) {
            return 0;
        }
        int mask = 0;
        for (int p : ORTHO_BITS) {
            if (isSame(level, pos, rightDir, upDir, p)) {
                mask |= 1 << p;
            }
        }
        // 规格 §3.3 明确：对角位"只在两条边都连通时被读"，所以 5 格方案**必须**查全 8 位。
        if (!this.compact && CtmConnectivity.singletonIndex(mask) >= 0) {
            return mask; // 47 格：对角不可能改变结果 ⇒ 省 4 次查询
        }
        for (int p : DIAG_BITS) {
            if (isSame(level, pos, rightDir, upDir, p)) {
                mask |= 1 << p;
            }
        }
        return mask;
    }

    private boolean isSame(
        BlockAndTintGetter level, BlockPos pos, Direction rightDir, Direction upDir, int p
    ) {
        int sr = CtmConnectivity.STEP_RIGHT[p];
        int su = CtmConnectivity.STEP_UP[p];
        int dx = sr * rightDir.getStepX() + su * upDir.getStepX();
        int dy = sr * rightDir.getStepY() + su * upDir.getStepY();
        int dz = sr * rightDir.getStepZ() + su * upDir.getStepZ();
        if (dx == 0 && dy == 0 && dz == 0) {
            return false;
        }
        BlockPos neighbour = pos.offset(dx, dy, dz);
        BlockState state = level.getBlockState(neighbour);
        if (state.is(this.block)) {
            return true;
        }
        if (!this.tileGroup) {
            return false;
        }
        return CtmHullGroup.rendersMeshCasingTile(level, neighbour, state);
    }

    @Override
    public List<BakedQuad> getQuads(
        BlockState state,
        Direction side,
        RandomSource rand,
        ModelData data,
        RenderType renderType
    ) {
        if (side == null) {
            return this.delegate.getQuads(state, side, rand, data, renderType);
        }
        if (!this.resolved) {
            maybeResolveLazily();
        }
        List<BakedQuad>[] variants = this.variantQuads;
        if (variants == null) {
            return this.delegate.getQuads(state, side, rand, data, renderType);
        }
        Long packed = data == null ? null : data.get(CTM_MASK);
        if (packed == null) {
            if (diagGetQuads.getAndDecrement() > 0) {}

            return this.delegate.getQuads(state, side, rand, data, renderType);
        }
        int mask = (int) ((packed >>> (side.ordinal() * BITS_PER_FACE)) & FACE_MASK);
        if (Integer.bitCount(mask) >= 3 && diagGetQuads.getAndDecrement() > 0) {}

        if (this.compact) {
            return compactQuads(state, side, rand, data, renderType, mask, variants);
        }
        int index = CtmConnectivity.ctmIndex(mask);
        List<BakedQuad> quads = variants[side.ordinal() * this.variantCount + index];
        return quads != null ? quads : this.delegate.getQuads(state, side, rand, data, renderType);
    }

    private String choice(int mask) {
        if (!this.compact) {
            return "tile " + CtmConnectivity.ctmIndex(mask);
        }
        if (mask == 0x00 || mask == FACE_MASK) {
            return "整面 tile " + CtmConnectivity.compactWholeSprite(mask);
        }
        StringBuilder sb = new StringBuilder("四象限 ");
        for (int hu = 0; hu < 2; hu++) {
            for (int hv = 0; hv < 2; hv++) {
                sb.append(CtmConnectivity.compactQuadrantSprite(mask, hu, hv)).append(' ');
            }
        }
        return sb.toString().trim();
    }

    private List<BakedQuad> compactQuads(
        BlockState state,
        Direction side,
        RandomSource rand,
        ModelData data,
        RenderType renderType,
        int mask,
        List<BakedQuad>[] variants
    ) {
        if (mask == 0x00 || mask == FACE_MASK) {
            List<BakedQuad> whole = variants[side.ordinal() * this.variantCount +
                CtmConnectivity.compactWholeSprite(mask)];
            if (whole != null && !whole.isEmpty()) {
                return whole;
            }
        } else {
            List<BakedQuad>[] subs = this.compactSubQuads;
            if (subs != null) {
                List<BakedQuad> out = new ArrayList<>(QUADRANTS);
                for (int hu = 0; hu < 2; hu++) {
                    for (int hv = 0; hv < 2; hv++) {
                        int v = CtmConnectivity.compactQuadrantSprite(mask, hu, hv);
                        List<BakedQuad> one = subs[(side.ordinal() * this.variantCount + v) * QUADRANTS + hu * 2 + hv];
                        if (one != null && !one.isEmpty()) {
                            out.addAll(one);
                        }
                    }
                }
                if (out.size() == QUADRANTS) {
                    return out;
                }
            }
        }
        // 兜底：整面选格（旧逻辑）→ 再不行交给原模型。**任何情况下都不返回空表**（否则面上留洞）。
        List<BakedQuad> fallback = variants[side.ordinal() * this.variantCount + CtmConnectivity.compactIndex(mask)];
        return fallback != null ? fallback : this.delegate.getQuads(state, side, rand, data, renderType);
    }

    private void maybeResolveLazily() {
        Consumer<ConnectedCtmBakedModel> resolver = lazyResolver;
        if (resolver == null || this.lazyAttempts >= MAX_LAZY_ATTEMPTS) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastLazyAttemptAt < 1000L) {
            return;
        }
        this.lastLazyAttemptAt = now;
        this.lazyAttempts++;
        try {
            resolver.accept(this);
        } catch (Throwable ignored) {}
    }

    @SuppressWarnings("unchecked")
    public boolean resolve(
        Function<ResourceLocation, TextureAtlasSprite> atlas, BlockState frameState
    ) {
        if (this.resolved) {
            return true;
        }
        for (Direction face : Direction.values()) {
            List<BakedQuad> quads = this.delegate.getQuads(frameState, face, RandomSource.create(42L));
            if (quads.isEmpty()) {
                return false;
            }
            this.baseQuad[face.ordinal()] = quads.get(0);
            this.subTemplates[face.ordinal()] = this.compact ? buildSubQuads(quads.get(0)) : null;
        }
        this.baseSprite = this.baseQuad[0].getSprite();

        List<BakedQuad>[] built = new List[FACE_COUNT * this.variantCount];
        TextureAtlasSprite[] chosen = new TextureAtlasSprite[this.variantCount];
        int missing = 0;
        String firstMissing = null;
        TextureAtlasSprite zero = null;
        for (int v = 0; v < this.variantCount; v++) {
            TextureAtlasSprite sprite = lookup(atlas, v);
            if (isMissing(sprite)) {
                missing++;
                if (firstMissing == null) {
                    firstMissing = this.spritePrefix + "/" + v;
                }
                if (zero == null && v != 0) {
                    zero = lookup(atlas, 0);
                }
                sprite = (zero != null && !isMissing(zero)) ? zero : this.baseSprite;
            }
            chosen[v] = sprite;
            for (Direction face : Direction.values()) {
                built[face.ordinal() * this.variantCount + v] = List
                    .of(retexture(this.baseQuad[face.ordinal()], sprite));
            }
        }
        this.missed = missing;
        this.variantQuads = built;
        if (this.compact) {
            this.compactSubQuads = buildCompactSubQuads(chosen);
        }
        if (missing == 0) {
            this.resolved = true;
            this.lazyAttempts = 0;
            return true;
        }
        if (!this.warned) {
            this.warned = true;
        }
        return false;
    }

    private TextureAtlasSprite lookup(Function<ResourceLocation, TextureAtlasSprite> atlas, int v) {
        String hit = this.spriteNamespace;
        if (hit != null) {
            return atlas.apply(new ResourceLocation(hit, this.spritePrefix + "/" + v));
        }
        TextureAtlasSprite sprite = atlas.apply(new ResourceLocation(GTLModular.MOD_ID, this.spritePrefix + "/" + v));
        if (!isMissing(sprite)) {
            this.spriteNamespace = GTLModular.MOD_ID;
            return sprite;
        }
        sprite = atlas.apply(new ResourceLocation("minecraft", this.spritePrefix + "/" + v));
        if (!isMissing(sprite)) {
            this.spriteNamespace = "minecraft";
        }
        return sprite;
    }

    static boolean isMissing(TextureAtlasSprite sprite) {
        return sprite == null || sprite.contents().name().getPath().equals("missingno");
    }

    public static BakedQuad retexture(BakedQuad base, TextureAtlasSprite to) {
        TextureAtlasSprite from = base.getSprite();
        int[] vertices = base.getVertices().clone();
        int stride = vertices.length / 4;
        float u0 = from.getU0();
        float v0 = from.getV0();
        float du = from.getU1() - u0;
        float dv = from.getV1() - v0;
        for (int i = 0; i < 4; i++) {
            int b = i * stride;
            float u = Float.intBitsToFloat(vertices[b + 4]);
            float v = Float.intBitsToFloat(vertices[b + 5]);
            float su = du == 0.0F ? 0.0F : (u - u0) / du;
            float sv = dv == 0.0F ? 0.0F : (v - v0) / dv;
            vertices[b + 4] = Float.floatToRawIntBits(to.getU(snapSixteenth(su) * 16.0D));
            vertices[b + 5] = Float.floatToRawIntBits(to.getV(snapSixteenth(sv) * 16.0D));
        }
        return new BakedQuad(
            vertices, base.getTintIndex(), base.getDirection(), to, base.isShade()
        );
    }

    /** 落在 1/16 网格上的 UV 吸附回去（cube_all 的角点正好在网格上）；否则原样保留。 */
    private static float snapSixteenth(float s) {
        float t = s * 16.0F;
        float r = Math.round(t);
        return Math.abs(t - r) < 1.0E-3F ? r / 16.0F : s;
    }

    private static final class SubQuad {

        private final float[] pos = new float[12];
        private final float[] st = new float[8];
    }

    private static SubQuad[] buildSubQuads(BakedQuad base) {
        int[] data = base.getVertices();
        if (data.length < 32 || data.length % 4 != 0) {
            return null;
        }
        int stride = data.length / 4;
        TextureAtlasSprite from = base.getSprite();
        float u0 = from.getU0();
        float v0 = from.getV0();
        float du = from.getU1() - u0;
        float dv = from.getV1() - v0;
        if (du == 0.0F || dv == 0.0F) {
            return null;
        }
        float[] px = new float[4];
        float[] py = new float[4];
        float[] pz = new float[4];
        int[] ai = new int[4];
        int[] bi = new int[4];
        int[] seen = new int[4];
        for (int i = 0; i < 4; i++) {
            int o = i * stride;
            px[i] = Float.intBitsToFloat(data[o]);
            py[i] = Float.intBitsToFloat(data[o + 1]);
            pz[i] = Float.intBitsToFloat(data[o + 2]);
            float u = Float.intBitsToFloat(data[o + 4]);
            float v = Float.intBitsToFloat(data[o + 5]);
            int a = Math.round((u - u0) / du);
            int b = Math.round((v - v0) / dv);
            if (a < 0 || a > 1 || b < 0 || b > 1) {
                return null;
            }
            ai[i] = a;
            bi[i] = b;
            seen[a * 2 + b]++;
        }
        for (int c : seen) {
            if (c != 1) {
                return null;
            }
        }
        SubQuad[] out = new SubQuad[QUADRANTS];
        for (int hu = 0; hu < 2; hu++) {
            for (int hv = 0; hv < 2; hv++) {
                SubQuad quad = new SubQuad();
                for (int i = 0; i < 4; i++) {
                    float s = (ai[i] == 0) ? 0.5F * hu : 0.5F * hu + 0.5F;
                    float t = (bi[i] == 0) ? 0.5F * hv : 0.5F * hv + 0.5F;
                    quad.st[i * 2] = s;
                    quad.st[i * 2 + 1] = t;
                    float x = 0.0F;
                    float y = 0.0F;
                    float z = 0.0F;
                    for (int j = 0; j < 4; j++) {
                        float w = (ai[j] == 1 ? s : 1.0F - s) * (bi[j] == 1 ? t : 1.0F - t);
                        x += w * px[j];
                        y += w * py[j];
                        z += w * pz[j];
                    }
                    quad.pos[i * 3] = x;
                    quad.pos[i * 3 + 1] = y;
                    quad.pos[i * 3 + 2] = z;
                }
                out[hu * 2 + hv] = quad;
            }
        }
        return out;
    }

    private static BakedQuad bakeSubQuad(
        BakedQuad base, SubQuad template, TextureAtlasSprite sprite
    ) {
        int[] from = base.getVertices();
        int stride = from.length / 4;
        int[] out = new int[from.length];
        for (int i = 0; i < 4; i++) {
            // 避免"同一个面被切成 4 份后每份自带一套颜色"（规格 §5 在 1.20 上无法逐顶点照搬，§7.4）。
            System.arraycopy(from, i * stride, out, i * stride, stride);
            out[i * stride] = Float.floatToRawIntBits(template.pos[i * 3]);
            out[i * stride + 1] = Float.floatToRawIntBits(template.pos[i * 3 + 1]);
            out[i * stride + 2] = Float.floatToRawIntBits(template.pos[i * 3 + 2]);
            out[i * stride + 4] = Float.floatToRawIntBits(sprite.getU(template.st[i * 2] * 16.0D));
            out[i * stride + 5] = Float.floatToRawIntBits(sprite.getV(template.st[i * 2 + 1] * 16.0D));
        }
        return new BakedQuad(out, base.getTintIndex(), base.getDirection(), sprite, base.isShade());
    }

    @SuppressWarnings("unchecked")
    private List<BakedQuad>[] buildCompactSubQuads(TextureAtlasSprite[] sprites) {
        for (Direction face : Direction.values()) {
            if (this.subTemplates[face.ordinal()] == null) {
                return null;
            }
        }
        List<BakedQuad>[] subs = new List[FACE_COUNT * this.variantCount * QUADRANTS];
        for (int v = 0; v < this.variantCount; v++) {
            TextureAtlasSprite sprite = sprites[v] != null ? sprites[v] : this.baseSprite;
            for (Direction face : Direction.values()) {
                BakedQuad base = this.baseQuad[face.ordinal()];
                SubQuad[] tpl = this.subTemplates[face.ordinal()];
                for (int q = 0; q < QUADRANTS; q++) {
                    subs[(face.ordinal() * this.variantCount + v) * QUADRANTS + q] = List
                        .of(bakeSubQuad(base, tpl[q], sprite));
                }
            }
        }
        return subs;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand) {
        return this.delegate.getQuads(state, side, rand);
    }

    @Override
    public boolean useAmbientOcclusion() {
        return this.delegate.useAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return this.delegate.isGui3d();
    }

    @Override
    public boolean usesBlockLight() {
        return this.delegate.usesBlockLight();
    }

    @Override
    public boolean isCustomRenderer() {
        return this.delegate.isCustomRenderer();
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return this.delegate.getParticleIcon();
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        return this.delegate.getParticleIcon(data);
    }

    @Override
    public ItemTransforms getTransforms() {
        return this.delegate.getTransforms();
    }

    @Override
    public ItemOverrides getOverrides() {
        return this.delegate.getOverrides();
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return this.delegate.getRenderTypes(state, rand, data);
    }

    public Block block() {
        return this.block;
    }
}
