package nextstep.coupon.domain;

import nextstep.common.domain.BusinessRuleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CouponTest {

    private static final int 정률 = 2;

    @ParameterizedTest(name = "할인 한도가 {0}이면 할인 후 금액은 {1}원이다")
    @CsvSource(value = {
            "1499, 8504",
            "1500, 8503",
            "1501, 8503",
            "없음, 8503",
            "0, 10003"
    }, nullValues = "없음")
    void 정률_할인은_원_미만을_버리고_할인_한도를_넘지_않는다(Integer 할인_한도, int 기대_금액) {
        Coupon coupon = new Coupon("RATE15", 정률, 0, 15, 할인_한도);

        assertThat(coupon.applyDiscountTo(10_003)).isEqualTo(기대_금액);
    }

    @Test
    void 정률_쿠폰의_할인_한도는_음수일_수_없다() {
        assertThatThrownBy(() -> new Coupon("CAPPED20", 정률, 0, 20, -1))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("할인 한도는 0원 이상이어야 합니다.");
    }
}
