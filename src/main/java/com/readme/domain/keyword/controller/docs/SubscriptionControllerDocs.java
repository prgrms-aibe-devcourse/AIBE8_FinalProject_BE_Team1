package com.readme.domain.keyword.controller.docs;

import com.readme.domain.keyword.dto.request.SubscribeRequest;
import com.readme.domain.keyword.dto.response.MySubscriptionsResponse;
import com.readme.domain.keyword.dto.response.SubscribeResponse;
import com.readme.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;

public interface SubscriptionControllerDocs {

    @Operation(summary = "내 구독 목록", description = "키워드 파일에 브레이크포인트를 찍을 키워드와 구독 한도")
    ResponseEntity<MySubscriptionsResponse> getMySubscriptions(LoginMember loginMember);

    @Operation(summary = "구독", description = "새로 구독하면 201, 이미 구독돼 있었으면 200. 1인당 10개")
    ResponseEntity<SubscribeResponse> subscribe(LoginMember loginMember, SubscribeRequest request);

    @Operation(summary = "구독 해제", description = "구독하지 않은 키워드여도 204")
    ResponseEntity<Void> unsubscribe(LoginMember loginMember, Long keywordId);
}
