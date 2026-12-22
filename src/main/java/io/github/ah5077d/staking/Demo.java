package io.github.ah5077d.staking;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

/** ./gradlew run — 이자 방식별 비교표를 출력한다. */
public class Demo {

    public static void main(String[] args) {
        BigDecimal principal = new BigDecimal("10000");
        List<StakingProduct> products = List.of(
                new StakingProduct(1, new BigDecimal("0.0100")),
                new StakingProduct(3, new BigDecimal("0.0120")),
                new StakingProduct(6, new BigDecimal("0.0150")));

        System.out.printf("원금 %s 기준%n%n", principal);
        System.out.printf("%-6s %8s %12s %12s %12s%n", "기간", "월이율", "단리", "월복리", "일복리");
        for (StakingProduct p : products) {
            System.out.printf("%-6s %7s%% %12s %12s %12s%n",
                    p.months() + "개월",
                    p.monthlyRate().movePointRight(2).stripTrailingZeros().toPlainString(),
                    InterestCalculator.simpleInterest(principal, p),
                    InterestCalculator.monthlyCompoundInterest(principal, p),
                    InterestCalculator.maturityInterest(principal, p));
        }

        StakingProduct six = products.getLast();
        System.out.printf("%n6개월 상품 진행 중 적립 이자%n");
        for (long day : new long[]{1, 30, 90, 180}) {
            System.out.printf("  %3d일차: %s%n", day,
                    InterestCalculator.accruedInterest(principal, six, Duration.ofDays(day)));
        }

        System.out.printf("%n중도 해지 (해지 비율 50%%)%n");
        for (long day : new long[]{0, 20, 45, 120}) {
            System.out.printf("  %3d일 유지: %s%n", day,
                    InterestCalculator.earlyCancelInterest(principal, products, Duration.ofDays(day),
                            new BigDecimal("0.5")));
        }
    }
}
