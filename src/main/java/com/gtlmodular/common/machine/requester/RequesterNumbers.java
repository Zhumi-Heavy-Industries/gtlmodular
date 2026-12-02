package com.gtlmodular.common.machine.requester;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public final class RequesterNumbers {

    public static final long SCIENTIFIC_THRESHOLD = 100_000L;

    private RequesterNumbers() {}

    public static String display(long value) {
        if (value < 0L) return "-" + display(-value);
        if (value < SCIENTIFIC_THRESHOLD) return Long.toString(value);
        BigDecimal decimal = BigDecimal.valueOf(value);
        int exponent = decimal.precision() - decimal.scale() - 1;
        BigDecimal mantissa = decimal.movePointLeft(exponent).setScale(2, RoundingMode.DOWN).stripTrailingZeros();
        return mantissa.toPlainString().toLowerCase(Locale.ROOT) + "e" + exponent;
    }

    public static long parse(String raw) {
        if (raw == null) return -1L;
        String text = raw.trim().replace(",", "").replace(" ", "").toLowerCase(Locale.ROOT);
        if (text.isEmpty()) return -1L;
        try {
            if (text.indexOf('e') >= 0) {
                // 用 BigDecimal 解析，避免 Double 在 9.2e18 附近丢精度
                BigDecimal value = new BigDecimal(text);
                if (value.signum() < 0) return -1L;
                if (value.compareTo(BigDecimal.valueOf(RequesterSlot.MAX_AMOUNT)) >= 0) {
                    return RequesterSlot.MAX_AMOUNT;
                }
                return value.setScale(0, RoundingMode.DOWN).longValueExact();
            }
            long value = Long.parseLong(text);
            if (value < 0L) return -1L;
            return Math.min(value, RequesterSlot.MAX_AMOUNT);
        } catch (NumberFormatException | ArithmeticException ignored) {
            return -1L;
        }
    }

    public static boolean isValid(String raw) {
        return parse(raw) >= 0L;
    }

    public static String displayFluid(long amountMb) {
        if (amountMb < 0L) return "-" + displayFluid(-amountMb);
        if (amountMb < RequesterSlot.BUCKET_VOLUME) {
            return display(amountMb) + "mB";
        }
        long buckets = amountMb / RequesterSlot.BUCKET_VOLUME;
        long remainder = amountMb % RequesterSlot.BUCKET_VOLUME;
        if (remainder == 0L) return display(buckets) + "B";
        BigDecimal value = BigDecimal.valueOf(buckets)
            .add(BigDecimal.valueOf(remainder).movePointLeft(3))
            .setScale(2, RoundingMode.DOWN)
            .stripTrailingZeros();
        return value.toPlainString() + "B";
    }

    public static String displayFor(long amount, boolean fluid) {
        return fluid ? displayFluid(amount) : display(amount);
    }
}
