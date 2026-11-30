package nextstep.acceptance.support;

import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static io.restassured.http.ContentType.JSON;

public final class OrderApi {

    private OrderApi() {
    }

    public static ExtractableResponse<Response> 주문한다(Long 회원_id, List<Long> 상품_ids,
                                                     List<Integer> 수량들, String 쿠폰_코드) {
        Map<String, Object> body = new HashMap<>(Map.of(
                "memberId", 회원_id,
                "productIds", 상품_ids,
                "quantities", 수량들));
        if (쿠폰_코드 != null) {
            body.put("couponCode", 쿠폰_코드);
        }
        return given().contentType(JSON).body(body)
                .when().post("/orders")
                .then().extract();
    }
}
