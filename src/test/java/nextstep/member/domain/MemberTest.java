package nextstep.member.domain;

import nextstep.common.domain.BusinessRuleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MemberTest {

    @Test
    void 가입한_회원의_이름은_입력한_이름이다() {
        Member member = Member.join("철수");

        assertThat(member.getName()).isEqualTo("철수");
    }

    @Test
    void 가입한_회원의_등급은_일반이다() {
        Member member = Member.join("철수");

        assertThat(member.getGrade()).isEqualTo(Grade.NORMAL);
    }

    @Test
    void 등급을_바꾸면_바꾼_등급이_된다() {
        Member member = Member.join("철수");

        member.changeGrade(Grade.VIP);

        assertThat(member.getGrade()).isEqualTo(Grade.VIP);
    }

    @Test
    void 가입한_회원의_포인트는_0이다() {
        Member member = Member.join("철수");

        assertThat(member.getPoints()).isZero();
    }

    @ParameterizedTest(name = "{0} 회원은 적립 대상 금액 10,000원에 {1}포인트를 적립한다")
    @CsvSource({
            "NORMAL, 100",
            "GOLD, 200",
            "VIP, 300"
    })
    void 회원_등급에_따라_포인트를_적립한다(Grade grade, int expectedPoints) {
        Member member = Member.join("철수");
        member.changeGrade(grade);

        member.earnPoints(10_000);

        assertThat(member.getPoints()).isEqualTo(expectedPoints);
    }

    @ParameterizedTest(name = "일반 회원은 적립 대상 금액 {0}원에 {1}포인트를 적립한다")
    @CsvSource({
            "99, 0",
            "199, 1"
    })
    void 적립_포인트의_소수점_이하는_버린다(int eligibleAmount, int expectedPoints) {
        Member member = Member.join("철수");

        member.earnPoints(eligibleAmount);

        assertThat(member.getPoints()).isEqualTo(expectedPoints);
    }

    @Test
    void 새로_적립한_포인트를_기존_포인트에_더한다() {
        Member member = Member.join("철수");
        member.earnPoints(10_000);

        member.earnPoints(20_000);

        assertThat(member.getPoints()).isEqualTo(300);
    }

    @ParameterizedTest(name = "300포인트 중 {0}포인트를 사용하면 {1}포인트가 남는다")
    @CsvSource({
            "100, 200",
            "200, 100",
            "300, 0"
    })
    void 보유_포인트_안에서_100포인트_단위로_사용할_수_있다(int pointsToUse, int remainingPoints) {
        Member member = memberWith300Points();

        member.usePoints(pointsToUse);

        assertThat(member.getPoints()).isEqualTo(remainingPoints);
    }

    @ParameterizedTest
    @ValueSource(ints = {99, 101})
    void 사용_포인트가_100의_배수가_아니면_거절하고_잔액을_유지한다(int pointsToUse) {
        Member member = memberWith300Points();

        assertThatThrownBy(() -> member.usePoints(pointsToUse))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(member.getPoints()).isEqualTo(300);
    }

    @Test
    void 사용_포인트가_보유_포인트를_넘으면_거절하고_잔액을_유지한다() {
        Member member = memberWith300Points();

        assertThatThrownBy(() -> member.usePoints(400))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(member.getPoints()).isEqualTo(300);
    }

    @Test
    void 음수_포인트_사용은_거절하고_잔액을_유지한다() {
        Member member = memberWith300Points();

        assertThatThrownBy(() -> member.usePoints(-100))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(member.getPoints()).isEqualTo(300);
    }

    private Member memberWith300Points() {
        Member member = Member.join("철수");
        member.earnPoints(30_000);
        return member;
    }
}
