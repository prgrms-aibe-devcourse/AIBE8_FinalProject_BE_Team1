package com.readme.domain.techfeed.controller;

import com.readme.domain.techfeed.dto.request.TechFeedSubscribeRequest;
import com.readme.domain.techfeed.dto.response.MyTechFeedSubscriptionsResponse;
import com.readme.domain.techfeed.dto.response.TechFeedSubscribeResponse;
import com.readme.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;

/**
 * TechFeedSubscriptionController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 */
public interface TechFeedSubscriptionControllerDocs {

    @Operation(summary = "테크 피드 구독 목록", description = "구독 한도(10)와 구독한 키워드를 구독한 순서대로")
    ResponseEntity<MyTechFeedSubscriptionsResponse> getMySubscriptions(LoginMember loginMember);

    @Operation(summary = "테크 피드 키워드 구독", description = "키워드 파일의 단어만. 새로 구독하면 201, 이미 구독했으면 200. 뉴스 구독과 따로 10개")
    ResponseEntity<TechFeedSubscribeResponse> subscribe(LoginMember loginMember, TechFeedSubscribeRequest request);

    @Operation(summary = "테크 피드 구독 해제", description = "구독하지 않은 키워드여도 204")
    ResponseEntity<Void> unsubscribe(LoginMember loginMember, Long keywordId);
}
