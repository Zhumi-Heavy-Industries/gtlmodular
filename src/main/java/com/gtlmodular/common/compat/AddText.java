package com.gtlmodular.common.compat;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * ADD 3.6 里 {@code com.gtladd.gtladditions.utils.CommonUtils} 的两个显示方法的本地替代。
 *
 * <p>3.3-fix15 没有 {@code CommonUtils} 类，但这两处只是<b>纯显示</b>，与引擎无关：
 * <ul>
 *   <li>{@link #formatBigIntegerFixed(BigInteger)} —— 与上游同口径：≤ {@code Long.MAX_VALUE}
 *       走千分位；否则 {@code 0.00000000E} 再转小写、{@code e} 换成 {@code e+}；</li>
 *   <li>{@link #rainbow(MutableComponent)} —— 逐字符彩虹，替代上游服务端彩虹组件。</li>
 * </ul>
 */
public final class AddText {

    private AddText() {
    }

    public static String formatBigIntegerFixed(BigInteger value) {
        if (value == null) {
            return "0";
        }
        if (value.bitLength() < 64) {
            return String.format(Locale.ROOT, "%,d", value.longValue());
        }
        DecimalFormat format = new DecimalFormat("0.00000000E",
                DecimalFormatSymbols.getInstance(Locale.ROOT));
        String text = format.format(new BigDecimal(value));
        return text.toLowerCase(Locale.ROOT).replaceFirst("e", "e+");
    }

    public static MutableComponent rainbow(MutableComponent text) {
        String raw = text.getString();
        MutableComponent out = Component.empty();
        for (int i = 0; i < raw.length(); i++) {
            float hue = (i * 0.05f) % 1.0f;
            int rgb = Mth.hsvToRgb(hue, 1.0f, 1.0f) & 0xFFFFFF;
            out.append(Component.literal(String.valueOf(raw.charAt(i)))
                    .withStyle(Style.EMPTY.withColor(rgb)));
        }
        return out;
    }
}
