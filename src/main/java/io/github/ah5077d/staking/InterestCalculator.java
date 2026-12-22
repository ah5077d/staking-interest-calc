package io.github.ah5077d.staking;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;

/**
 * 스테이킹 이자 계산.
 *
 * <ul>
 *   <li>일 이율 d = 월 이율 × 12 ÷ 365 (연 이율을 365일로 나눈 값)</li>
 *   <li>만기 이자 = 원금 × ((1 + d)^일수 − 1) — 일복리</li>
 *   <li>진행 중 이자는 시간 단위로 쌓되, 24시간을 모으면 정확히 하루치 복리가 되도록
 *       시간 이율 h = (1 + d)^(1/24) − 1 을 쓴다. (d ÷ 24 를 쓰면 하루치와 어긋난다)</li>
 *   <li>중간 계산은 소수 20자리, 최종 이자는 소수 4자리에서 버림</li>
 * </ul>
 */
public final class InterestCalculator {

    public static final int DAYS_PER_MONTH = 30;
    public static final int RESULT_SCALE = 4;
    static final int WORK_SCALE = 20;
    private static final MathContext MC = new MathContext(34);

    private InterestCalculator() {
    }

    public static BigDecimal dailyRate(BigDecimal monthlyRate) {
        return monthlyRate.multiply(BigDecimal.valueOf(12))
                .divide(BigDecimal.valueOf(365), WORK_SCALE, RoundingMode.DOWN);
    }

    /**
     * (1 + d)^(hours / 24).
     * 정수 일수 부분은 BigDecimal 거듭제곱으로 정확하게, 남은 시간(0~23h)만 double 로 계산한다.
     * BigDecimal 에는 소수 지수 거듭제곱이 없기 때문이다.
     */
    static BigDecimal growthFactor(BigDecimal dailyRate, long hours) {
        BigDecimal base = BigDecimal.ONE.add(dailyRate);
        BigDecimal factor = base.pow(Math.toIntExact(hours / 24), MC);
        long remainHours = hours % 24;
        if (remainHours > 0) {
            double partial = Math.pow(base.doubleValue(), remainHours / 24.0);
            factor = factor.multiply(BigDecimal.valueOf(partial), MC);
        }
        return factor.setScale(WORK_SCALE, RoundingMode.DOWN);
    }

    private static BigDecimal interest(BigDecimal principal, BigDecimal factor) {
        return principal.multiply(factor.subtract(BigDecimal.ONE)).setScale(RESULT_SCALE, RoundingMode.DOWN);
    }

    /** 만기까지 유지했을 때 받는 이자 (일복리). */
    public static BigDecimal maturityInterest(BigDecimal principal, StakingProduct product) {
        return interest(principal, growthFactor(dailyRate(product.monthlyRate()), product.days() * 24L));
    }

    /** 지금까지 쌓인 이자 (시간 단위 적립, 만기를 넘지 않음). */
    public static BigDecimal accruedInterest(BigDecimal principal, StakingProduct product, Duration elapsed) {
        long hours = Math.min(elapsed.toHours(), product.days() * 24L);
        return interest(principal, growthFactor(dailyRate(product.monthlyRate()), hours));
    }

    /** 비교용: 월 단위로만 복리를 붙이는 방식. */
    public static BigDecimal monthlyCompoundInterest(BigDecimal principal, StakingProduct product) {
        BigDecimal factor = BigDecimal.ONE.add(product.monthlyRate()).pow(product.months(), MC);
        return interest(principal, factor);
    }

    /** 비교용: 단리. */
    public static BigDecimal simpleInterest(BigDecimal principal, StakingProduct product) {
        return principal.multiply(product.monthlyRate()).multiply(BigDecimal.valueOf(product.months()))
                .setScale(RESULT_SCALE, RoundingMode.DOWN);
    }

    /**
     * 중도 해지 이자.
     * <ul>
     *   <li>24시간 미만이면 0</li>
     *   <li>유지한 기간보다 긴 상품 중 가장 짧은 상품의 이율을 적용 (예: 1·3·6개월 상품이면 30일 미만 → 1개월, 90일 미만 → 3개월, 그 외 → 6개월)</li>
     *   <li>유지한 시간만큼 복리로 계산한 뒤 해지 비율(earlyCancelRate)을 곱한다</li>
     * </ul>
     */
    public static BigDecimal earlyCancelInterest(BigDecimal principal, List<StakingProduct> ladder,
                                                 Duration elapsed, BigDecimal earlyCancelRate) {
        long hours = elapsed.toHours();
        if (hours < 24) {
            return BigDecimal.ZERO.setScale(RESULT_SCALE);
        }
        long days = hours / 24;
        List<StakingProduct> sorted = ladder.stream().sorted(Comparator.comparingInt(StakingProduct::months)).toList();
        StakingProduct step = sorted.stream()
                .filter(p -> days < p.days())
                .findFirst()
                .orElse(sorted.getLast());

        BigDecimal full = principal.multiply(
                growthFactor(dailyRate(step.monthlyRate()), hours).subtract(BigDecimal.ONE));
        return full.multiply(earlyCancelRate).setScale(RESULT_SCALE, RoundingMode.DOWN);
    }

    /** 재예치 이율 = 기존 월 이율 + 보너스, 단 상한을 넘지 않는다. */
    public static BigDecimal renewalRate(BigDecimal monthlyRate, BigDecimal bonus, BigDecimal maxRate) {
        return monthlyRate.add(bonus).min(maxRate);
    }
}
