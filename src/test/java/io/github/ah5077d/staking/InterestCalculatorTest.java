package io.github.ah5077d.staking;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static io.github.ah5077d.staking.InterestCalculator.*;
import static org.assertj.core.api.Assertions.assertThat;

/** 기대값은 Python decimal(정밀도 50자리)로 따로 계산해 맞춰 둔 값이다. */
class InterestCalculatorTest {

    static final BigDecimal PRINCIPAL = new BigDecimal("10000");
    static final List<StakingProduct> LADDER = List.of(
            new StakingProduct(1, new BigDecimal("0.0100")),
            new StakingProduct(3, new BigDecimal("0.0120")),
            new StakingProduct(6, new BigDecimal("0.0150")));

    @ParameterizedTest(name = "{0}개월 {1} → 일복리 {2}, 월복리 {3}")
    @CsvSource({
            "1, 0.0100, 99.1017, 100.0000",
            "3, 0.0120, 361.3748, 364.3372",
            "6, 0.0150, 928.0222, 934.4326"})
    void maturityInterest(int months, String rate, String daily, String monthly) {
        var product = new StakingProduct(months, new BigDecimal(rate));

        assertThat(InterestCalculator.maturityInterest(PRINCIPAL, product)).isEqualByComparingTo(daily);
        assertThat(monthlyCompoundInterest(PRINCIPAL, product)).isEqualByComparingTo(monthly);
    }

    @Test
    @DisplayName("1개월=30일, 연 365일 기준이라 30일 일복리는 월 1회 복리보다 조금 작다")
    void dailyCompoundOver30DaysIsBelowMonthlyCompound() {
        var product = LADDER.getFirst();
        assertThat(InterestCalculator.maturityInterest(PRINCIPAL, product))
                .isLessThan(monthlyCompoundInterest(PRINCIPAL, product));
    }

    @Test
    @DisplayName("시간 이율로 24시간 쌓은 값은 하루치 일복리와 같다")
    void twentyFourHoursEqualsOneDay() {
        BigDecimal d = dailyRate(new BigDecimal("0.0150"));
        double hourly = Math.pow(1 + d.doubleValue(), 1 / 24.0) - 1;
        BigDecimal byHours = BigDecimal.valueOf(Math.pow(1 + hourly, 24));

        // double 연산 오차 수준(1e-12 미만)으로 일치
        assertThat(byHours.subtract(BigDecimal.ONE.add(d)).abs()).isLessThan(new BigDecimal("1e-12"));

        // 반면 d ÷ 24 로 24번 복리를 붙이면 하루치보다 눈에 띄게 커진다
        BigDecimal naive = BigDecimal.valueOf(Math.pow(1 + d.doubleValue() / 24, 24));
        assertThat(naive.subtract(BigDecimal.ONE.add(d))).isGreaterThan(new BigDecimal("1e-8"));
    }

    @Test
    void accruedInterestGrowsHourlyAndStopsAtMaturity() {
        var six = LADDER.getLast();

        assertThat(accruedInterest(PRINCIPAL, six, Duration.ofDays(1))).isEqualByComparingTo("4.9315");
        assertThat(accruedInterest(PRINCIPAL, six, Duration.ofHours(25))).isEqualByComparingTo("5.1370");
        assertThat(accruedInterest(PRINCIPAL, six, Duration.ofDays(400)))
                .isEqualByComparingTo(InterestCalculator.maturityInterest(PRINCIPAL, six));
    }

    @ParameterizedTest(name = "{0}시간 유지 → {1}")
    @CsvSource({
            "23, 0.0000",      // 24시간 미만은 이자 없음
            "480, 32.9795",    // 20일: 1개월 상품 이율
            "1080, 89.5419",   // 45일: 3개월 상품 이율
            "2880, 304.7434"}) // 120일: 6개월 상품 이율
    void earlyCancel(long hours, String expected) {
        assertThat(earlyCancelInterest(PRINCIPAL, LADDER, Duration.ofHours(hours), new BigDecimal("0.5")))
                .isEqualByComparingTo(expected);
    }

    @Test
    void renewalRateIsCapped() {
        assertThat(renewalRate(new BigDecimal("0.0150"), new BigDecimal("0.0020"), new BigDecimal("0.0160")))
                .isEqualByComparingTo("0.0160");
        assertThat(renewalRate(new BigDecimal("0.0100"), new BigDecimal("0.0020"), new BigDecimal("0.0160")))
                .isEqualByComparingTo("0.0120");
    }

    @Test
    void resultIsRoundedDownToFourDecimals() {
        var result = InterestCalculator.maturityInterest(new BigDecimal("0.3333"), LADDER.getFirst());
        assertThat(result.scale()).isEqualTo(4);
    }
}
