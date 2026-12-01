package nextstep.acceptance.steps;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import nextstep.acceptance.support.MemberApi;
import nextstep.acceptance.support.OrderApi;
import nextstep.acceptance.support.ProductApi;
import nextstep.acceptance.support.ScenarioContext;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class OrderSteps {

    private final ScenarioContext context;

    private int 쿠폰_없는_결제_금액;
    private LocalDate 주문일;

    public OrderSteps(ScenarioContext context) {
        this.context = context;
    }

    @Given("회원 {string}(이)(가) 상품 {string}(을)(를) {int}개 담아 쿠폰 없이 주문한다")
    public void 쿠폰_없이_주문한다(String 회원_이름, String 상품_이름, int 수량) {
        쿠폰_없는_결제_금액 = 결제_금액(주문한다(회원_이름, 상품_이름, 수량, null));
    }

    @When("회원 {string}(이)(가) 상품 {string}(을)(를) {int}개 담아 쿠폰 {string}(으)로 주문한다")
    public void 쿠폰으로_주문한다(String 회원_이름, String 상품_이름, int 수량, String 쿠폰_코드) {
        context.response = 주문한다(회원_이름, 상품_이름, 수량, 쿠폰_코드);
    }

    @When("회원 {string}(이)(가) 상품 {string}(을)(를) {int}개 담아 {int}포인트를 사용해 주문한다")
    public void 포인트를_사용해_주문한다(String 회원_이름, String 상품_이름, int 수량, int 사용_포인트) {
        Long 회원_id = context.회원(회원_이름);
        Long 상품_id = ProductApi.이름으로_id를_찾는다(상품_이름);
        주문일 = LocalDate.now();
        context.response = OrderApi.주문한다(회원_id, List.of(상품_id), List.of(수량), null, 사용_포인트);
    }

    @Then("주문에 성공하고 회원 {string}의 결제 금액과 포인트 잔액은 다음과 같다")
    public void 주문_결제_금액과_포인트_잔액(String 회원_이름, DataTable 기대값) {
        String 주문일_구분 = 주문일.getDayOfWeek() == DayOfWeek.SUNDAY ? "일요일" : "일요일이 아닌 날";
        Map<String, String> 기대_결과 = 기대값.asMaps().stream()
                .filter(행 -> 주문일_구분.equals(행.get("주문일")))
                .findFirst()
                .orElseThrow();
        assertThat(결제_금액(context.response)).as("결제 금액")
                .isEqualTo(Integer.parseInt(기대_결과.get("결제 금액")));

        ExtractableResponse<Response> 회원_응답 = MemberApi.조회한다("/members/" + context.회원(회원_이름));
        assertThat(회원_응답.statusCode()).as("회원 조회 응답").isEqualTo(200);
        Integer 포인트_잔액 = 회원_응답.jsonPath().get("points");
        assertThat(포인트_잔액).as("포인트 잔액").isEqualTo(Integer.parseInt(기대_결과.get("포인트 잔액")));
    }

    @Then("주문에 성공하고 결제 금액은 {int}원이다")
    public void 주문_결제_금액(int 금액) {
        assertThat(결제_금액(context.response)).as("결제 금액").isEqualTo(금액);
    }

    @Then("주문에 성공하고 쿠폰을 쓰지 않았을 때보다 결제 금액이 {int}원 적다")
    public void 쿠폰으로_줄어든_결제_금액(int 할인_금액) {
        assertThat(쿠폰_없는_결제_금액 - 결제_금액(context.response))
                .as("쿠폰으로 줄어든 결제 금액").isEqualTo(할인_금액);
    }

    private ExtractableResponse<Response> 주문한다(String 회원_이름, String 상품_이름, int 수량, String 쿠폰_코드) {
        Long 회원_id = context.회원(회원_이름);
        Long 상품_id = ProductApi.이름으로_id를_찾는다(상품_이름);
        return OrderApi.주문한다(회원_id, List.of(상품_id), List.of(수량), 쿠폰_코드);
    }

    private int 결제_금액(ExtractableResponse<Response> response) {
        assertThat(response.statusCode()).as("주문 응답").isEqualTo(200);
        return response.jsonPath().getInt("total");
    }
}
