package nextstep.order.application;

import lombok.RequiredArgsConstructor;
import nextstep.coupon.domain.Coupon;
import nextstep.coupon.infra.CouponRepository;
import nextstep.member.domain.Member;
import nextstep.member.infra.MemberRepository;
import nextstep.order.infra.EmailSender;
import nextstep.order.infra.PaymentClient;
import nextstep.product.domain.Product;
import nextstep.product.infra.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class OrderService {

    private final MemberRepository memberRepository;
    private final ProductRepository productRepository;
    private final CouponRepository couponRepository;

    public int order(Long memberId, List<Long> productIds, List<Integer> quantities, String couponCode) {
        return order(memberId, productIds, quantities, couponCode, 0);
    }

    public int order(Long memberId, List<Long> productIds, List<Integer> quantities, String couponCode, int pointsToUse) {
        Member member = memberRepository.findById(memberId).orElseThrow();
        int total = calculateProductSubtotal(productIds, quantities);
        if (member.getGrade().name().equals("VIP")) total = (int) (total * 0.9);
        else if (member.getGrade().name().equals("GOLD")) total = (int) (total * 0.95);

        Coupon coupon = couponRepository.findByCode(couponCode);
        if (coupon != null) {
            total = coupon.applyDiscountTo(total);
        }
        int shippingFee = requiresShippingFee(total, member, coupon) ? 3000 : 0;
        total += shippingFee;
        if (LocalDate.now().getDayOfWeek() == DayOfWeek.SUNDAY) {
            total = Math.max(0, total - 1000);
        }

        int usedPoints = member.calculateUsablePoints(pointsToUse, total);
        int paymentAmount = total - usedPoints;
        PaymentClient.pay(member.getCardNo(), paymentAmount);   // static 외부 호출
        for (int i = 0; i < productIds.size(); i++) {   // 재고 차감
            Product product = productRepository.findById(productIds.get(i));
            product.decreaseStock(quantities.get(i));
        }
        member.usePoints(usedPoints);
        member.earnPoints(Math.max(0, paymentAmount - shippingFee));
        EmailSender.send(member.getEmail(), "주문 완료: " + paymentAmount);
        return paymentAmount;
    }

    private int calculateProductSubtotal(List<Long> productIds, List<Integer> quantities) {
        int subtotal = 0;
        for (int i = 0; i < productIds.size(); i++) {
            Product product = productRepository.findById(productIds.get(i));
            int quantity = quantities.get(i);
            product.validateStockFor(quantity);
            subtotal += product.subtotalFor(quantity);
        }
        return subtotal;
    }

    private boolean requiresShippingFee(int total, Member member, Coupon coupon) {
        if (total >= 50000)
            return false;
        if (member.getGrade().name().equals("VIP"))
            return false;
        if (coupon != null && coupon.getType() == 3)
            return false;
        return true;
    }
}
