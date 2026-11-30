package nextstep.coupon.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import nextstep.common.domain.BusinessRuleException;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Coupon {

    private static final int FIXED_AMOUNT = 1;
    private static final int FIXED_RATE = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String code;

    private int type;

    private int amount;

    private int rate;

    private Integer maxDiscountAmount;

    public Coupon(String code, int type, int amount, int rate) {
        this(code, type, amount, rate, null);
    }

    public Coupon(String code, int type, int amount, int rate, Integer maxDiscountAmount) {
        this.code = code;
        this.type = type;
        this.amount = amount;
        this.rate = rate;
        if (type == FIXED_RATE) {
            if (maxDiscountAmount != null && maxDiscountAmount < 0) {
                throw new BusinessRuleException("할인 한도는 0원 이상이어야 합니다.");
            }
            this.maxDiscountAmount = maxDiscountAmount;
        }
    }

    public int applyDiscountTo(int subtotal) {
        return switch (type) {
            case FIXED_AMOUNT -> Math.max(0, subtotal - amount);
            case FIXED_RATE -> Math.max(0, subtotal - calculateRateDiscount(subtotal));
            default -> subtotal;
        };
    }

    private int calculateRateDiscount(int subtotal) {
        int discount = subtotal * rate / 100;
        return maxDiscountAmount == null ? discount : Math.min(discount, maxDiscountAmount);
    }
}
