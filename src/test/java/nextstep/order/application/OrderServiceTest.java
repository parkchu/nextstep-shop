package nextstep.order.application;

import nextstep.common.domain.BusinessRuleException;
import nextstep.coupon.domain.Coupon;
import nextstep.fake.FakeCouponRepository;
import nextstep.fake.FakeMemberRepository;
import nextstep.fake.FakeProductRepository;
import nextstep.member.domain.Grade;
import nextstep.member.domain.Member;
import nextstep.order.infra.EmailSender;
import nextstep.order.infra.PaymentClient;
import nextstep.product.domain.Product;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

import java.time.LocalDate;
import java.util.List;

import static nextstep.fixture.CouponBuilder.aCoupon;
import static nextstep.fixture.MemberBuilder.aMember;
import static nextstep.fixture.ProductBuilder.aProduct;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mockStatic;

/**
 * 레거시 OrderService의 현재 동작을 고정하는 테스트(특성 테스트).
 * 아래 예제를 복사해 Given의 값만 바꿔 가며 케이스를 추가한다.
 */
class OrderServiceTest {

    private final FakeMemberRepository memberRepository = new FakeMemberRepository();
    private final FakeProductRepository productRepository = new FakeProductRepository();
    private final FakeCouponRepository couponRepository = new FakeCouponRepository();
    private final OrderService orderService = new OrderService(memberRepository, productRepository, couponRepository);

    @Test
    void 일요일이_아니면_골드_회원의_여러_상품_주문을_5퍼센트_할인해_완료한다() {
        // given
        LocalDate monday = LocalDate.of(2026, 11, 30);
        Member member = memberRepository.save(aMember().grade(Grade.GOLD).build());
        Product firstProduct = productRepository.save(aProduct().price(20_000).stock(10).build());
        Product secondProduct = productRepository.save(aProduct().price(10_000).stock(8).build());
        int expectedTotal = 66_500;

        try (MockedStatic<PaymentClient> payments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> emails = mockStatic(EmailSender.class)) {
            // when
            int orderMoney = orderOn(monday, member,
                    List.of(firstProduct.getId(), secondProduct.getId()), List.of(2, 3), null, 0);

            // then
            assertThat(orderMoney).isEqualTo(expectedTotal);
            payments.verify(() -> PaymentClient.pay(member.getCardNo(), expectedTotal));
            payments.verifyNoMoreInteractions();
            assertThat(productRepository.findById(firstProduct.getId()).getStock()).isEqualTo(8);
            assertThat(productRepository.findById(secondProduct.getId()).getStock()).isEqualTo(5);
            emails.verify(() -> EmailSender.send(member.getEmail(), "주문 완료: " + expectedTotal));
            emails.verifyNoMoreInteractions();
        }
    }

    @Test
    void 재고가_부족한_상품이_있으면_결제나_재고_차감_없이_주문이_실패한다() {
        // given
        Member member = memberRepository.save(aMember().build());
        Product firstProduct = productRepository.save(aProduct().stock(10).build());
        Product secondProduct = productRepository.save(aProduct().stock(1).build());

        try (MockedStatic<PaymentClient> payments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> emails = mockStatic(EmailSender.class)) {
            // when & then
            assertThatThrownBy(() -> orderService.order(
                    member.getId(), List.of(firstProduct.getId(), secondProduct.getId()), List.of(1, 2), null))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("재고 부족");

            assertThat(productRepository.findById(firstProduct.getId()).getStock()).isEqualTo(10);
            assertThat(productRepository.findById(secondProduct.getId()).getStock()).isEqualTo(1);
            payments.verifyNoInteractions();
            emails.verifyNoInteractions();
        }
    }

    @Test
    void 일요일이면_골드_회원은_5퍼센트_할인_후_1000원을_추가로_할인받는다() {
        // given
        LocalDate sunday = LocalDate.of(2026, 11, 29);
        Member member = memberRepository.save(aMember().grade(Grade.GOLD).build());
        Product product = productRepository.save(aProduct().price(60_000).build());

        try (MockedStatic<PaymentClient> ignoredPayments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> ignoredEmails = mockStatic(EmailSender.class)) {
            // when
            int orderMoney = orderOneOn(sunday, member, product, null);

            // then
            assertThat(orderMoney).isEqualTo(56_000);
        }
    }

    @ParameterizedTest(name = "정액 쿠폰 {0}원 적용 시 결제액은 {1}원이다")
    @CsvSource({"8000, 52000", "7000, 50000"})
    void 정액_쿠폰은_등급_할인_후_적용하고_할인된_금액으로_배송비를_판단한다(int discountAmount, int expectedTotal) {
        // given
        LocalDate monday = LocalDate.of(2026, 11, 30);
        Member member = memberRepository.save(aMember().grade(Grade.GOLD).build());
        Product product = productRepository.save(aProduct().price(60_000).build());
        Coupon coupon = couponRepository.save(aCoupon().fixedAmount(discountAmount).build());

        try (MockedStatic<PaymentClient> ignoredPayments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> ignoredEmails = mockStatic(EmailSender.class)) {
            // when
            int orderMoney = orderOneOn(monday, member, product, coupon.getCode());

            // then
            assertThat(orderMoney).isEqualTo(expectedTotal);
        }
    }

