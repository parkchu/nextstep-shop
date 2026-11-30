package nextstep.acceptance.steps;

import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import nextstep.acceptance.support.OrderApi;
import nextstep.acceptance.support.ProductApi;
import nextstep.acceptance.support.ScenarioContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class OrderSteps {

    private final ScenarioContext context;

    private int 쿠폰_없는_결제_금액;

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
