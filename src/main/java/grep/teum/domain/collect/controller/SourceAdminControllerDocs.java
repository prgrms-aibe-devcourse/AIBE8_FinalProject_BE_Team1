package grep.teum.domain.collect.controller;

import grep.teum.domain.collect.dto.request.SourceCreateRequest;
import grep.teum.domain.collect.dto.request.SourceEnabledChangeRequest;
import grep.teum.domain.collect.dto.response.CollectLogResponse;
import grep.teum.domain.collect.dto.response.CollectStatusResponse;
import grep.teum.domain.collect.dto.response.SourceCreateResponse;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import org.springframework.http.ResponseEntity;

public interface SourceAdminControllerDocs {

    @Operation(
            summary = "출처 등록",
            description = "새 출처를 사용 중 상태로 저장하고 201과 새 출처 id를 준다. ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION. "
                    + "RSS·Atom 출처는 collectorKey와 dailyLimit을 넣지 않고 API 출처는 등록된 collectorKey를 넣고 summaryMaxLength를 넣지 않는다. "
                    + "slug는 domain이 TECH_BLOG면 꼭 넣고 다른 domain이면 넣지 않는다. 영어 소문자와 숫자와 -만 쓴다. "
                    + "빈 칸·길이 초과·틀린 cron·형식에 맞지 않는 칸·등록되지 않은 collectorKey는 400 INVALID_INPUT_EXCEPTION이고 틀린 칸은 errors에 담는다. "
                    + "format과 domain에 없는 값을 넣으면 400 INVALID_JSON_EXCEPTION이고 errors가 없다. "
                    + "이름과 URL은 앞뒤 공백을 지우고 저장하며 이미 등록된 이름은 409 SOURCE_NAME_DUPLICATED_EXCEPTION이고 "
                    + "이미 등록된 URL은 409 SOURCE_URL_DUPLICATED_EXCEPTION. "
                    + "이미 등록된 collectorKey는 409 SOURCE_COLLECTOR_KEY_DUPLICATED_EXCEPTION이고 "
                    + "이미 등록된 slug는 409 SOURCE_SLUG_DUPLICATED_EXCEPTION")
    ResponseEntity<SourceCreateResponse> createSource(SourceCreateRequest request);

    @Operation(
            summary = "출처 사용 여부 변경",
            description = "출처를 켜거나 끄고 204를 준다. 이미 같은 상태여도 204를 준다. ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION. "
                    + "끈 출처는 다음 수집부터 멈추고 기술 블로그는 회사 목록과 글 조회에서도 빠진다. "
                    + "기술 블로그는 끈 지 3일이 지나면 오전 10시에 출처와 저장한 글을 지우고 되돌릴 수 없다. 그 전에 다시 켜면 지우지 않는다. "
                    + "enabled가 없으면 400 INVALID_INPUT_EXCEPTION이고 없는 출처는 404 SOURCE_NOT_FOUND_EXCEPTION")
    ResponseEntity<Void> changeEnabled(Long sourceId, SourceEnabledChangeRequest request);

    @Operation(
            summary = "출처별 수집 상태 조회",
            description = "꺼진 출처를 포함한 모든 출처의 마지막 수집 결과와 마지막 성공 시각을 출처 id 순서로 준다. "
                    + "ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION이고 로그인하지 않으면 401 UNAUTHORIZED_EXCEPTION. "
                    + "이미 수집 중이라 건너뛴 LOCKED 기록은 마지막 수집으로 보지 않는다. "
                    + "수집한 적 없으면 last로 시작하는 값이 모두 null이고 수집 중이면 lastStatus가 RUNNING이고 lastFinishedAt이 null이다")
    ResponseEntity<List<CollectStatusResponse>> getCollectStatuses();

    @Operation(
            summary = "출처별 수집 기록 조회",
            description = "출처 하나의 최근 수집 기록을 시작 시각 최신순으로 20건까지 준다. 꺼진 출처도 조회할 수 있다. "
                    + "ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION이고 로그인하지 않으면 401 UNAUTHORIZED_EXCEPTION. "
                    + "이미 수집 중이라 건너뛴 LOCKED 기록도 준다. "
                    + "수집한 적 없으면 빈 배열이고 없는 출처는 404 SOURCE_NOT_FOUND_EXCEPTION")
    ResponseEntity<List<CollectLogResponse>> getCollectLogs(Long sourceId);
}
