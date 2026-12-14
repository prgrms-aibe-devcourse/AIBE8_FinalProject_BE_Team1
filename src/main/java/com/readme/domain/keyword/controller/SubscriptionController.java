package com.readme.domain.keyword.controller;

import com.readme.domain.keyword.controller.docs.SubscriptionControllerDocs;
import com.readme.domain.keyword.dto.SubscribeResult;
import com.readme.domain.keyword.dto.request.SubscribeRequest;
import com.readme.domain.keyword.dto.response.MySubscriptionsResponse;
import com.readme.domain.keyword.dto.response.SubscribeResponse;
import com.readme.domain.keyword.service.SubscriptionService;
import com.readme.global.security.LoginMember;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/subscriptions")
public class SubscriptionController implements SubscriptionControllerDocs {

    private final SubscriptionService subscriptionService;

    @Override
    @GetMapping
    public ResponseEntity<MySubscriptionsResponse> getMySubscriptions(
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(subscriptionService.getMySubscriptions(loginMember.memberId()));
    }

    @Override
    @PostMapping
    public ResponseEntity<SubscribeResponse> subscribe(
            @AuthenticationPrincipal LoginMember loginMember, @Valid @RequestBody SubscribeRequest request) {
        SubscribeResult result = subscriptionService.subscribe(loginMember.memberId(), request.getWord());
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(new SubscribeResponse(result.keywordId(), result.word()));
    }

    @Override
    @DeleteMapping("/{keywordId}")
    public ResponseEntity<Void> unsubscribe(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long keywordId) {
        subscriptionService.unsubscribe(loginMember.memberId(), keywordId);
        return ResponseEntity.noContent().build();
    }
}
