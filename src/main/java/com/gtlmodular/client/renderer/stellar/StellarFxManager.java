package com.gtlmodular.client.renderer.stellar;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;

@OnlyIn(Dist.CLIENT)
public final class StellarFxManager {

    private static final List<AbstractStellarFx> FX_LIST = new CopyOnWriteArrayList<>();

    private static final Map<Object, AbstractStellarFx> KEYED_FX = new ConcurrentHashMap<>();

    private StellarFxManager() {}

    public static void dispatch(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            StellarForgeVortexFX.setFrameCamera(
                event.getPoseStack() == null ? null : event.getPoseStack().last().pose(),
                event.getCamera() == null ? null : event.getCamera().getPosition()
            );
        }
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            ScreenSpaceSceneCapture.beginFrame();
            StellarForgeVortexFX.beginBatchFrame();
            // 这里用事件给的 3D 投影矩阵，flush 时直接用它（否则特效会「钉在屏幕上跟着视角走」）。
            StellarForgeVortexFX.setFrameProjection(event.getProjectionMatrix());
        }
        for (AbstractStellarFx fx : FX_LIST) {
            if (fx.isDiscarded()) {
                continue;
            }
            fx.render(
                event.getStage(),
                event.getLevelRenderer(),
                event.getPoseStack(),
                event.getProjectionMatrix(),
                event.getPartialTick(),
                event.getCamera(),
                event.getFrustum()
            );
        }
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            StellarForgeVortexFX.flushBatch(event.getLevelRenderer());
        }
    }

    public static void tick() {
        List<AbstractStellarFx> discarded = new ArrayList<>();
        FX_LIST.removeIf(
            fx -> {
                fx.tick();
                if (fx.shouldDiscard()) {
                    discarded.add(fx);
                    return true;
                }
                return false;
            }
        );
        discarded.forEach(AbstractStellarFx::onDiscard);
        if (!discarded.isEmpty()) {
            KEYED_FX.entrySet()
                .removeIf(
                    entry -> discarded.contains(entry.getValue()) || entry.getValue().isDiscarded()
                );
        }
        if (FX_LIST.isEmpty()) {
            ScreenSpaceSceneCapture.release();
        }
    }

    public static void add(AbstractStellarFx fx) {
        FX_LIST.add(fx);
    }

    @SuppressWarnings("unchecked")
    public static <T extends AbstractStellarFx> T upsert(
        Object key, Supplier<T> factory, Consumer<T> refresh
    ) {
        AbstractStellarFx existing = KEYED_FX.get(key);
        T fx;
        if (existing == null || existing.isDiscarded() || !FX_LIST.contains(existing)) {
            fx = factory.get();
            KEYED_FX.put(key, fx);
            FX_LIST.add(fx);
        } else {
            fx = (T) existing;
        }
        refresh.accept(fx);
        return fx;
    }

    public static void clear() {
        List<AbstractStellarFx> discarded = new ArrayList<>(FX_LIST);
        FX_LIST.clear();
        KEYED_FX.clear();
        discarded.forEach(AbstractStellarFx::onDiscard);
        ScreenSpaceSceneCapture.release();
    }

    public static int size() {
        return FX_LIST.size();
    }

    public static int keyedSize() {
        return KEYED_FX.size();
    }
}
