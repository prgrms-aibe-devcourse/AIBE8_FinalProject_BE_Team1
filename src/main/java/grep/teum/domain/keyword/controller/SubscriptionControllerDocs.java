package grep.teum.domain.keyword.controller;

import grep.teum.domain.keyword.dto.request.SubscribeRequest;
import grep.teum.domain.keyword.dto.response.MySubscriptionsResponse;
import grep.teum.domain.keyword.dto.response.SubscribeResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;

public interface SubscriptionControllerDocs {

    @Operation(
            summary = "내 구독 목록",
            description = "키워드 파일에 브레이크포인트를 찍을 키워드와 구독 한도. 회원이 직접 써서 등록된 단어는 userAdded가 true이고 category가 null이다")
    ResponseEntity<MySubscriptionsResponse> getMySubscriptions(LoginMember loginMember);

    @Operation(
            summary = "구독",
            description = "새로 구독하면 201, 이미 구독돼 있었으면 200. 1인당 10개. 키워드 파일에 없는 단어는 새로 등록해 구독한다. "
                    + "새 단어가 공백을 빼고 2~20자가 아니면 400 KEYWORD_LENGTH_INVALID_EXCEPTION, "
                    + "특수문자나 숫자만으로 됐으면 400 KEYWORD_LETTER_REQUIRED_EXCEPTION")
    ResponseEntity<SubscribeResponse> subscribe(LoginMember loginMember, SubscribeRequest request);

    @Operation(summary = "구독 해제", description = "구독하지 않은 키워드여도 204")
    ResponseEntity<Void> unsubscribe(LoginMember loginMember, Long keywordId);
}