    @Test
    void 정률_쿠폰은_할인액의_원_미만을_버린다() {
        // given
        LocalDate monday = LocalDate.of(2026, 11, 30);
        Member member = memberRepository.save(aMember().grade(Grade.NORMAL).build());
        Product product = productRepository.save(aProduct().price(60_003).build());
        Coupon coupon = couponRepository.save(aCoupon().rate(10).build());

        try (MockedStatic<PaymentClient> ignoredPayments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> ignoredEmails = mockStatic(EmailSender.class)) {
            // when
            int orderMoney = orderOneOn(monday, member, product, coupon.getCode());

            // then
            assertThat(orderMoney).isEqualTo(54_003);
        }
    }

    @Test
    void 무료배송_쿠폰은_5만원_미만_주문에서_배송비만_면제한다() {
        // given
        LocalDate monday = LocalDate.of(2026, 11, 30);
        Member member = memberRepository.save(aMember().grade(Grade.NORMAL).build());
        Product product = productRepository.save(aProduct().price(40_000).build());
        Coupon coupon = couponRepository.save(aCoupon().freeShipping().build());

        try (MockedStatic<PaymentClient> ignoredPayments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> ignoredEmails = mockStatic(EmailSender.class)) {
            // when
            int orderMoney = orderOneOn(monday, member, product, coupon.getCode());

            // then
            assertThat(orderMoney).isEqualTo(40_000);
        }
    }

    @ParameterizedTest(name = "{0} 주문의 결제액은 {1}원이다")
    @CsvSource({"2026-11-30, 3000", "2026-11-29, 2000"})
    void 정액_쿠폰이_상품_금액을_초과하면_0원부터_배송비와_일요일_할인을_순서대로_적용한다(
            LocalDate orderDate, int expectedTotal) {
        // given
        Member member = memberRepository.save(aMember().grade(Grade.NORMAL).build());
        Product product = productRepository.save(aProduct().price(5_000).build());
        Coupon coupon = couponRepository.save(aCoupon().fixedAmount(10_000).build());

        try (MockedStatic<PaymentClient> payments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> ignoredEmails = mockStatic(EmailSender.class)) {
            // when
            int orderMoney = orderOneOn(orderDate, member, product, coupon.getCode());

            // then
            assertThat(orderMoney).isEqualTo(expectedTotal);
            payments.verify(() -> PaymentClient.pay(member.getCardNo(), expectedTotal));
        }
    }

    @Test
    void 일요일_할인이_남은_금액을_초과하면_최종_결제_금액은_0원이다() {
        // given
        LocalDate sunday = LocalDate.of(2026, 11, 29);
        Member member = memberRepository.save(aMember().grade(Grade.VIP).build());
        Product product = productRepository.save(aProduct().price(1_000).build());

        try (MockedStatic<PaymentClient> payments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> ignoredEmails = mockStatic(EmailSender.class)) {
            // when
            int orderMoney = orderOneOn(sunday, member, product, null);

            // then
            assertThat(orderMoney).isZero();
            payments.verify(() -> PaymentClient.pay(member.getCardNo(), 0));
        }
    }

    @Test
    void 포인트를_쓰지_않아도_주문을_완료하면_배송비를_제외한_금액에_대해_적립한다() {
        LocalDate monday = LocalDate.of(2026, 11, 30);
        Member member = memberRepository.save(aMember().build());
        Product product = productRepository.save(aProduct().price(20_000).build());

        try (MockedStatic<PaymentClient> payments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> ignoredEmails = mockStatic(EmailSender.class)) {
            int total = orderOneOn(monday, member, product, null);

            assertThat(total).isEqualTo(23_000);
            payments.verify(() -> PaymentClient.pay(member.getCardNo(), 23_000));
            assertThat(member.getPoints()).isEqualTo(200);
        }
    }

    @ParameterizedTest(name = "{0}에 1,000포인트를 쓰면 결제액은 {1}원이고 잔액은 {2}포인트다")
    @CsvSource({"2026-11-30, 22000, 190", "2026-11-29, 21000, 180"})
    void 배송비와_포인트로_결제한_금액을_제외하고_적립한다(LocalDate orderDate, int expectedTotal, int expectedPoints) {
        Member member = registerMemberWithPoints(Grade.NORMAL, 1_000);
        Product product = productRepository.save(aProduct().price(20_000).build());

        try (MockedStatic<PaymentClient> payments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> ignoredEmails = mockStatic(EmailSender.class)) {
            int total = orderOneOn(orderDate, member, product, null, 1_000);

            assertThat(total).isEqualTo(expectedTotal);
            payments.verify(() -> PaymentClient.pay(member.getCardNo(), expectedTotal));
            assertThat(member.getPoints()).isEqualTo(expectedPoints);
        }
    }

