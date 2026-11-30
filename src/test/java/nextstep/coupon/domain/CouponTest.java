package nextstep.coupon.domain;

import nextstep.common.domain.BusinessRuleException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CouponTest {

    @Test
    void 정률_쿠폰의_할인_한도는_음수일_수_없다() {
        assertThatThrownBy(() -> new Coupon("CAPPED20", 2, 0, 20, -1))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("할인 한도는 0원 이상이어야 합니다.");
    }
}
