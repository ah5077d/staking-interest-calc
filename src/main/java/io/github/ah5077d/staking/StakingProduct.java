package io.github.ah5077d.staking;

import java.math.BigDecimal;

/**
 * 스테이킹 상품.
 *
 * @param months      예치 기간(개월). 1개월 = 30일로 고정한다.
 * @param monthlyRate 월 이율 (0.0100 = 월 1%)
 */
public record StakingProduct(int months, BigDecimal monthlyRate) {

    public StakingProduct {
        if (months <= 0) {
            throw new IllegalArgumentException("기간은 1개월 이상이어야 합니다.");
        }
        if (monthlyRate.signum() < 0) {
            throw new IllegalArgumentException("이율은 음수일 수 없습니다.");
        }
    }

    public int days() {
        return months * InterestCalculator.DAYS_PER_MONTH;
    }
}