    @ParameterizedTest(name = "{0} 회원이 {3}포인트를 쓰면 {4}원을 결제하고 잔액은 {5}포인트다")
    @CsvSource({
            "GOLD, 10000, 60000, 5000, 52000, 6040",
            "VIP, 3000, 20000, 3000, 15000, 450"
    })
    void 등급_할인과_포인트_사용_후_실제_결제액을_기준으로_적립한다(
            Grade grade, int initialPoints, int price, int pointsToUse, int expectedTotal, int expectedPoints) {
        LocalDate monday = LocalDate.of(2026, 11, 30);
        Member member = registerMemberWithPoints(grade, initialPoints);
        Product product = productRepository.save(aProduct().price(price).build());

        try (MockedStatic<PaymentClient> payments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> ignoredEmails = mockStatic(EmailSender.class)) {
            int total = orderOneOn(monday, member, product, null, pointsToUse);

            assertThat(total).isEqualTo(expectedTotal);
            payments.verify(() -> PaymentClient.pay(member.getCardNo(), expectedTotal));
            assertThat(member.getPoints()).isEqualTo(expectedPoints);
        }
    }

    @Test
    void 쿠폰을_적용하고_무료배송_여부를_결정한_뒤_포인트를_사용한다() {
        LocalDate monday = LocalDate.of(2026, 11, 30);
        Member member = registerMemberWithPoints(Grade.NORMAL, 1_000);
        Product product = productRepository.save(aProduct().price(62_500).build());
        Coupon coupon = couponRepository.save(aCoupon().rate(20).build());

        try (MockedStatic<PaymentClient> payments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> ignoredEmails = mockStatic(EmailSender.class)) {
            int total = orderOneOn(monday, member, product, coupon.getCode(), 1_000);

            assertThat(total).isEqualTo(49_000);
            payments.verify(() -> PaymentClient.pay(member.getCardNo(), 49_000));
        }
    }

    @ParameterizedTest(name = "일요일에 {0}원 상품에 8,000포인트를 요청하면 7,000포인트를 쓰고 {1}원을 결제한다")
    @CsvSource({"5000, 0", "5050, 50"})
    void 결제_예정액을_넘지_않는_100포인트_단위까지만_차감한다(int price, int expectedTotal) {
        LocalDate sunday = LocalDate.of(2026, 11, 29);
        Member member = registerMemberWithPoints(Grade.NORMAL, 10_000);
        Product product = productRepository.save(aProduct().price(price).build());

        try (MockedStatic<PaymentClient> ignoredPayments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> ignoredEmails = mockStatic(EmailSender.class)) {
            int total = orderOneOn(sunday, member, product, null, 8_000);

            assertThat(total).isEqualTo(expectedTotal);
            assertThat(member.getPoints()).isEqualTo(3_000);
        }
    }

    @ParameterizedTest(name = "300포인트를 보유한 상태에서 {0}포인트 사용을 거절한다")
    @ValueSource(ints = {150, 400})
    void 포인트_사용_조건을_어기면_결제와_재고와_포인트는_변경되지_않는다(int pointsToUse) {
        LocalDate monday = LocalDate.of(2026, 11, 30);
        Member member = registerMemberWithPoints(Grade.NORMAL, 300);
        Product product = productRepository.save(aProduct().price(20_000).stock(5).build());

        try (MockedStatic<PaymentClient> payments = mockStatic(PaymentClient.class);
             MockedStatic<EmailSender> emails = mockStatic(EmailSender.class)) {
            assertThatThrownBy(() -> orderOneOn(monday, member, product, null, pointsToUse))
                    .isInstanceOf(BusinessRuleException.class);

            payments.verifyNoInteractions();
            emails.verifyNoInteractions();
            assertThat(product.getStock()).isEqualTo(5);
            assertThat(member.getPoints()).isEqualTo(300);
        }
    }

    private Member registerMemberWithPoints(Grade grade, int points) {
        Member member = aMember().grade(Grade.NORMAL).build();
        member.earnPoints(points * 100);
        member.changeGrade(grade);
        return memberRepository.save(member);
    }

    private int orderOneOn(LocalDate orderDate, Member member, Product product, String couponCode) {
        return orderOneOn(orderDate, member, product, couponCode, 0);
    }

    private int orderOneOn(LocalDate orderDate, Member member, Product product, String couponCode, int pointsToUse) {
        return orderOn(orderDate, member, List.of(product.getId()), List.of(1), couponCode, pointsToUse);
    }

    private int orderOn(LocalDate orderDate, Member member, List<Long> productIds,
                        List<Integer> quantities, String couponCode, int pointsToUse) {
        try (MockedStatic<LocalDate> dates = mockStatic(LocalDate.class)) {
            dates.when(LocalDate::now).thenReturn(orderDate);
            return orderService.order(member.getId(), productIds, quantities, couponCode, pointsToUse);
        }
    }
}
