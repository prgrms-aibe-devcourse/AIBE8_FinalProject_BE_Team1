package grep.teum.domain.techfeed.controller;

import grep.teum.domain.techfeed.dto.TechFeedSubscribeResult;
import grep.teum.domain.techfeed.dto.request.TechFeedSubscribeRequest;
import grep.teum.domain.techfeed.dto.response.MyTechFeedSubscriptionsResponse;
import grep.teum.domain.techfeed.dto.response.TechFeedArticleResponse;
import grep.teum.domain.techfeed.dto.response.TechFeedSubscribeResponse;
import grep.teum.domain.techfeed.dto.response.TechFeedSubscribedBlockResponse;
import grep.teum.domain.techfeed.service.TechFeedSubscriptionService;
import grep.teum.global.response.CursorResponse;
import grep.teum.global.security.LoginMember;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/tech-feeds/subscriptions")
public class TechFeedSubscriptionController implements TechFeedSubscriptionControllerDocs {

    private final TechFeedSubscriptionService techFeedSubscriptionService;

    @Override
    @GetMapping
    public ResponseEntity<MyTechFeedSubscriptionsResponse> getMySubscriptions(
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(techFeedSubscriptionService.getMySubscriptions(loginMember.memberId()));
    }

    @Override
    @PostMapping
    public ResponseEntity<TechFeedSubscribeResponse> subscribe(
            @AuthenticationPrincipal LoginMember loginMember, @Valid @RequestBody TechFeedSubscribeRequest request) {
        TechFeedSubscribeResult result = techFeedSubscriptionService.subscribe(loginMember.memberId(), request.word());
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(new TechFeedSubscribeResponse(result.keywordId(), result.word()));
    }

    @Override
    @DeleteMapping("/{keywordId}")
    public ResponseEntity<Void> unsubscribe(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long keywordId) {
        techFeedSubscriptionService.unsubscribe(loginMember.memberId(), keywordId);
        return ResponseEntity.noContent().build();
    }

    @Override
    @GetMapping("/blocks")
    public ResponseEntity<List<TechFeedSubscribedBlockResponse>> getSubscribedBlocks(
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(techFeedSubscriptionService.getSubscribedBlocks(loginMember.memberId()));
    }

    @Override
    @GetMapping("/{keywordId}/articles")
    public ResponseEntity<CursorResponse<TechFeedArticleResponse>> getKeywordArticles(
            @AuthenticationPrincipal LoginMember loginMember,
            @PathVariable Long keywordId,
            @RequestParam(required = false) String cursor) {
        return ResponseEntity.ok(
                techFeedSubscriptionService.getKeywordArticles(loginMember.memberId(), keywordId, cursor));
    }
}
