package nextstep.member.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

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
}
