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
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.function.Function;

public final class MachineCtmBakedModel implements BakedModel {

    private static final int FACE_COUNT = 6;
    private static final int FACE_MASK = 0xFF;
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int[] RING_ORTHO = { 0, 2, 4, 6 };
    private static final int[] RING_DIAG = { 1, 3, 5, 7 };

    private static final int FRAME_UNSET = 0;

    private static int encodeFrame(int rightOrdinal, int upOrdinal) {
        return ((rightOrdinal + 1) << 8) | (upOrdinal + 1);
    }

    private static boolean validOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < FACE_COUNT;
    }

    private static Direction directionOf(int encoded) {
        int ordinal = encoded - 1;
        return validOrdinal(ordinal) ? DIRECTIONS[ordinal] : null;
    }

    private final BakedModel delegate;
    private final Block block;
    private final boolean vacuumHatch;

    private volatile TextureAtlasSprite[] sprites;
    private volatile TextureAtlasSprite hullSide;
    private volatile TextureAtlasSprite hullTop;
    private volatile TextureAtlasSprite hullBottom;

    private final ConcurrentHashMap<BlockState, AtomicIntegerArray> frameCache = new ConcurrentHashMap<>();

    private volatile boolean resolved;
    private volatile int missed;
    private volatile int hullMissed;
    static volatile Runnable lazyResolver;

    private volatile int lazyAttempts;
    private volatile long lastLazyAttemptAt;
    private static final int MAX_LAZY_ATTEMPTS = 20;

    /** 诊断打印额度（每个包装实例一份，避免某一条把额度用光）。 */
    private final AtomicInteger emptyQuadsWarn = new AtomicInteger(2);

    private static final int EMPTY_QUADS_TOTAL_CAP = 12;
    private static final int EMPTY_QUADS_LOGGED_CAP = 64;
    private static final AtomicInteger EMPTY_QUADS_TOTAL = new AtomicInteger(EMPTY_QUADS_TOTAL_CAP);
    private static final Set<String> EMPTY_QUADS_LOGGED = ConcurrentHashMap.newKeySet();
    private final AtomicInteger noFrameWarn = new AtomicInteger(2);
    private final AtomicInteger hullMissingWarn = new AtomicInteger(2);
    private final AtomicInteger noWorldPosWarn = new AtomicInteger(1);
    private final AtomicInteger variantsNotReadyWarn = new AtomicInteger(1);
    private final AtomicInteger ctmFailedWarn = new AtomicInteger(1);

    private static volatile TextureAtlasSprite[] sharedVariants;
    private static volatile int sharedMissed = -1;
    private static volatile long sharedAttemptAt;
    private static final long SHARED_RETRY_MILLIS = 250L;

    public static final int MAX_FOREIGN_WRAPPERS = 3000;

    private static final Map<Block, IdentityHashMap<BakedModel, MachineCtmBakedModel>> REUSE = new HashMap<>();

    public static void invalidateSharedVariants() {
        sharedVariants = null;
        sharedMissed = -1;
        sharedAttemptAt = 0L;
        // 否则"关掉再打开资源包"之后永远看不到诊断）。
        EMPTY_QUADS_TOTAL.set(EMPTY_QUADS_TOTAL_CAP);
        EMPTY_QUADS_LOGGED.clear();
    }

    public static void clearReuse() {
        REUSE.clear();
    }

    static TextureAtlasSprite[] sharedVariants() {
        return sharedVariants;
    }

    public static boolean sharedVariantsComplete() {
        return sharedVariants != null && sharedMissed == 0;
    }

    static boolean planOnce(BakedModel delegate, Block block) {
        IdentityHashMap<BakedModel, MachineCtmBakedModel> byDelegate = REUSE
            .computeIfAbsent(block, ignored -> new IdentityHashMap<>());
        if (byDelegate.containsKey(delegate)) {
            return false;
        }
        byDelegate.put(delegate, null);
        return true;
    }

    static MachineCtmBakedModel reuseOf(BakedModel delegate, Block block) {
        IdentityHashMap<BakedModel, MachineCtmBakedModel> byDelegate = REUSE.get(block);
        return byDelegate == null ? null : byDelegate.get(delegate);
    }

    static void bindReuse(BakedModel delegate, Block block, MachineCtmBakedModel wrapper) {
        REUSE.computeIfAbsent(block, ignored -> new IdentityHashMap<>()).put(delegate, wrapper);
    }

    public MachineCtmBakedModel(BakedModel delegate, Block block) {
        this.delegate = delegate;
        this.block = block;
        this.vacuumHatch = CtmHullGroup.isVacuumHatch(block);
    }

    public Block block() {
        return this.block;
    }

    public TextureAtlasSprite[] variantSprites() {
        return this.sprites;
    }

    public boolean fullyResolved() {
        return this.resolved;
    }

    public int missedSprites() {
        return this.missed;
    }

    public int missedHullSprites() {
        return this.hullMissed;
    }

    public String summary() {
        return CtmHullGroup.MESH_SPRITE_PREFIX + " × " + CtmConnectivity.CTM_TILES +
            (this.resolved ? "（已就绪）" : "（缺 " + this.missed + " 张）") + (this.vacuumHatch ? "｜两态：未并入 ⇒ " +
                CtmHullGroup.tierCasingSprite(CtmHullGroup.hatchTier(), "side") + "（缺 " + this.hullMissed + "）" : "");
    }

    @Override
    public ModelData getModelData(
        BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data
    ) {
        return this.delegate.getModelData(level, pos, state, data);
    }

    @Override
    public List<BakedQuad> getQuads(
        BlockState state,
        Direction side,
        RandomSource rand,
        ModelData data,
        RenderType renderType
    ) {
        List<BakedQuad> quads = this.delegate.getQuads(state, side, rand, data, renderType);
        try {
            return retexture(state, side, data, quads);
        } catch (Throwable failure) {
            warnCtmFailed(state, side, failure);
            return quads;
        }
    }

    private List<BakedQuad> retexture(
        BlockState state, Direction side, ModelData data, List<BakedQuad> quads
    ) {
        if (quads == null || quads.isEmpty()) {
            warnEmptyQuads(state, side);
            return quads;
        }
        if (side == null || data == null) {
            return quads;
        }
        BlockAndTintGetter level = null;
        BlockPos pos = null;
        for (ModelProperty<?> property : data.getProperties()) {
            Object value = data.get(property);
            if (level == null && value instanceof BlockAndTintGetter foundLevel) {
                level = foundLevel;
            } else if (pos == null && value instanceof BlockPos foundPos) {
                pos = foundPos;
            }
        }
        if (level == null || pos == null) {
            warnNoWorldPos(state, side, data);
            return quads;
        }
        BakedQuad hull = null;
        for (BakedQuad q : quads) {
            if (isMeshCasingTile(q.getSprite())) {
                hull = q;
                break;
            }
        }
        boolean foreignHull = false;
        if (hull == null) {
            BakedQuad tierQuad = null;
            for (BakedQuad q : quads) {
                if (isTierCasingTile(q.getSprite())) {
                    tierQuad = q;
                    break;
                }
            }
            if (tierQuad == null) {
                return quads;
            }
            if (!NacSlotIndex.isNacSlot(level, pos)) {
                return quads;
            }
            hull = tierQuad;
            foreignHull = true;
        }
        TextureAtlasSprite target = pickSprite(level, pos, side, state, hull);
        if (target == null) {
            return quads;
        }
        List<BakedQuad> out = new ArrayList<>(quads.size());
        boolean changed = false;
        for (BakedQuad q : quads) {
            if (isMeshCasingTile(q.getSprite()) && q.getSprite() != target) {
                out.add(ConnectedCtmBakedModel.retexture(q, target));
                changed = true;
            } else if (foreignHull && isTierCasingTile(q.getSprite()) && q.getSprite() != target) {
                out.add(ConnectedCtmBakedModel.retexture(q, target));
                changed = true;
            } else {
                out.add(q);
            }
        }
        return changed ? out : quads;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand) {
        return this.delegate.getQuads(state, side, rand);
    }

    static boolean isMeshCasingTile(TextureAtlasSprite sprite) {
        return sprite != null && CtmHullGroup.MESH_BASE_SPRITE.equals(sprite.contents().name().getPath());
    }

    static boolean isTierCasingTile(TextureAtlasSprite sprite) {
        return sprite != null && CtmHullGroup.isTierCasingSpritePath(sprite.contents().name().getPath());
    }

    private TextureAtlasSprite pickSprite(
        BlockAndTintGetter level,
        BlockPos pos,
        Direction side,
        BlockState state,
        BakedQuad hullQuad
    ) {
        if (!this.resolved) {
            maybeResolveLazily();
        }
        if (this.vacuumHatch && !CtmHullGroup.isCasingFromStructure(level, pos)) {
            TextureAtlasSprite hullSprite = hullSprite(side);
            if (hullSprite == null) {
                warnHullMissing();
            }
            return hullSprite;
        }
        TextureAtlasSprite[] variants = this.sprites;
        if (variants == null) {
            // MACHINES 记账范围的懒解析路径），直接取共享缓存即可（已就绪就返回，否则 null）。
            variants = sharedVariants();
        }
        if (variants == null) {
            warnVariantsNotReady(state, side);
            return null;
        }
        int frame = ensureFrame(state, side, hullQuad);
        if (frame == FRAME_UNSET) {
            return null;
        }
        int mask = computeMask(level, pos, side, frame);
        if (mask < 0) {
            return null;
        }
        TextureAtlasSprite sprite = variants[CtmConnectivity.ctmIndex(mask)];
        return sprite != null ? sprite : null;
    }

    private TextureAtlasSprite hullSprite(Direction side) {
        if (side == Direction.UP) {
            return this.hullTop;
        }
        if (side == Direction.DOWN) {
            return this.hullBottom;
        }
        return this.hullSide;
    }

    private int ensureFrame(BlockState state, Direction side, BakedQuad hullQuad) {
        AtomicIntegerArray frames = this.frameCache.computeIfAbsent(
            state, ignored -> new AtomicIntegerArray(FACE_COUNT)
        );
        int slot = side.ordinal();
        int packed = frames.get(slot);
        if (packed != FRAME_UNSET) {
            return packed;
        }
        int[] derived = CtmFaceFrame.deriveFace(hullQuad, side);
        if (derived == null || !validOrdinal(derived[0]) || !validOrdinal(derived[1])) {
            if (this.noFrameWarn.getAndDecrement() > 0) {}

            return FRAME_UNSET;
        }
        frames.set(slot, encodeFrame(derived[0], derived[1]));
        return frames.get(slot);
    }

    private int computeMask(
        BlockAndTintGetter level, BlockPos pos, Direction face, int packedFrame
    ) {
        Direction rightDir = directionOf((packedFrame >> 8) & FACE_MASK);
        Direction upDir = directionOf(packedFrame & FACE_MASK);
        if (rightDir == null || upDir == null) {
            return -1;
        }
        int mask = 0;
        for (int p : RING_ORTHO) {
            if (connects(level, pos, rightDir, upDir, p)) {
                mask |= 1 << p;
            }
        }
        // 47 格：正交签名一旦单值，对角不可能改变结果 ⇒ 省 4 次查询（与机壳那条同款剪枝）
        if (CtmConnectivity.singletonIndex(mask) >= 0) {
            return mask;
        }
        for (int p : RING_DIAG) {
            if (connects(level, pos, rightDir, upDir, p)) {
                mask |= 1 << p;
            }
        }
        return mask;
    }

    private boolean connects(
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
        return CtmHullGroup.rendersMeshCasingTile(level, neighbour, level.getBlockState(neighbour));
    }

    public boolean resolve(Function<ResourceLocation, TextureAtlasSprite> atlas) {
        if (this.resolved) {
            return true;
        }
        TextureAtlasSprite[] built = resolveSharedVariants(atlas);
        this.sprites = built;
        this.missed = sharedMissed;
        if (this.vacuumHatch) {
            int tier = CtmHullGroup.hatchTier();
            CtmHullGroup.warnIfTierCasingMissing(tier);
            TextureAtlasSprite[] hull = new TextureAtlasSprite[3];
            String[] faces = { "side", "top", "bottom" };
            int hullMissing = 0;
            for (int i = 0; i < faces.length; i++) {
                TextureAtlasSprite sprite = lookup(atlas, CtmHullGroup.tierCasingSprite(tier, faces[i]));
                if (ConnectedCtmBakedModel.isMissing(sprite)) {
                    hullMissing++;
                    sprite = null;
                }
                hull[i] = sprite;
            }
            this.hullSide = hull[0];
            this.hullTop = hull[1];
            this.hullBottom = hull[2];
            this.hullMissed = hullMissing;
        }
        if (this.missed == 0) {
            this.resolved = true;
            this.lazyAttempts = 0;
            return true;
        }
        return false;
    }

    public static TextureAtlasSprite[] resolveSharedVariants(
        Function<ResourceLocation, TextureAtlasSprite> atlas
    ) {
        TextureAtlasSprite[] cached = sharedVariants;
        long now = System.currentTimeMillis();
        if (cached != null && (sharedMissed == 0 || now - sharedAttemptAt < SHARED_RETRY_MILLIS)) {
            return cached;
        }
        sharedAttemptAt = now;
        TextureAtlasSprite[] built = new TextureAtlasSprite[CtmConnectivity.CTM_TILES];
        TextureAtlasSprite zero = null;
        int missing = 0;
        for (int v = 0; v < built.length; v++) {
            TextureAtlasSprite sprite = lookup(atlas, CtmHullGroup.MESH_SPRITE_PREFIX + "/" + v);
            if (ConnectedCtmBakedModel.isMissing(sprite)) {
                missing++;
                if (zero == null && v != 0) {
                    zero = lookup(atlas, CtmHullGroup.MESH_SPRITE_PREFIX + "/0");
                }
                sprite = (zero != null && !ConnectedCtmBakedModel.isMissing(zero)) ? zero : null;
            }
            built[v] = sprite;
        }
        sharedMissed = missing;
        sharedVariants = built;
        return built;
    }

    private static TextureAtlasSprite lookup(
        Function<ResourceLocation, TextureAtlasSprite> atlas, String path
    ) {
        if (path == null) {
            return null;
        }
        TextureAtlasSprite sprite = atlas.apply(new ResourceLocation(GTLModular.MOD_ID, path));
        if (!ConnectedCtmBakedModel.isMissing(sprite)) {
            return sprite;
        }
        return atlas.apply(new ResourceLocation("minecraft", path));
    }

    private void maybeResolveLazily() {
        Runnable resolver = lazyResolver;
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
            resolver.run();
        } catch (Throwable ignored) {}
    }

    private void warnEmptyQuads(BlockState state, Direction side) {
        if (this.emptyQuadsWarn.getAndDecrement() > 0 && allowEmptyQuadsWarn()) {}
    }

    private boolean allowEmptyQuadsWarn() {
        if (EMPTY_QUADS_TOTAL.getAndDecrement() <= 0) {
            return false;
        }
        String name = String.valueOf(ForgeRegistries.BLOCKS.getKey(this.block));
        if (EMPTY_QUADS_LOGGED.size() >= EMPTY_QUADS_LOGGED_CAP) {
            return false;
        }
        return EMPTY_QUADS_LOGGED.add(name);
    }

    private void warnNoWorldPos(BlockState state, Direction side, ModelData data) {
        if (data.getProperties().isEmpty()) {
            return;
        }
        if (this.noWorldPosWarn.getAndDecrement() > 0) {}
    }

    private void warnVariantsNotReady(BlockState state, Direction side) {
        if (this.variantsNotReadyWarn.getAndDecrement() > 0) {}
    }

    private void warnCtmFailed(BlockState state, Direction side, Throwable failure) {
        if (this.ctmFailedWarn.getAndDecrement() > 0) {}
    }

    private void warnHullMissing() {
        if (this.hullMissingWarn.getAndDecrement() > 0) {}
    }

    @Override
    public boolean useAmbientOcclusion() {
        return this.delegate.useAmbientOcclusion();
    }

    @Override
    public boolean useAmbientOcclusion(BlockState state) {
        return this.delegate.useAmbientOcclusion(state);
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
}
