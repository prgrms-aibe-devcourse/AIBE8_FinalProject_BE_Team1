package grep.teum.domain.techfeed.controller;

import grep.teum.domain.techfeed.dto.request.TechFeedSubscribeRequest;
import grep.teum.domain.techfeed.dto.response.MyTechFeedSubscriptionsResponse;
import grep.teum.domain.techfeed.dto.response.TechFeedArticleResponse;
import grep.teum.domain.techfeed.dto.response.TechFeedSubscribeResponse;
import grep.teum.domain.techfeed.dto.response.TechFeedSubscribedBlockResponse;
import grep.teum.global.response.CursorResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import org.springframework.http.ResponseEntity;

/**
 * TechFeedSubscriptionController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 */
public interface TechFeedSubscriptionControllerDocs {

    @Operation(
            summary = "테크 피드 구독 목록",
            description = "구독 한도(10)와 구독한 키워드를 구독한 순서대로. 회원이 직접 써서 등록된 단어는 userAdded가 true이다")
    ResponseEntity<MyTechFeedSubscriptionsResponse> getMySubscriptions(LoginMember loginMember);

    @Operation(
            summary = "테크 피드 키워드 구독",
            description = "새로 구독하면 201, 이미 구독했으면 200. 뉴스 구독과 따로 10개. 키워드 파일에 없는 단어는 새로 등록해 구독한다. "
                    + "새 단어가 공백을 빼고 2~20자가 아니면 400 KEYWORD_LENGTH_INVALID_EXCEPTION, "
                    + "특수문자나 숫자만으로 됐으면 400 KEYWORD_LETTER_REQUIRED_EXCEPTION")
    ResponseEntity<TechFeedSubscribeResponse> subscribe(LoginMember loginMember, TechFeedSubscribeRequest request);

    @Operation(summary = "테크 피드 구독 해제", description = "구독하지 않은 키워드여도 204")
    ResponseEntity<Void> unsubscribe(LoginMember loginMember, Long keywordId);

    @Operation(
            summary = "구독한 키워드별 글 블록",
            description =
                    "구독한 키워드마다 글 전체 수(totalCount)와 최신 글 5개. 순서는 내 구독 목록과 같다. 구독이 없으면 []. totalCount는 Hacker News · GeekNews 글을 더한 수")
    ResponseEntity<List<TechFeedSubscribedBlockResponse>> getSubscribedBlocks(LoginMember loginMember);

    @Operation(
            summary = "구독한 키워드 하나의 글 목록",
            description =
                    "그 키워드가 붙은 글 전체를 최신순으로 20개씩. 틀린 커서는 400, 구독하지 않은 키워드는 404. Hacker News · GeekNews 글을 섞어 최신순(같은 시각이면 GeekNews 먼저)")
    ResponseEntity<CursorResponse<TechFeedArticleResponse>> getKeywordArticles(
            LoginMember loginMember, Long keywordId, String cursor);
}
